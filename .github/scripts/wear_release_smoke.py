"""安装 Release APK 并验证冷启动首页与播放器初始化日志，确认 R8 收缩后的正式包可运行。"""

import argparse
import subprocess
import sys
import time
from pathlib import Path

APP_PACKAGE = "moe.ouom.neriplayer.wear"
ACTIVITY = f"{APP_PACKAGE}/moe.ouom.neriplayer.wear.MainActivity"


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
            return
        time.sleep(3)
    raise RuntimeError("emulator did not finish booting in time")


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--apk", required=True)
    parser.add_argument("--output-dir", required=True)
    args = parser.parse_args()

    apk = Path(args.apk)
    output_dir = Path(args.output_dir)
    output_dir.mkdir(parents=True, exist_ok=True)
    if not apk.is_file():
        print(f"missing release apk: {apk}", file=sys.stderr)
        return 1

    wait_for_boot()
    adb("shell", "settings", "put", "global", "hide_error_dialogs", "1", capture=False, timeout=60)
    adb("shell", "settings", "put", "global", "stay_on_while_plugged_in", "7", capture=False, timeout=60)
    adb("shell", "settings", "put", "global", "device_provisioned", "1", capture=False, timeout=60)
    adb("shell", "settings", "put", "secure", "user_setup_complete", "1", capture=False, timeout=60)
    adb("shell", "dumpsys", "battery", "set", "ac", "1", capture=False, timeout=60)
    adb("shell", "dumpsys", "battery", "set", "status", "2", capture=False, timeout=60)
    adb("shell", "dumpsys", "battery", "set", "level", "100", capture=False, timeout=60)
    adb("shell", "svc", "power", "stayon", "true", capture=False, timeout=60)
    adb("shell", "input", "keyevent", "224", capture=False, timeout=60)
    adb("shell", "wm", "dismiss-keyguard", capture=False, timeout=60)
    adb("shell", "input", "keyevent", "82", capture=False, timeout=60)

    if adb("install", "-r", "-g", str(apk), capture=False, timeout=300).returncode != 0:
        print("failed to install release apk", file=sys.stderr)
        return 1

    adb("logcat", "-c", capture=False, timeout=60)
    started = subprocess.run(
        ["adb", "shell", "am", "start", "-W", "-n", ACTIVITY],
        text=True, capture_output=True, timeout=120,
    )
    print(started.stdout, flush=True)
    (output_dir / "am-start.txt").write_text(
        (started.stdout or "") + "\n" + (started.stderr or ""), encoding="utf-8"
    )
    time.sleep(8)

    pid = subprocess.run(["adb", "shell", "pidof", APP_PACKAGE], text=True, capture_output=True, timeout=30)
    pid_text = pid.stdout.strip()
    print(f"pidof {APP_PACKAGE}: {pid_text!r}", flush=True)
    cap = subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, timeout=60)
    if cap.returncode == 0 and cap.stdout.startswith(b"\x89PNG"):
        (output_dir / "release-home.png").write_bytes(cap.stdout)
    focus = subprocess.run(
        ["adb", "shell", "dumpsys", "window", "windows"],
        text=True, capture_output=True, timeout=120,
    )
    (output_dir / "focus.txt").write_text(focus.stdout, encoding="utf-8")
    logcat = subprocess.run(["adb", "logcat", "-d", "-v", "threadtime"], text=True, capture_output=True, timeout=180)
    (output_dir / "logcat.txt").write_text(logcat.stdout, encoding="utf-8")

    fatal = "FATAL EXCEPTION" in logcat.stdout and f"Process: {APP_PACKAGE}" in logcat.stdout
    initialized = "Player initialized" in logcat.stdout
    init_failed = "播放器初始化失败" in logcat.stdout or "initialize(): failed" in logcat.stdout
    print(f"pidAlive={bool(pid_text)} fatalCrash={fatal} playerInitialized={initialized}", flush=True)
    if fatal or not pid_text or not initialized or init_failed:
        print("release cold launch smoke failed", file=sys.stderr)
        return 1
    print("release cold launch smoke passed", flush=True)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
