"""按 CI 矩阵覆写 AVD 的屏幕尺寸/密度/圆形标记，覆盖 240/320/400/454 等手表规格。"""

import argparse
import os
import sys
from pathlib import Path

LANES = {
    "wear-square-240": {"width": 240, "height": 240, "density": 240, "circular": False},
    "wear-round-320": {"width": 320, "height": 320, "density": 240, "circular": True},
    "wear-round-400": {"width": 400, "height": 400, "density": 280, "circular": True},
    "wear-round-454": {"width": 454, "height": 454, "density": 320, "circular": True},
    "android9-small": {"width": 240, "height": 240, "density": 180, "circular": False},
    "android14-square": {"width": 240, "height": 240, "density": 180, "circular": False},
}


def find_avd_config(avd_name: str) -> Path | None:
    home = Path(os.environ.get("HOME", "~")).expanduser()
    roots = []
    avd_home = os.environ.get("ANDROID_AVD_HOME")
    if avd_home:
        roots.append(Path(avd_home))
    roots.append(home / ".android" / "avd")
    for root in roots:
        direct = root / f"{avd_name}.avd" / "config.ini"
        if direct.is_file():
            return direct
        for candidate in sorted(root.glob(f"{avd_name}*.avd/config.ini")):
            return candidate
    return None


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--lane", required=True)
    parser.add_argument("--avd-name", default="wear")
    args = parser.parse_args()

    lane = LANES.get(args.lane)
    if lane is None:
        print(f"unknown lane: {args.lane}", file=sys.stderr)
        return 1

    config = find_avd_config(args.avd_name)
    if config is None:
        print(f"AVD config.ini not found for {args.avd_name}", file=sys.stderr)
        return 1

    updates = {
        "hw.lcd.width": str(lane["width"]),
        "hw.lcd.height": str(lane["height"]),
        "hw.lcd.density": str(lane["density"]),
        "hw.lcd.circular": "yes" if lane["circular"] else "no",
        "hw.initialOrientation": "portrait",
        "showDeviceFrame": "no",
    }
    lines = config.read_text(encoding="utf-8").splitlines()
    seen = set()
    output = []
    for line in lines:
        key = line.split("=", 1)[0].strip() if "=" in line else None
        if key in updates:
            output.append(f"{key}={updates[key]}")
            seen.add(key)
        else:
            output.append(line)
    for key, value in updates.items():
        if key not in seen:
            output.append(f"{key}={value}")
    config.write_text("\n".join(output) + "\n", encoding="utf-8")
    print(f"Configured AVD {config} for lane {args.lane}: {updates}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
