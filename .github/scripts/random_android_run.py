# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Uses the installed Android release build at random for a few minutes, and fails when the app crashes or stops responding.

The app reports no crash by itself (its privacy policy), and only a real Android runs its text input, configuration
changes, and process deaths. The offscreen random walk (tools/screenshots) has none of them.

Everything follows from the seed: rounds of about twenty seconds, each following one of the app's links or going on from
where it was, then some forty gestures a hand could make (`gestures`), played by Android's `monkey` from a script.
Between rounds the process is now and then killed in the background or its activity recreated, and the screen's and the
text's size change. Monkey's own random events are not used: they press Recents and Home, and start the app without the mark that keeps it from being
counted as a user's (ui/update/CLAUDE.md). The device is offline, its shade, Home, and Recents switched off.

What went wrong is read from the system's own records (`dumpsys dropbox`), the app's alone, so another process's fault
never fails the run. Nor does what only the emulator did to the app (`excuse`), which is printed as a warning.

    random_android_run.py --seed N --minutes 4 [--library FOLDER] [--mapping mapping.txt --retrace COMMAND]

`--library` is a folder of songs/ and setlists/ added to the app's library first, which needs a device that lets adb be
root. ANDROID_SERIAL picks one of several devices. The settings changed are put back at the end.
"""

import argparse
import random
import re
import shutil
import subprocess
import sys
import tempfile
import time

PACKAGE = "com.pandulapeter.campfire"
ACTIVITY = f"{PACKAGE}/.CampfireMainActivity"
NO_UPDATE_CHECK = f"--ez {PACKAGE}.NO_UPDATE_CHECK true"
SCRIPT = "/data/local/tmp/campfire-random-run.txt"
GESTURES_PER_ROUND = 40
# A pause's milliseconds past a multiple of this are the number of the gesture it follows, and HELD is no gesture's.
GESTURE_STEP = 50
HELD = 45
ROUNDS_PER_SETUP = 4

SCREENS = ["songs", "setlists", "backing", "metronome", "tuner", "chords", "scales", "settings", "new", "paste"]
# Width, height, and density: the device's own, the smallest supported, and a tablet's.
SIZES = [None, (720, 1280, 320), (1600, 2560, 320)]
FONT_SCALES = ["1.0", "2.0"]

TEXTS = ["la", "Am", "[C]", "{title:", "}", "x", "12", "#", "O"]
KEYS = ["ENTER", "DEL", "DPAD_UP", "DPAD_DOWN", "DPAD_LEFT", "DPAD_RIGHT", "TAB", "PAGE_DOWN", "PAGE_UP", "SPACE", "ESCAPE"]
# A keyboard's shortcuts, by which random hands reach what is behind several presses: the letters' and arrows' key codes,
# held with Ctrl, and now and then with Shift too.
SHORTCUTS = {"S": 47, "Z": 54, "A": 29, "X": 52, "C": 31, "V": 50, "F": 34, "R": 46, "E": 33, "N": 42, "K": 39, "B": 30,
             "ENTER": 66, "DPAD_UP": 19, "DPAD_DOWN": 20}
CTRL, SHIFT = 0x3000, 0x41

RECORDS = {"data_app_crash": "crash", "data_app_native_crash": "native crash", "data_app_anr": "ANR"}
# The emulator's own graphics drivers, which run inside the app's process.
EMULATOR_LIBRARIES = re.compile(r"ranchu|goldfish|swiftshader|_emulation|_enc\.so|libOpenglSystemCommon")
# The share of the last ten seconds in which something waited for a processor, past which a pause is the machine's.
BUSY_MACHINE = 60.0


def gestures(choice, width, height, count):
    """
    The lines of a monkey script making count random gestures on a screen of width by height pixels, held upright.

    Each ends in a pause whose length holds its number (`GESTURE_STEP`): monkey logs no touch, but every pause.
    """
    lines = []
    across, down = width, height
    for index in range(count):
        x, y = choice.randrange(across), choice.randrange(down)
        kind = choice.choices(
            ["tap", "double tap", "press", "drag", "pinch", "text", "key", "shortcut", "back", "rotate"],
            [42, 3, 4, 16, 4, 8, 8, 8, 5, 2],
        )[0]
        if kind == "tap":
            lines.append(f"Tap({x},{y},{HELD})")
        elif kind == "double tap":
            lines += [f"Tap({x},{y},{HELD})", f"UserWait({HELD})", f"Tap({x},{y},{HELD})"]
        elif kind == "press":
            lines.append(f"PressAndHold({x},{y},{GESTURE_STEP * 14 + HELD})")
        elif kind == "drag":
            # Along one axis mostly, as a hand scrolls or turns a page.
            straight = choice.random() < 0.8
            vertical = choice.random() < 0.6
            to_x = x + choice.randint(-20, 20) if straight and vertical else choice.randrange(across)
            to_y = y + choice.randint(-20, 20) if straight and not vertical else choice.randrange(down)
            lines.append(f"Drag({x},{y},{min(max(to_x, 0), across - 1)},{to_y if 0 <= to_y < down else y},{choice.choice([5, 10, 25])})")
        elif kind == "pinch":
            points = [choice.randrange(limit) for _ in range(4) for limit in (across, down)]
            lines.append(f"PinchZoom({','.join(map(str, points))},10)")
        elif kind == "text":
            lines.append(f"DispatchString({choice.choice(TEXTS)})")
        elif kind == "key":
            lines.append(f"DispatchPress(KEYCODE_{choice.choice(KEYS)})")
        elif kind == "shortcut":
            # Save more often than the rest, since only what is saved can be lost.
            code = SHORTCUTS["S"] if choice.random() < 0.3 else choice.choice(list(SHORTCUTS.values()))
            held = CTRL | (SHIFT if choice.random() < 0.25 else 0)
            lines += [f"DispatchKey(-1,-1,{action},{code},0,{held},-1,0)" for action in (0, 1)]
        elif kind == "back":
            lines.append("DispatchPress(KEYCODE_BACK)")
        else:
            degrees = choice.choice([0, 90, 180, 270])
            across, down = (width, height) if degrees % 180 == 0 else (height, width)
            lines.append(f"RotateScreen({degrees},0)")
        lines.append(f"UserWait({GESTURE_STEP * choice.choice([1, 1, 3, 8]) + index})")
    return lines


def played(lines, output):
    """The gestures of lines that monkey's output says were made, and the one it was at, without the pauses."""
    pauses = [int(each) for each in re.findall(r"^Wait Event for (\d+) milliseconds", output, re.MULTILINE)]
    done = sum(1 for each in pauses if each % GESTURE_STEP != HELD)
    ends = [index for index, line in enumerate(lines) if line.startswith("UserWait") and not line.endswith(f"({HELD})")]
    until = ends[min(done, len(ends) - 1)] if ends else 0
    return [line for line in lines[:until + 1] if not line.startswith("UserWait")]


