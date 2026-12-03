"""Runs the dev client and turns [KAMADO-CUE] lines into real X11 mouse input."""
import os
import re
import signal
import subprocess
import sys
import threading
import time


def xdo(*args):
    subprocess.run(["xdotool", *map(str, args)], check=True)
    time.sleep(0.25)


def window():
    out = subprocess.run(["xdotool", "search", "--onlyvisible", "--name", "Minecraft"],
                         capture_output=True, text=True).stdout.split()
    return out[0]


def move(x, y):
    xdo("mousemove", "--window", window(), x, y)


def perform(action, c):
    if action == "CLICK":
        move(c[0], c[1])
        xdo("mousedown", 1)
        xdo("mouseup", 1)
    elif action == "DRAG":
        move(c[0], c[1])
        xdo("mousedown", 1)
        for step in range(1, 6):
            move(c[0] + (c[2] - c[0]) * step // 5, c[1] + (c[3] - c[1]) * step // 5)
        xdo("mouseup", 1)
    elif action in ("WHEELUP", "WHEELDOWN"):
        move(c[0], c[1])
        xdo("click", 4 if action == "WHEELUP" else 5)


proc = subprocess.Popen(["./gradlew", "runClient", "--no-daemon"], stdout=subprocess.PIPE,
                        stderr=subprocess.STDOUT, text=True, errors="replace", start_new_session=True)
watchdog = threading.Timer(1200, lambda: os.killpg(proc.pid, signal.SIGKILL))
watchdog.start()
result = None
for line in proc.stdout:
    print(line, end="", flush=True)
    cue = re.search(r"\[KAMADO-CUE\] (\w+) ([-\d ]+)", line)
    if cue:
        perform(cue.group(1), [int(v) for v in cue.group(2).split()])
    done = re.search(r"\[KAMADO-RESULT\] passed=(\d+) failed=(\d+)", line)
    if done:
        result = (int(done.group(1)), int(done.group(2)))
proc.wait()
watchdog.cancel()
print("driver result:", result, "gradle exit:", proc.returncode)
sys.exit(0 if result and result[1] == 0 and result[0] > 0 else 1)
