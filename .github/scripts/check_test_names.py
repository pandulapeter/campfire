# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Fails on a backticked function name in the common or iOS tests of any module with a character only the JVM accepts.
The common tests also run on an Android device, whose DEX format takes in a name only letters, digits, a space, `$`,
`-`, `_`, and most characters past U+00A0: an ASCII apostrophe, comma, or plus fails the module's whole device test
build (write ’ for the apostrophe, “and” or a dash for the rest). Kotlin/Native refuses a comma too ("Name contains
illegal characters"), in the iOS tests as well. A test named that way passes `desktopTest`, and the device and iOS test
tasks, which the pre-commit hook never runs since they take minutes, find it only in CI, long after this check. The
other characters Kotlin/Native refuses the JVM refuses too, so `desktopTest` finds them.

With paths it checks those files, without them every tracked Kotlin file of every module's common and iOS tests;
exits 1 on any finding.
"""

import os
import re
import subprocess
import sys

TEST_SOURCE_SETS = ["commonTest", "iosTest"]
NAME = re.compile(r"\bfun\s+`([^`\n]*)`")
# DEX's SimpleNameChar (DEX version 040, Android 11, the device tests' minSdk), less what the JVM refuses already.
ALLOWED = re.compile(r"[A-Za-z0-9 $\-_ -῿‐-‧ ‰-퟿-￯\U00010000-\U0010ffff]*")


def findings(text):
    """(line, name) of every backticked function name in Kotlin source that DEX or Kotlin/Native refuses."""
    return [
        (text.count("\n", 0, match.start()) + 1, match.group(1))
        for match in NAME.finditer(text)
        if not ALLOWED.fullmatch(match.group(1))
    ]


def main(arguments):
    paths = arguments or subprocess.run(
        ["git", "ls-files", "--", *[f"*/src/{source_set}/*.kt" for source_set in TEST_SOURCE_SETS]],
        check=True, capture_output=True, text=True,
    ).stdout.splitlines()
    report = []
    # A tracked file deleted in the working tree (a partial commit beside a pending deletion) has nothing to check.
    for path in filter(os.path.isfile, paths):
        with open(path, encoding="utf-8") as file:
            report += [f"{path}:{line}: `{name}`" for line, name in findings(file.read())]
    if report:
        print("\n".join(report))
        print("Reword the test names above with only letters, digits, spaces, dashes, and ’ for an apostrophe: an Android "
              "device (DEX) refuses an ASCII apostrophe, comma, or plus, and Kotlin/Native a comma.", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
