"""Interact with the installed trial on a fresh CI emulator only."""
import re
import subprocess
import time
import xml.etree.ElementTree as ET


def adb(*args):
    return subprocess.check_output(["adb", *args], timeout=30)


def find(label, shot):
    for _ in range(12):
        time.sleep(1)
        try:
            result = adb("shell", "uiautomator", "dump", "/sdcard/neontimer.xml")
        except (subprocess.CalledProcessError, subprocess.TimeoutExpired):
            continue
        if b"dumped" not in result:
            continue
        xml = adb("exec-out", "cat", "/sdcard/neontimer.xml")
        with open(shot, "wb") as output:
            output.write(adb("exec-out", "screencap", "-p"))
        if not xml.startswith(b"<?xml"):
            continue
        root = ET.fromstring(xml)
        print("UI", [n.get("text", "")[:24] for n in root.iter("node") if n.get("text")][:24])
        # The stock launcher can stall during first boot on a busy CI host.
        # Only dismiss the two stock launcher dialogs, never an app ANR.
        if any(n.get("text") in ("Pixel Launcher isn't responding", "Quickstep isn't responding") for n in root.iter("node")):
            dismiss = next(n for n in root.iter("node") if n.get("text") == "Close app")
            tap(list(map(int, re.findall(r"\d+", dismiss.get("bounds")))))
            continue
        for node in root.iter("node"):
            if node.get("resource-id", "").endswith(":id/permission_deny_button"):
                tap(list(map(int, re.findall(r"\d+", node.get("bounds")))))
                break
            if node.get("package") != "com.tkwebse.neontimer.trial":
                continue
            if label in (node.get("text", "") + " " + node.get("content-desc", "")):
                bounds = list(map(int, re.findall(r"\d+", node.get("bounds"))))
                if bounds[2] > bounds[0] and bounds[3] > bounds[1]:
                    return bounds
    raise RuntimeError("Expected neontimer control not visible: " + label)


def tap(bounds):
    x, y, right, bottom = bounds
    adb("shell", "input", "tap", str((x+right)//2), str((y+bottom)//2))


time.sleep(12)
tap(find("#03", "home.png"))
tap(find("PAUSE", "running.png"))
tap(find("RESUME", "paused.png"))
find("PAUSE", "resumed.png")
tap(find("RESET", "resumed.png"))
find("START", "reset.png")
adb("shell", "input", "keyevent", "4")
find("SELECT TIME", "returned.png")
