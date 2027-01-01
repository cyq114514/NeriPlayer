"""在已启动的模拟器上安装手表测试 APK、执行 instrumentation 冒烟并收集截图与日志。"""

import argparse
import os
import subprocess
import sys
import threading
import time
from pathlib import Path

# debug 构建带 .debug 包名后缀，与正式实验版可共存
APP_PACKAGE = "moe.ouom.neriplayer.wear.debug"
TEST_PACKAGE = "moe.ouom.neriplayer.wear.debug.test"
RUNNER = "androidx.test.runner.AndroidJUnitRunner"
SCREENSHOT_DIR = f"/sdcard/Android/data/{APP_PACKAGE}/files/wear-screenshots"


def adb(*args: str, capture: bool = True, timeout: int = 120) -> subprocess.CompletedProcess:
    cmd = ["adb", *args]
    print("+", " ".join(cmd), flush=True)
    result = subprocess.run(cmd, text=True, capture_output=capture, timeout=timeout)
    if capture:
        if result.stdout:
            print(result.stdout, flush=True)
        if result.stderr:
            print(result.stderr, file=sys.stderr, flush=True)
    return result


def wait_for_boot(timeout: int = 420) -> None:
    adb("wait-for-device", timeout=timeout)
    started = time.monotonic()
    while time.monotonic() - started < timeout:
        result = adb("shell", "getprop", "sys.boot_completed", timeout=30)
        if result.stdout.strip() == "1":
            print("emulator boot completed", flush=True)
            return
        time.sleep(3)
    raise RuntimeError("emulator did not finish booting in time")


def spawn_screen_keeper() -> tuple[threading.Thread, threading.Event]:
    """instrumentation 期间每 20 秒唤醒一次屏幕，避免 Wear 进入息屏/环境模式。"""
    stop_event = threading.Event()

    def keep_awake() -> None:
        while not stop_event.wait(20):
            adb("shell", "input", "keyevent", "224", capture=False, timeout=60)

    thread = threading.Thread(target=keep_awake, daemon=True)
    thread.start()
    return thread, stop_event


