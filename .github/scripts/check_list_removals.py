# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Fails on a `removeFirst()` or `removeLast()` call in Kotlin on anything but an `ArrayDeque`. Compiled against a current
Android SDK or JDK, the call on a `MutableList` is `java.util.List`'s own method, which Android has only from 15 on: the
desktop tests pass, and the app crashes on every older device with a NoSuchMethodError. `removeFirstOrNull()`,
`removeLastOrNull()`, and `removeAt()` are safe everywhere. Every Kotlin file is checked, since code moves between source
sets.

The receiver has to be a name the same file declares as an `ArrayDeque`; any other one is reported.

With paths it checks those files, without them every tracked Kotlin file; exits 1 on any finding.
"""

import os
import re
import subprocess
import sys

from check_regexes import tokens

CALL = re.compile(r"(?:\b(\w+)\s*\??\.\s*)?(?<!\w)(removeFirst|removeLast)\(\)")


def findings(text):
    """(line, call) of every call in Kotlin source, outside its comments and strings, that may be on a plain list."""
    spans = [(start, end) for start, end, _ in tokens(text)]
    return [
        (text.count("\n", 0, call.start(2)) + 1, call.group(0))
        for call in CALL.finditer(text)
        if not any(start <= call.start(2) < end for start, end in spans)
        and not (call.group(1) and re.search(rf"\b{call.group(1)}\s*[:=].*\bArrayDeque\b", text))
    ]


def main(arguments):
    paths = arguments or subprocess.run(
        ["git", "ls-files", "*.kt", "*.kts"], check=True, capture_output=True, text=True,
    ).stdout.splitlines()
    report = []
    # A tracked file deleted in the working tree (a partial commit beside a pending deletion) has nothing to check.
    for path in filter(os.path.isfile, paths):
        with open(path, encoding="utf-8") as file:
            report += [f"{path}:{line}: {call}" for line, call in findings(file.read())]
    if report:
        print("\n".join(report))
        print("Call removeFirstOrNull(), removeLastOrNull(), or removeAt() above, or declare the receiver as an ArrayDeque: "
              "a list's removeFirst() and removeLast() crash on Android 14 and older.", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
