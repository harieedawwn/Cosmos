#!/usr/bin/env python3
"""Real touches on the emulator, by what is written on the screen.

  touch.py [-s SERIAL] STEP...      STEP: tap:TEXT  at:X,Y  drag:X,Y,X2,Y2[,MS]  hold:X,Y  wait:MS
                                          shot:FILE.png  list  back
TEXT is a test tag, a content description or a text (the start of it is enough).
"""
import re, subprocess, sys, time, os
import xml.etree.ElementTree as ET

sys.stdout.reconfigure(encoding="utf-8")
args = sys.argv[1:]
serial = "emulator-5560"
if args[:1] == ["-s"]: serial, args = args[1], args[2:]
adb = [os.path.join(os.environ["ANDROID_HOME"], "platform-tools", "adb"), "-s", serial]
shell = lambda *a: subprocess.run([*adb, "shell", *a], capture_output=True, stdin=subprocess.DEVNULL)

def nodes():
    for _ in range(4):
        out = subprocess.run([*adb, "exec-out", "uiautomator dump /dev/tty"], capture_output=True, stdin=subprocess.DEVNULL).stdout
        out = out.decode("utf-8", "replace")
        if "</hierarchy>" in out:
            root = ET.fromstring(out[out.index("<hierarchy"):out.index("</hierarchy>") + 12])
            for n in root.iter("node"):
                names = [n.get(k) or "" for k in ("resource-id", "content-desc", "text")]
                if any(names):
                    yield names, [int(v) for v in re.findall(r"-?\d+", n.get("bounds"))]
            return
        time.sleep(0.4)
    sys.exit("no screen to read (is something playing?)")

def find(text):
    all_ = list(nodes())
    for test in (lambda s: s == text, lambda s: s.startswith(text), lambda s: text in s):
        for names, b in all_:
            if any(test(s) for s in names) and b[2] > b[0]: return (b[0] + b[2]) // 2, (b[1] + b[3]) // 2
    sys.exit(f"not on screen: {text}\n" + "\n".join(" | ".join(n) for n, _ in all_))

for step in args:
    what, _, rest = step.partition(":")
    if what == "tap": shell("input", "tap", *map(str, find(rest)))
    elif what == "at": shell("input", "tap", *rest.split(","))
    elif what == "drag":
        p = rest.split(","); shell("input", "swipe", *p[:4], p[4] if len(p) > 4 else "400")
    elif what == "hold": x, y = rest.split(","); shell("input", "swipe", x, y, x, y, "700")
    elif what == "wait": time.sleep(int(rest) / 1000)
    elif what == "back": shell("input", "keyevent", "4")
    elif what == "list":
        for names, b in nodes(): print(b, " | ".join(names))
    elif what == "shot":
        with open(rest, "wb") as f: f.write(subprocess.run([*adb, "exec-out", "screencap", "-p"], capture_output=True, stdin=subprocess.DEVNULL).stdout)
    else: sys.exit(f"unknown step {step}")
    if what in ("tap", "at", "drag", "hold", "back"): time.sleep(0.4)