def monkey_script(lines):
    return "\n".join(["type= raw events", "count= 1", "speed= 1.0", "start data >>", *lines, ""])


def records(dump, kind, since):
    """The app's records of a kind in what `dumpsys dropbox --print` wrote, those before since ("YYYY-MM-DD HH:MM:SS") left out."""
    entries = []
    for entry in dump.split("=" * 40 + "\n")[1:]:
        written = entry[:19]
        process = re.search(r"^Process: (\S+)", entry, re.MULTILINE)
        if process and process.group(1).split(":")[0] == PACKAGE and written >= since:
            entries.append((written, kind, entry))
    return entries


def main_thread(entry):
    """The main thread's part of an ANR's record, empty where it has none."""
    match = re.search(r'^"main" .*?(?=^\s*$|\Z)', entry, re.MULTILINE | re.DOTALL)
    return match.group(0) if match else ""


def excuse(kind, entry):
    """Why a record says nothing about the app, None where it does."""
    if kind == "ANR":
        thread = main_thread(entry)
        frames = re.findall(r"^\s+at (\S+?)\(", thread, re.MULTILINE)
        if not frames:
            return "the system recorded no stack of the main thread"
        if frames[0] == "android.os.MessageQueue.nativePollOnce":
            return "the main thread was idle, waiting for the system"
        busy = re.search(r"/proc/pressure/cpu -----\s+some avg10=([\d.]+)", entry)
        if busy and float(busy.group(1)) >= BUSY_MACHINE:
            return f"the emulator had no processor to give ({busy.group(1)} % of the time)"
    if kind == "crash" and "android.os.DeadSystem" in entry:
        return "Android itself had died"
    if kind == "native crash":
        frames = re.findall(r"^\s+#\d+ pc \S+\s+(\S+)", entry, re.MULTILINE)
        own = next((frame for frame in frames if not re.search(r"/libc\.so|/liblog\.so|/libbase\.so|\[vdso\]", frame)), "")
        if EMULATOR_LIBRARIES.search(own):
            return f"the emulator's graphics driver failed ({own})"
    return None