def pull_screenshots(output_dir: Path) -> None:
    local = output_dir / "screenshots"
    local.mkdir(parents=True, exist_ok=True)
    pull = adb("pull", SCREENSHOT_DIR, str(local), timeout=120)
    if pull.returncode != 0 or not any(local.rglob("*.png")):
        # 部分系统镜像上 shell 需要 root 才能访问 /sdcard/Android/data
        adb("root", timeout=60)
        time.sleep(3)
        adb("wait-for-device", timeout=60)
        adb("pull", SCREENSHOT_DIR, str(local), timeout=120)
    files = sorted(local.rglob("*.png"))
    print(f"pulled {len(files)} screenshots: {[p.name for p in files]}", flush=True)


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--lane", required=True)
    parser.add_argument("--test-class", required=True)
    parser.add_argument("--apk-dir", required=True)
    parser.add_argument("--output-dir", required=True)
    args = parser.parse_args()

    apk_dir = Path(args.apk_dir)
    output_dir = Path(args.output_dir)
    output_dir.mkdir(parents=True, exist_ok=True)
    debug_apk = apk_dir / "wear-debug.apk"
    test_apk = apk_dir / "wear-debug-androidTest.apk"
    if not debug_apk.is_file() or not test_apk.is_file():
        print(f"missing apks in {apk_dir}: {[p.name for p in apk_dir.glob('*')]}", file=sys.stderr)
        return 1

    wait_for_boot()
    adb("shell", "settings", "put", "global", "hide_error_dialogs", "1", capture=False, timeout=60)
    adb("shell", "settings", "put", "global", "stay_on_while_plugged_in", "7", capture=False, timeout=60)
    adb("shell", "settings", "put", "global", "device_provisioned", "1", capture=False, timeout=60)
    adb("shell", "settings", "put", "secure", "user_setup_complete", "1", capture=False, timeout=60)
    # 模拟器默认即“AC 供电/充电中”，Wear OS 会弹出系统 ChargingActivity 盖住应用，
    # 使被覆盖期间所有 UI 等待超时（battery reset 会恢复这一默认值）。
    # 显式拔掉电源并保持满电；屏幕常亮由 screen_off_timeout 上限 + 周期性唤醒负责。
    adb("shell", "dumpsys", "battery", "reset", capture=False, timeout=60)
    adb("shell", "dumpsys", "battery", "set", "ac", "0", capture=False, timeout=60)
    adb("shell", "dumpsys", "battery", "set", "usb", "0", capture=False, timeout=60)
    adb("shell", "dumpsys", "battery", "set", "wireless", "0", capture=False, timeout=60)
    adb("shell", "dumpsys", "battery", "set", "status", "3", capture=False, timeout=60)
    adb("shell", "dumpsys", "battery", "set", "level", "100", capture=False, timeout=60)
    adb("shell", "settings", "put", "system", "screen_off_timeout", "2147483647", capture=False, timeout=60)
    adb("shell", "input", "keyevent", "224", capture=False, timeout=60)
    adb("shell", "wm", "dismiss-keyguard", capture=False, timeout=60)
    adb("shell", "input", "keyevent", "82", capture=False, timeout=60)

    if adb("install", "-r", "-g", "-t", str(debug_apk), capture=False, timeout=300).returncode != 0:
        print("failed to install debug apk", file=sys.stderr)
        return 1
    if adb("install", "-r", "-g", "-t", str(test_apk), capture=False, timeout=300).returncode != 0:
        print("failed to install androidTest apk", file=sys.stderr)
        return 1

    # 先直接用 adb 启动首页并截屏，作为 instrumentation 截图之外的兜底证据
    # 注意：debug 包名带 .debug 后缀，但 Activity 类名仍属于 namespace 包，必须写全限定类名
    try:
        adb(
            "shell", "am", "start", "-W", "-n",
            f"{APP_PACKAGE}/moe.ouom.neriplayer.wear.MainActivity",
            capture=False, timeout=90,
        )
        time.sleep(5)
        cap = subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, timeout=60)
        if cap.returncode == 0 and cap.stdout.startswith(b"\x89PNG"):
            shots = output_dir / "screenshots"
            shots.mkdir(parents=True, exist_ok=True)
            (shots / "adb-home.png").write_bytes(cap.stdout)
            print("captured adb-home.png", flush=True)
        focus = subprocess.run(
            ["adb", "shell", "dumpsys", "window", "windows"],
            text=True, capture_output=True, timeout=60,
        )
        (output_dir / "focus-before-test.txt").write_text(focus.stdout, encoding="utf-8")
        adb("shell", "am", "force-stop", APP_PACKAGE, capture=False, timeout=60)
    except Exception as error:  # 首页兜底截屏失败不影响主测试
        print(f"adb home screenshot skipped: {error}", flush=True)

    adb("logcat", "-c", capture=False, timeout=60)
    keeper_thread, keeper_stop = spawn_screen_keeper()

    instrument_cmd = [
        "shell", "am", "instrument", "-w",
        "-e", "class", args.test_class,
        f"{TEST_PACKAGE}/{RUNNER}",
    ]
    print("+ adb", " ".join(instrument_cmd), flush=True)
    result = subprocess.run(
        ["adb", *instrument_cmd],
        text=True,
        capture_output=True,
        timeout=2400,
    )
    instrument_output = (result.stdout or "") + ("\n" + result.stderr if result.stderr else "")
    print(instrument_output, flush=True)
    (output_dir / "instrumentation.txt").write_text(instrument_output, encoding="utf-8")

    logcat = subprocess.run(["adb", "logcat", "-d", "-v", "threadtime"], text=True, capture_output=True, timeout=180)
    (output_dir / "logcat.txt").write_text(logcat.stdout, encoding="utf-8")
    services = subprocess.run(
        ["adb", "shell", "dumpsys", "activity", "services", APP_PACKAGE],
        text=True, capture_output=True, timeout=120,
    )
    (output_dir / "services.txt").write_text(services.stdout, encoding="utf-8")
    focus_after = subprocess.run(
        ["adb", "shell", "dumpsys", "window", "windows"],
        text=True, capture_output=True, timeout=120,
    )
    (output_dir / "focus-after-test.txt").write_text(focus_after.stdout, encoding="utf-8")
    crash = subprocess.run(
        ["adb", "logcat", "-d", "-v", "threadtime", "*:E"],
        text=True, capture_output=True, timeout=120,
    )
    (output_dir / "logcat-errors.txt").write_text(crash.stdout, encoding="utf-8")

    pull_screenshots(output_dir)
    keeper_stop.set()
    keeper_thread.join(timeout=5)
    adb("shell", "dumpsys", "package", APP_PACKAGE, capture=False, timeout=60)

    failed = (
        result.returncode != 0
        or "INSTRUMENTATION_FAILED" in instrument_output
        or "FAILURES!!!" in instrument_output
        or "Process crashed" in instrument_output
    )
    if failed:
        print(f"instrumentation failed on lane {args.lane} (rc={result.returncode})", file=sys.stderr)
        return 1
    print(f"instrumentation passed on lane {args.lane}", flush=True)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
