"""Tap a visible Android accessibility node on a clean emulator."""
import re
import subprocess as sp
import sys
import time
import xml.etree.ElementTree as ET

target = sys.argv[1]
for attempt in range(12):
    sp.run(["adb", "shell", "uiautomator", "dump", "/sdcard/peek-qa.xml"], stdout=sp.DEVNULL, timeout=15)
    xml = sp.check_output(["adb", "exec-out", "cat", "/sdcard/peek-qa.xml"])
    try:
        nodes = ET.fromstring(xml).iter("node")
    except ET.ParseError:
        time.sleep(1)
        continue
    for node in nodes:
        labels = (node.get("text", ""), node.get("content-desc", ""))
        if any(s == target or (target == "Peek" and s.startswith("Peek,")) for s in labels):
            x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.attrib["bounds"]))
            if x2 > x1 and y2 > y1:
                sp.run(["adb", "shell", "input", "tap", str((x1+x2)//2), str((y1+y2)//2)], check=True)
                print("Tapped visible", target, node.attrib["bounds"])
                sys.exit(0)
    if target == "Peek" and attempt == 1:
        sp.run(["adb", "shell", "input", "swipe", "180", "520", "180", "140", "350"], check=True)
    time.sleep(1)
print(xml.decode()[:15000], file=sys.stderr)
sys.exit("No visible " + target)