def stack(kind, entry):
    """What of a record tells its cause: the main thread of an ANR, a native crash's first thread, else all of it."""
    if kind == "ANR":
        reason = re.search(r"^Subject: .*", entry, re.MULTILINE)
        return "\n".join(filter(None, [reason and reason.group(0), main_thread(entry)]))
    return "\n".join(entry.splitlines()[:120])


class DeviceGone(Exception):
    """The device no longer answers, which is its own fault."""


class Device:
    def adb(self, *arguments, timeout=60):
        try:
            result = subprocess.run(["adb", *arguments], capture_output=True, text=True, errors="replace", timeout=timeout)
            return result.stdout + result.stderr
        except subprocess.TimeoutExpired:
            return ""

    def shell(self, command, timeout=60):
        return self.adb("shell", command, timeout=timeout)

    def push_text(self, text, path):
        with tempfile.NamedTemporaryFile("w", suffix=".txt", encoding="utf-8") as file:
            file.write(text)
            file.flush()
            self.adb("push", file.name, path)

    def size(self):
        sizes = re.findall(r"(\d+)x(\d+)", self.shell("wm size"))
        if not sizes:
            raise DeviceGone()
        return tuple(map(int, sizes[-1]))

    def faults(self, since):
        found = []
        for tag, kind in RECORDS.items():
            found += records(self.shell(f"dumpsys dropbox --print {tag}", timeout=120), kind, since)
        return sorted(found)

    def noticed(self):
        """Whether the system logged a crash or an ANR of the app since last asked; its record comes up to half a minute later."""
        events = self.shell("logcat -b events -d -s am_crash am_anr; logcat -b events -c")
        return re.search(rf",{re.escape(PACKAGE)}[,:]", events) is not None


def set_up(device, library):
    device.shell("cmd connectivity airplane-mode enable; svc power stayon true; input keyevent WAKEUP; wm dismiss-keyguard")
    device.shell("settings put global hide_error_dialogs 1; settings put system accelerometer_rotation 0")
    device.shell("cmd statusbar send-disable-flag statusbar-expansion notification-alerts home recents")
    device.shell(f"am force-stop {PACKAGE}")
    if library:
        device.adb("root")
        device.adb("wait-for-device")
        device.shell("rm -rf /data/local/tmp/campfire-random-library")
        device.adb("push", library, "/data/local/tmp/campfire-random-library")
        files = f"/data/data/{PACKAGE}/files"
        device.shell(
            f"for kind in songs setlists files; do mkdir -p {files}/library/$kind; "
            f"cp /data/local/tmp/campfire-random-library/$kind/* {files}/library/$kind/; done; "
            f"chown -R $(stat -c %u:%g {files}) {files}; restorecon -R {files}; rm -r /data/local/tmp/campfire-random-library"
        )


def reset(device):
    device.shell("wm size reset; wm density reset; settings put system font_scale 1.0; cmd uimode night no")
    device.shell("cmd statusbar send-disable-flag none; settings put global hide_error_dialogs 0; wm user-rotation free")
    device.shell(f"cmd connectivity airplane-mode disable; rm -f {SCRIPT}")


def library_links(device):
    """The links of the library's songs, their editors, and its setlists, those with a name a shell takes as it is."""
    files = f"/data/data/{PACKAGE}/files/library"
    songs = re.findall(r"^([\w-]+)\.cho$", device.shell(f"ls {files}/songs"), re.MULTILINE | re.ASCII)
    setlists = re.findall(r"^([\w-]+)\.setlist\.json$", device.shell(f"ls {files}/setlists"), re.MULTILINE | re.ASCII)
    return [f"song/{song}" for song in songs] * 2 + [f"song/{song}/edit" for song in songs] + [f"setlist/{setlist}" for setlist in setlists] * 3


def next_setup(device, choice):
    size, font = choice.choice(SIZES), choice.choice(FONT_SCALES)
    screen = f"wm size {size[0]}x{size[1]}; wm density {size[2]}" if size else "wm size reset; wm density reset"
    # The editor's draft would keep every link after it from being followed.
    device.shell(f"am force-stop {PACKAGE}; rm -f /data/data/{PACKAGE}/files/preferences/editor-draft.json")
    device.shell(f"{screen}; settings put system font_scale {font}")
    print(f"Setup: {'the device’s own size' if not size else '%d x %d at %d' % size}, text {font}.", flush=True)


