"""Tiny helpers to drive the app on a real phone over adb (no emulator), for milestone device tests.

Usage from Python:  from adbui import *; tap_text("Brands"); shot("brands")
"""
from __future__ import annotations

import os
import re
import subprocess
import time
import xml.etree.ElementTree as ET

ADB = os.path.expanduser("~/Android/Sdk/platform-tools/adb")
PKG = "gr.car_catalogue"
OUT = os.environ.get("SHOT_DIR", "/tmp")


def adb(*args: str, check: bool = True) -> str:
    r = subprocess.run([ADB, *args], capture_output=True, text=True)
    if check and r.returncode != 0:
        raise RuntimeError(f"adb {' '.join(args)}: {r.stderr.strip()}")
    return r.stdout


def focused_package() -> str:
    out = adb("shell", "dumpsys", "window", check=False)
    m = re.search(r"mCurrentFocus=Window\{\S+ \S+ ([\w.]+)/", out)
    return m.group(1) if m else ""


def ensure_ours() -> None:
    """Refuse to look at or touch the screen unless this app is in front.

    The test phone is Kostas's everyday phone: never capture or tap another app's screen.
    """
    pkg = focused_package()
    if pkg != PKG:
        raise RuntimeError(f"Foreground is '{pkg or 'unknown'}', not {PKG}: stopping the device test.")


def shot(name: str) -> str:
    ensure_ours()
    path = os.path.join(OUT, f"{name}.png")
    with open(path, "wb") as f:
        f.write(subprocess.run([ADB, "exec-out", "screencap", "-p"], capture_output=True).stdout)
    return path


def dump() -> ET.Element:
    ensure_ours()
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    return ET.fromstring(adb("shell", "cat", "/sdcard/ui.xml"))


def nodes(root: ET.Element | None = None):
    root = root if root is not None else dump()
    return list(root.iter("node"))


def find(text: str, exact: bool = False, root=None):
    for n in nodes(root):
        for attr in ("text", "content-desc"):
            v = n.get(attr) or ""
            if (v == text) if exact else (text.lower() in v.lower()):
                return n
    return None


def center(n) -> tuple[int, int]:
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
    return (x1 + x2) // 2, (y1 + y2) // 2


def tap(x: int, y: int, wait: float = 0.8) -> None:
    ensure_ours()
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(wait)


def tap_text(text: str, exact: bool = False, wait: float = 0.8) -> bool:
    n = find(text, exact)
    if n is None:
        return False
    tap(*center(n), wait=wait)
    return True


def texts(root=None) -> list[str]:
    out = []
    for n in nodes(root):
        for attr in ("text", "content-desc"):
            v = n.get(attr)
            if v:
                out.append(v)
    return out


def type_text(s: str) -> None:
    ensure_ours()
    adb("shell", "input", "text", s.replace(" ", "%s"))


def key(code: str) -> None:
    ensure_ours()
    adb("shell", "input", "keyevent", code)


def crashes() -> list[str]:
    log = adb("logcat", "-d", "-b", "crash", check=False)
    return [l for l in log.splitlines() if PKG in l or "FATAL" in l]


def cold_start() -> int:
    adb("shell", "am", "force-stop", PKG)
    out = adb("shell", "am", "start", "-W", "-n", f"{PKG}/.MainActivity")
    m = re.search(r"TotalTime: (\d+)", out)
    return int(m.group(1)) if m else -1
