# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Fails where the iOS share extension's page script no longer runs the steps of the Kotlin one. Safari runs
`app/ios/iosApp/ShareExtension/PageText.js` in a page shared to Campfire; it is a copy, kept by hand, of
`PAGE_SNAPSHOT_SCRIPT` with every `$PAGE_*_SCRIPT` part it names written in. The extension runs on no CI runner and on
no machine but a Mac, so a change made to the Kotlin script alone shows up only as a slower or different import on an
iPhone.

The Kotlin script is assembled as `tools/page-model/collect.py` assembles it (each raw string constant of the `page`
package written in where `PAGE_SNAPSHOT_SCRIPT` names it), its body taken between `(() => {` and `})()`, and compared
with `readPage()`'s body, with exactly two differences allowed: `PageText.js` returns the object rather than its JSON,
since Safari's `completionFunction` takes an object, and reads `document.location.href`. Blank lines and trailing
whitespace are left out; comments are compared too. Both files hold characters outside ASCII, so they are read as
UTF-8 by name.

The rule is of two files, which differ on purpose between the Kotlin edit and the JavaScript one, so it is judged at a
commit (the pre-commit hook and `tests.yml`), never after an edit. Exits 1 on a difference.
"""

import difflib
import os
import re
import sys

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
PAGE_PACKAGE = os.path.join(
    ROOT,
    "data", "source", "remote", "implementation", "src", "commonMain", "kotlin",
    "com", "pandulapeter", "campfire", "data", "source", "remote", "implementation", "page",
)
PAGE_TEXT = os.path.join(ROOT, "app", "ios", "iosApp", "ShareExtension", "PageText.js")

CONSTANT = re.compile(r'(?:const )?val (\w+) = """(.*?)"""', re.S)
PART = re.compile(r"\$([A-Z_]+)\b")
SNAPSHOT = "PAGE_SNAPSHOT_SCRIPT"
KOTLIN_START = "(() => {"
KOTLIN_END = "})()"
JS_START = "function readPage() {"
JS_END = "}"
JS_AFTER = "var ExtensionPreprocessingJS = {"
DIFF_LINES = 60


def read(path):
    with open(path, encoding="utf-8") as file:
        return file.read()


def kotlin_script(page_package):
    """`PAGE_SNAPSHOT_SCRIPT` with every part it names written in, and the findings on the way."""
    constants = {}
    for name in sorted(os.listdir(page_package)):
        if name.endswith(".kt"):
            for match in CONSTANT.finditer(read(os.path.join(page_package, name))):
                constants[match.group(1)] = match.group(2)
    if SNAPSHOT not in constants:
        return None, ["No page script defines %s." % SNAPSHOT]
    findings = []

    def write_in(match):
        name = match.group(1)
        if name not in constants:
            findings.append("%s names $%s, which no page script defines." % (SNAPSHOT, name))
            return match.group(0)
        return constants[name]

    return PART.sub(write_in, constants[SNAPSHOT]), findings


def between(lines, start, end, description):
    """The lines strictly between the first line `start` and the last line `end`, or the finding naming what is missing."""
    stripped = [line.strip() for line in lines]
    if start not in stripped:
        return None, "%s has no line %r." % (description, start)
    first = stripped.index(start)
    last = len(stripped) - 1 - stripped[::-1].index(end) if end in stripped[first + 1:] else -1
    if last <= first:
        return None, "%s has no line %r after %r." % (description, end, start)
    return lines[first + 1:last], None


def expected_body(script):
    """The Kotlin script's body as `PageText.js` should hold it, or the finding naming a missing wrapper line."""
    body, finding = between(script.splitlines(), KOTLIN_START, KOTLIN_END, "The Kotlin page script")
    if body is None:
        return None, finding
    rewritten = []
    for line in body:
        line = re.sub(r"return JSON\.stringify\((\{text: .*\})\);$", r"return \1;", line)
        rewritten.append(line.replace("address: location.href", "address: document.location.href"))
    return rewritten, None


def actual_body(text):
    """`readPage()`'s body in `PageText.js`, or the finding naming a missing marker."""
    lines = text.splitlines()
    stripped = [line.rstrip() for line in lines]
    if JS_START not in stripped:
        return None, "PageText.js has no line %r." % JS_START
    if JS_AFTER not in stripped:
        return None, "PageText.js has no line %r." % JS_AFTER
    first = stripped.index(JS_START)
    after = stripped.index(JS_AFTER)
    closing = [index for index in range(first + 1, after) if stripped[index] == JS_END]
    if not closing:
        return None, "PageText.js has no line %r closing readPage() before %r." % (JS_END, JS_AFTER)
    return lines[first + 1:closing[-1]], None


def compared(lines):
    return [line.rstrip() for line in lines if line.strip()]


def check(page_package=PAGE_PACKAGE, page_text=PAGE_TEXT):
    """The findings: empty where `PageText.js` runs the Kotlin page script's steps."""
    script, findings = kotlin_script(page_package)
    if script is None or findings:
        return findings
    expected, finding = expected_body(script)
    if finding:
        return [finding]
    actual, finding = actual_body(read(page_text))
    if finding:
        return [finding]
    expected, actual = compared(expected), compared(actual)
    if expected == actual:
        return []
    diff = list(difflib.unified_diff(expected, actual, "Kotlin page scripts", "PageText.js", n=2, lineterm=""))
    return [
        "PageText.js no longer runs PAGE_SNAPSHOT_SCRIPT's steps (PageSnapshotScript.kt and the page scripts it writes in);"
        " make the same change there:\n" + "\n".join(diff[:DIFF_LINES])
    ]


def main(page_package=PAGE_PACKAGE, page_text=PAGE_TEXT):
    findings = check(page_package, page_text)
    for finding in findings:
        print(finding, file=sys.stderr)
    return 1 if findings else 0


if __name__ == "__main__":
    sys.exit(main())