def interrupt(device, choice):
    """Does to the app, or not, what Android does to it between two uses."""
    kind = choice.choices(["", "killed in the background", "activity recreated"], [50, 25, 25])[0]
    if kind == "killed in the background":
        device.shell(f"am start -a android.intent.action.MAIN -c android.intent.category.HOME; sleep 3; am kill {PACKAGE}")
    elif kind == "activity recreated":
        # The one configuration change the shell can make that the manifest leaves to Android. "Don't keep activities"
        # would do the same, but the system reads that setting only as it boots.
        night = "no" if "yes" in device.shell("cmd uimode night") else "yes"
        device.shell(f"cmd uimode night {night}")
    if kind:
        print(kind, flush=True)


def play_round(device, choice, links):
    """Plays one round and returns how many events it sent and the gestures it got through."""
    path = choice.choice(links if links and choice.random() < 0.7 else SCREENS)
    is_link = choice.random() < 0.6
    target = f"-a android.intent.action.VIEW -d 'campfire://{path}' {PACKAGE}" if is_link else f"-n {ACTIVITY}"
    print(f"campfire://{path}" if is_link else "going on", flush=True)
    device.shell(f"wm user-rotation lock 0; am start -W {NO_UPDATE_CHECK} {target}")
    width, height = device.size()
    lines = gestures(choice, width, height, GESTURES_PER_ROUND)
    device.push_text(monkey_script(lines), SCRIPT)
    output = device.shell(f"monkey -p {PACKAGE} -v -v -v -f {SCRIPT} 1", timeout=300)
    return sum(map(int, re.findall(r"^Events injected: (\d+)", output, re.MULTILINE))), played(lines, output)


def report(device, fault, made, retraced):
    _, kind, entry = fault
    reason = excuse(kind, entry)
    text = retraced(stack(kind, entry))
    if reason:
        print(f"::warning::A fault that is not the app's ({kind}): {reason}.\n{text}", flush=True)
        return False
    print(f"::error::The Android release build did not survive a random use: {kind}.\n{text}")
    print("--- the last gestures ---\n" + "\n".join(made[-20:]))
    print("--- the app's log ---\n" + "\n".join(device.shell("logcat -d -s System.out").splitlines()[-40:]), flush=True)
    return True


def retracer(mapping, command):
    def retraced(text):
        if not mapping or not command or not shutil.which(command):
            return text
        result = subprocess.run([command, mapping], input=text, capture_output=True, text=True, errors="replace")
        return result.stdout if result.returncode == 0 and result.stdout else text
    return retraced


def main(arguments):
    parser = argparse.ArgumentParser()
    parser.add_argument("--seed", type=int, required=True)
    parser.add_argument("--minutes", type=float, default=4)
    parser.add_argument("--library")
    parser.add_argument("--mapping")
    parser.add_argument("--retrace")
    options = parser.parse_args(arguments)
    device = Device()
    choice = random.Random(options.seed)
    print(f"Using the Android release build at random for {options.minutes:g} minutes, seed {options.seed}.", flush=True)
    set_up(device, options.library)
    since = device.shell("date '+%Y-%m-%d %H:%M:%S'").strip()
    links = library_links(device)
    seen, rounds, events = 0, 0, 0
    device.noticed()
    end = time.monotonic() + options.minutes * 60
    try:
        while time.monotonic() < end:
            if rounds % ROUNDS_PER_SETUP == 0:
                next_setup(device, choice)
            sent, made = play_round(device, choice, links)
            interrupt(device, choice)
            rounds += 1
            events += sent
            if device.noticed():
                for _ in range(45):
                    faults = device.faults(since)
                    if len(faults) > seen:
                        break
                    time.sleep(1)
                if any([report(device, fault, made, retracer(options.mapping, options.retrace)) for fault in faults[seen:]]):
                    print(f"Again with: --seed {options.seed}. It was round {rounds}.")
                    return 1
                if len(faults) == seen:
                    print("::warning::The system logged a crash or an ANR of the app, and kept no record of it.")
                seen = len(faults)
    except DeviceGone:
        print(f"::warning::The emulator stopped answering after {rounds} rounds, which says nothing about the app.")
    finally:
        reset(device)
    if not events:
        print("::error::Not one event reached the device: the random use of the Android release build did not run.")
        return 1
    print(f"The app survived {events} events in {rounds} rounds.")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
