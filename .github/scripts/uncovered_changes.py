# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""The places in the shared UI changed since a revision that no UI test runs, for cover-changes.yml's agent.

Two lists, read from the JaCoCo report of the UI tests (`ui_test_coverage.init.gradle`):
- the changed lines of the :presentation modules' main sources that hold code and that no test ran;
- every place that calls a declaration the change touched, where no test ran that call. A change is most often
  checked only where it was made; a component shown elsewhere too (a popup measuring it differently, another screen)
  is where it breaks unseen.

Prints nothing when every such place ran, so the workflow knows there is nothing for the agent to do.
"""

import argparse
import os
import re
import subprocess
import sys
import xml.etree.ElementTree as ElementTree

SOURCE = re.compile(r"^presentation/[^/]+/src/[A-Za-z]+Main/kotlin/(.+\.kt)$")
HUNK = re.compile(r"^@@ -\d+(?:,\d+)? \+(\d+)(?:,(\d+))? @@")
DECLARATION = re.compile(r"\b(?:fun|class|object|interface)\s+(?:<[^>]*>\s*)?(?:[\w.]+\.)?([A-Za-z_]\w*)")
# Names too common to find their callers by: a call of one of them is far more often of something else.
COMMON_NAMES = {
    "invoke", "copy", "equals", "hashCode", "toString", "content", "values",
    "show", "hide", "start", "stop", "open", "close", "layout", "measure", "draw", "clear", "reset", "update",
}
MAX_PLACES = 60


def changed_lines(diff):
    """The new line numbers each file of a `git diff -U0` gained or changed, by path."""
    lines, path = {}, None
    for line in diff.splitlines():
        if line.startswith("+++ "):
            path = line[6:] if line.startswith("+++ b/") else None
        elif path and (match := HUNK.match(line)):
            start, count = int(match.group(1)), int(match.group(2) or "1")
            lines.setdefault(path, set()).update(range(start, start + count))
    return {path: numbers for path, numbers in lines.items() if SOURCE.match(path) and numbers}


def coverage(report):
    """Whether a test ran each line that holds code, keyed by the source's path within its package folders."""
    lines = {}
    for package in ElementTree.parse(report).getroot().iter("package"):
        for source in package.iter("sourcefile"):
            key = f"{package.get('name')}/{source.get('name')}"
            for line in source.iter("line"):
                if int(line.get("mi")) + int(line.get("ci")) > 0:
                    lines.setdefault(key, {})[int(line.get("nr"))] = int(line.get("ci")) > 0
    return lines


def key_of(path):
    return SOURCE.match(path).group(1)


def touched_declarations(text, numbers):
    """The names of the declarations whose bodies hold one of the line [numbers] of [text]: each line's nearest above."""
    source = text.splitlines()
    names = set()
    for number in numbers:
        for line in reversed(source[:number]):
            if not line.lstrip().startswith(("//", "*", "/*")) and (match := DECLARATION.search(line)):
                names.add(match.group(1))
                break
    return {name for name in names if len(name) > 3 and name not in COMMON_NAMES}


def callers(sources, names):
    """Every line of [sources] (path to text) that calls one of [names], its declaration's own line left out."""
    if not names:
        return []
    # A generic call's type arguments follow the name at once (`Foo<T>(`), where a comparison has a space (`start < end`).
    call = re.compile(r"\b(" + "|".join(sorted(map(re.escape, names))) + r")(?:\s*[({]|<)")
    places = []
    for path, text in sources.items():
        for number, line in enumerate(text.splitlines(), start=1):
            if call.search(line) and not DECLARATION.search(line):
                places.append((path, number, line.strip()))
    return places


def uncovered(changed, lines_run, sources):
    """The changed lines and the callers that no test ran, each as (path, line number, line text)."""
    unrun_changes = []
    names = set()
    for path, numbers in sorted(changed.items()):
        text = sources.get(path, "")
        source = text.splitlines()
        ran = lines_run.get(key_of(path), {})
        unrun_changes += [(path, number, source[number - 1].strip()) for number in sorted(numbers) if ran.get(number) is False]
        names |= touched_declarations(text, numbers)
    unrun_callers = [
        place for place in callers(sources, names)
        if lines_run.get(key_of(place[0]), {}).get(place[1]) is False and place[:2] not in {change[:2] for change in unrun_changes}
    ]
    return unrun_changes, unrun_callers


def markdown(unrun_changes, unrun_callers):
    sections = []
    for title, places in (("Changed lines no UI test runs", unrun_changes), ("Callers of changed code no UI test runs", unrun_callers)):
        if places:
            shown = [f"- `{path}:{number}`: `{text}`" for path, number, text in places[:MAX_PLACES]]
            if len(places) > MAX_PLACES:
                shown.append(f"- … and {len(places) - MAX_PLACES} more.")
            sections.append(f"## {title}\n\n" + "\n".join(shown))
    return "\n\n".join(sections)


def main(arguments=None):
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--base", required=True, help="the revision the changes are counted from")
    parser.add_argument("--report", required=True, help="the UI tests' JaCoCo XML report")
    options = parser.parse_args(arguments)
    diff = subprocess.run(["git", "diff", "-U0", "--no-color", options.base, "HEAD", "--", "presentation"],
                          check=True, capture_output=True, text=True).stdout
    changed = changed_lines(diff)
    if not changed:
        return
    tracked = subprocess.run(["git", "ls-files", "presentation"], check=True, capture_output=True, text=True).stdout.split()
    sources = {}
    for path in tracked:
        if SOURCE.match(path) and os.path.isfile(path):
            with open(path, encoding="utf-8") as file:
                sources[path] = file.read()
    text = markdown(*uncovered(changed, coverage(options.report), sources))
    if text:
        print(text)


if __name__ == "__main__":
    sys.exit(main())
