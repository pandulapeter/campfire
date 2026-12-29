# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import random
import re
import unittest

from random_android_run import GESTURES_PER_ROUND, excuse, gestures, main_thread, played, records, stack

SEPARATOR = "=" * 40 + "\n"
IDLE = "  at android.os.MessageQueue.nativePollOnce(Native method)\n  at android.os.Looper.loop(Looper.java:398)\n"
BUSY = "  at java.lang.Thread.sleep(Native method)\n  at a.b.c.run(SourceFile:12)\n"


def entry(written="2026-12-29 09:17:07", process="com.pandulapeter.campfire", body=""):
    return f"{written} data_app_anr (compressed text, 24810 bytes)\nSystemUptimeMs: 945435\nProcess: {process}\nPID: 6726\n{body}\n"


def anr(frames, waiting="11.92"):
    return entry(body=(
        "Subject: Input dispatching timed out\n\n----- Output from /proc/pressure/memory -----\nsome avg10=99.00 avg60=0.00\n"
        f"----- Output from /proc/pressure/cpu -----\nsome avg10={waiting} avg60=41.58 avg300=46.02 total=1\n\n"
        f'"Signal Catcher" prio=10 tid=2 Runnable\n  at x.y.z(SourceFile:1)\n\n"main" prio=5 tid=1 Native\n  | group="main" sCount=1\n{frames}\n'
        '"Worker" prio=5 tid=9 Waiting\n  at worker.Frame.run(SourceFile:3)\n'
    ))


def native(*libraries):
    frames = "".join(f"      #{index:02} pc 00000000000{index}  {library} (offset 0x1)\n" for index, library in enumerate(libraries))
    return entry(body=f"signal 11 (SIGSEGV), code 1\nbacktrace:\n{frames}")


class GesturesTest(unittest.TestCase):
    def test_the_same_seed_makes_the_same_gestures(self):
        self.assertEqual(gestures(random.Random(7), 1080, 2400, 200), gestures(random.Random(7), 1080, 2400, 200))
        self.assertNotEqual(gestures(random.Random(7), 1080, 2400, 200), gestures(random.Random(8), 1080, 2400, 200))

    def test_every_point_is_on_the_screen_as_it_is_turned(self):
        across, down = 720, 1280
        for line in gestures(random.Random(3), 720, 1280, 5000):
            name, values = re.fullmatch(r"(\w+)\((.*)\)", line).groups()
            values = values.split(",")
            if name == "RotateScreen":
                across, down = (720, 1280) if int(values[0]) % 180 == 0 else (1280, 720)
            points = {"Tap": 1, "PressAndHold": 1, "Drag": 2, "PinchZoom": 4}.get(name, 0)
            for x, y in zip(values[0:points * 2:2], values[1:points * 2:2]):
                self.assertTrue(0 <= int(x) < across and 0 <= int(y) < down, line)

    def test_no_key_leaves_for_the_system(self):
        lines = "\n".join(gestures(random.Random(3), 720, 1280, 5000))
        self.assertIn("KEYCODE_BACK", lines)
        self.assertNotRegex(lines, "HOME|RECENT|APP_SWITCH|POWER|SLEEP")


class PlayedTest(unittest.TestCase):
    def output(self, lines, count):
        """What monkey logs of the first count lines: a pause for each of the script's own and for each finger held down."""
        output = []
        for line in lines[:count]:
            name, values = re.fullmatch(r"(\w+)\((.*)\)", line).groups()
            if name in ("UserWait", "Tap", "PressAndHold"):
                output.append(f"Wait Event for {values.split(',')[-1]} milliseconds")
        return "\n".join(output)

    def test_it_ends_with_the_gesture_the_round_broke_off_at(self):
        lines = gestures(random.Random(5), 1080, 2400, GESTURES_PER_ROUND)
        ends = [index for index, line in enumerate(lines) if line.startswith("UserWait") and not line.endswith("(45)")]
        self.assertEqual(len(ends), GESTURES_PER_ROUND)
        for end, after in zip(ends, ends[1:]):
            made = [line for line in lines[:after] if not line.startswith("UserWait")]
            self.assertEqual(played(lines, self.output(lines, end + 1)), made)

    def test_a_whole_round_is_all_of_it(self):
        lines = gestures(random.Random(5), 1080, 2400, GESTURES_PER_ROUND)
        self.assertEqual(played(lines, self.output(lines, len(lines))), [line for line in lines if not line.startswith("UserWait")])


class RecordsTest(unittest.TestCase):
    def test_only_the_apps_records_since_the_start_count(self):
        dump = "Drop box contents: 4 entries\n\n" + "".join(SEPARATOR + each for each in [
            entry("2026-12-29 09:00:00"),
            entry("2026-12-29 09:17:07"),
            entry("2026-12-29 09:18:00", process="com.android.systemui"),
            entry("2026-12-29 09:19:00", process="com.pandulapeter.campfire.debug"),
        ])
        self.assertEqual([written for written, _, _ in records(dump, "ANR", "2026-12-29 09:10:00")], ["2026-12-29 09:17:07"])

    def test_no_records_are_none(self):
        self.assertEqual(records("(No entries found.)\n", "crash", "2026-12-29 09:10:00"), [])


class ExcuseTest(unittest.TestCase):
    def test_a_main_thread_at_work_is_the_apps(self):
        self.assertIsNone(excuse("ANR", anr(BUSY)))

    def test_an_idle_main_thread_is_the_systems(self):
        self.assertIn("idle", excuse("ANR", anr(IDLE)))

    def test_a_machine_with_no_processor_to_give_is_the_emulators(self):
        self.assertIn("73.50 %", excuse("ANR", anr(BUSY, waiting="73.50")))

    def test_an_anr_without_a_stack_says_nothing(self):
        self.assertIn("no stack", excuse("ANR", entry()))

    def test_a_crash_is_the_apps_unless_android_had_died(self):
        self.assertIsNone(excuse("crash", entry(body="java.lang.IllegalStateException: Planted\n\tat a.b(SourceFile:1)")))
        self.assertIsNotNone(excuse("crash", entry(body="android.os.DeadSystemRuntimeException: android.os.DeadSystemException")))

    def test_a_native_crash_is_the_emulators_only_in_its_own_drivers(self):
        self.assertIsNone(excuse("native crash", native("/apex/com.android.runtime/lib64/bionic/libc.so", "/data/app/x/lib/arm64/libabc.so")))
        self.assertIsNone(excuse("native crash", native("/system/lib64/libhwui.so", "/vendor/lib64/hw/vulkan.ranchu.so")))
        self.assertIsNotNone(excuse("native crash", native("/apex/com.android.runtime/lib64/bionic/libc.so", "/vendor/lib64/hw/vulkan.ranchu.so")))


class StackTest(unittest.TestCase):
    def test_an_anr_is_told_by_its_main_thread_alone(self):
        text = stack("ANR", anr(BUSY))
        self.assertIn("Subject: Input dispatching timed out", text)
        self.assertIn("a.b.c.run", text)
        self.assertNotIn("worker.Frame", text)

    def test_a_record_without_a_main_thread_has_none(self):
        self.assertEqual(main_thread(entry()), "")


if __name__ == "__main__":
    unittest.main()
