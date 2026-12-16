# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""The places of the shared UI that no UI test runs, for ui-test-gaps.yml's agent, the newest first.

Read from the JaCoCo report of the UI tests (`ui_test_coverage.init.gradle`), in two parts:
- Changed since a revision: the changed lines of the :presentation modules' main sources that hold code and that no
  test ran, and every place that calls a declaration the change touched where no test ran that call. A change is most
  often checked only where it was made; a component shown elsewhere too (a popup measuring it differently, another
  screen) is where it breaks unseen.
- Older gaps: a slice of the other files of the shared code with lines no test runs, a different slice each run
  (`--offset`), so that what the agent cannot reach from the desktop never holds up the rest of the app.

Each file is one line naming its ranges, and no change is ever cut from the list: the next run counts from this one's
commit, so a change left out here would not come up again as one.

Prints nothing when there is nothing to list, so the workflow knows the agent has nothing to do.
"""

import argparse
import os
import re
import subprocess
import sys
import xml.etree.ElementTree as ElementTree

SOURCE = re.compile(r"^presentation/[^/]+/src/[A-Za-z]+Main/kotlin/(.+\.kt)$")
SHARED_SOURCE = re.compile(r"^presentation/[^/]+/src/commonMain/kotlin/")
HUNK = re.compile(r"^@@ -\d+(?:,\d+)? \+(\d+)(?:,(\d+))? @@")
DECLARATION = re.compile(r"\b(?:fun|class|object|interface)\s+(?:<[^>]*>\s*)?(?:[\w.]+\.)?([A-Za-z_]\w*)")
# Names too common to find their callers by: a call of one of them is far more often of something else.
COMMON_NAMES = {
    "invoke", "copy", "equals", "hashCode", "toString", "content", "values",
    "show", "hide", "start", "stop", "open", "close", "layout", "measure", "draw", "clear", "reset", "update",
}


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
                places.append((path, number))
    return places


def uncovered(changed, lines_run, sources):
    """The changed lines and the callers that no test ran, each as [by_file] lists them."""
    unrun_changes = {}
    names = set()
    for path, numbers in sorted(changed.items()):
        text = sources.get(path, "")
        ran = lines_run.get(key_of(path), {})
        if unrun := {number for number in numbers if ran.get(number) is False}:
            unrun_changes[path] = unrun
        names |= touched_declarations(text, numbers)
    unrun_callers = {}
    for path, number in callers(sources, names):
        if lines_run.get(key_of(path), {}).get(number) is False and number not in unrun_changes.get(path, ()):
            unrun_callers.setdefault(path, set()).add(number)
    return by_file(unrun_changes, lines_run), by_file(unrun_callers, lines_run)


def by_file(places, lines_run):
    """[places] (path to line numbers) as (path, the number of lines, their ranges), the files with the most first."""
    files = []
    for path, numbers in places.items():
        # Any other line with code splits a range, one no test ran too: it is not one of the places.
        others = {number: number not in numbers for number in lines_run.get(key_of(path), {})}
        files.append((path, len(numbers), unrun_ranges(others)))
    return sorted(files, key=lambda file: (-file[1], file[0]))


def unrun_ranges(ran):
    """The runs of lines no test ran, as (first, last): lines without code between two such lines do not split a run."""
    ranges = []
    for number in sorted(ran):
        if ran[number]:
            continue
        if ranges and not any(ran.get(between) for between in range(ranges[-1][1] + 1, number)):
            ranges[-1] = (ranges[-1][0], number)
        else:
            ranges.append((number, number))
    return ranges


def older_gaps(lines_run, sources, listed, offset, count):
    """[count] of the shared sources with lines no test runs, but those in [listed], from the [offset]th slice on.

    Each is (path, the number of such lines, their ranges). The slices go round the files sorted by path, so that every
    file comes up in turn however the runs before went.
    """
    gaps = []
    for path in sorted(sources):
        if path in listed or not SHARED_SOURCE.match(path):
            continue
        ran = lines_run.get(key_of(path), {})
        unrun = sum(1 for was_run in ran.values() if not was_run)
        if unrun:
            gaps.append((path, unrun, unrun_ranges(ran)))
    if len(gaps) <= count:
        return gaps
    start = (offset * count) % len(gaps)
    return (gaps + gaps)[start:start + count]


def totals(lines_run, sources):
    """How many lines with code the shared sources have, and how many of them a test ran."""
    code = ran = 0
    for path in sources:
        if SHARED_SOURCE.match(path):
            lines = lines_run.get(key_of(path), {})
            code += len(lines)
            ran += sum(1 for was_run in lines.values() if was_run)
    return code, ran


def ranges_text(ranges):
    return ", ".join(str(first) if first == last else f"{first}–{last}" for first, last in ranges)


def files_text(files):
    return "\n".join(
        f"- `{path}` ({count} {'line' if count == 1 else 'lines'}): {ranges_text(ranges)}" for path, count, ranges in files)


def markdown(unrun_changes, unrun_callers, gaps, total):
    sections = []
    if unrun_changes:
        sections.append("## Changed lines no UI test runs\n\n" + files_text(unrun_changes))
    if unrun_callers:
        sections.append("## Callers of changed code no UI test runs\n\n" + files_text(unrun_callers))
    if gaps:
        sections.append("## Older gaps: lines no UI test runs\n\n" + files_text(gaps))
    if not sections:
        return ""
    code, ran = total
    return "\n\n".join(sections) + f"\n\nThe UI tests run {ran} of the shared UI's {code} lines with code."


def main(arguments=None):
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--base", required=True, help="the revision the changes are counted from")
    parser.add_argument("--report", required=True, help="the UI tests' JaCoCo XML report")
    parser.add_argument("--offset", type=int, default=0, help="which slice of the older gaps to list (the run's number)")
    parser.add_argument("--files", type=int, default=12, help="how many files of older gaps to list")
    options = parser.parse_args(arguments)
    diff = subprocess.run(["git", "diff", "-U0", "--no-color", options.base, "HEAD", "--", "presentation"],
                          check=True, capture_output=True, text=True).stdout
    tracked = subprocess.run(["git", "ls-files", "presentation"], check=True, capture_output=True, text=True).stdout.split()
    sources = {}
    for path in tracked:
        if SOURCE.match(path) and os.path.isfile(path):
            with open(path, encoding="utf-8") as file:
                sources[path] = file.read()
    lines_run = coverage(options.report)
    unrun_changes, unrun_callers = uncovered(changed_lines(diff), lines_run, sources)
    listed = {path for path, _, _ in unrun_changes + unrun_callers}
    gaps = older_gaps(lines_run, sources, listed, options.offset, options.files)
    text = markdown(unrun_changes, unrun_callers, gaps, totals(lines_run, sources))
    if text:
        print(text)


if __name__ == "__main__":
    sys.exit(main())
