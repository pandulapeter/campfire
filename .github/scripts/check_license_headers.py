# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2027.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Checks that every tracked source file starts with the MPL-2.0 header, for tests.yml.

The header is written in each language's own comment syntax (/* */ in Kotlin, # in Python and YAML, <!-- --> in XML
and Markdown), so what is looked for is its text rather than its exact lines: the two sentences every form carries,
within the first lines of the file. A file a tool writes and rewrites on its own (the run configurations, the Xcode
link, the baseline profiles) or one that is test data read byte for byte cannot carry one, and is allowed by name.

With --staged (.githooks/pre-commit) it also refuses a staged change to a file whose header ends in an earlier year than
the current one, whatever the file's kind. A file nobody edits keeps its year, so only a change is judged, and one only
moved is no change. --update-years writes the current year into the files a staged change would be refused for, in the
working tree alone, since staging is the committer's.
"""

import datetime
import fnmatch
import os
import re
import subprocess
import sys

HEADER_LINES = (
    "This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.",
    "https://mozilla.org/MPL/2.0/",
)

# How far into a file the header may start: an XML declaration or a shebang comes before it.
HEADER_SEARCH_LINES = 20

COPYRIGHT_YEAR = re.compile(r"(Copyright \(c\) Pandula Péter 2017-)(\d{4})")

CHECKED_EXTENSIONS = (".kt", ".kts", ".py", ".yml", ".yaml", ".js", ".cjs", ".mjs", ".ts", ".tsx", ".sh", ".swift", ".c", ".cpp", ".h", ".m")

ALLOWED = (
    ".idea/*",
    ".run/*",
    "gradle/wrapper/*",
    "*/src/main/generated/baselineProfiles/*",
    "*/src/desktopTest/resources/document/*",
    # abc2svg, bundled unmodified under its own license (LGPL-3.0-or-later), which a header of ours would change.
    "libs/abc/implementation/src/*/resources/abc2svg/*",
)


def is_checked(path):
    """Whether a tracked file has to carry the header: source, scripts, workflows, XML resources and every CLAUDE.md."""
    if any(fnmatch.fnmatch(path, pattern) for pattern in ALLOWED):
        return False
    name = os.path.basename(path)
    if name == "CLAUDE.md":
        return True
    if path.endswith(".xml"):
        return path.startswith("src/") or "/src/" in path
    return path.endswith(CHECKED_EXTENSIONS)


def has_header(text):
    head = "\n".join(text.splitlines()[:HEADER_SEARCH_LINES])
    return all(line in head for line in HEADER_LINES)


def missing_headers(paths, read):
    """The checked paths whose text, as read returns it, does not carry the header."""
    return [path for path in paths if is_checked(path) and not has_header(read(path))]


def with_year(text, year):
    """The text with its header's last year moved up to the given one, and unchanged where it has no header or is not behind."""
    lines = text.split("\n")
    for index, line in enumerate(lines[:HEADER_SEARCH_LINES]):
        match = COPYRIGHT_YEAR.search(line)
        if match:
            if int(match[2]) < year:
                lines[index] = f"{line[:match.start(2)]}{year}{line[match.end(2):]}"
            break
    return "\n".join(lines)


def outdated_years(paths, read, year):
    """The paths whose header, in the text read returns, ends in a year before the given one."""
    return [path for path in paths if (text := read(path)) != with_year(text, year)]


def tracked_files():
    output = subprocess.run(["git", "ls-files", "-z"], check=True, capture_output=True).stdout
    # A file deleted from the working tree and not yet committed is still listed, and has nothing left to check.
    return [path for path in output.decode("utf-8").split("\0") if path and os.path.isfile(path)]


def staged_files():
    """The files the staged change adds or edits, without the deleted ones and those moved as they were."""
    command = ["git", "diff", "--cached", "--raw", "--no-abbrev", "-M", "-z", "--diff-filter=AMR"]
    fields = iter(subprocess.run(command, check=True, capture_output=True).stdout.decode("utf-8").split("\0"))
    paths = []
    for field in fields:
        if field:
            _, _, before, after, status = field.split(" ")
            path = next(fields)
            if status.startswith("R"):
                path = next(fields)
            if before != after:
                paths.append(path)
    return paths


def read_staged(path):
    return subprocess.run(["git", "show", f":{path}"], capture_output=True).stdout.decode("utf-8", errors="replace")


def update_years(paths, year):
    for path in paths:
        # Undecodable bytes and line endings are written back as they were read.
        with open(path, encoding="utf-8", errors="surrogateescape", newline="") as file:
            text = file.read()
        with open(path, "w", encoding="utf-8", errors="surrogateescape", newline="") as file:
            file.write(with_year(text, year))
        print(path)


def read_file(path):
    with open(path, encoding="utf-8", errors="replace") as file:
        return file.read()


def main(arguments):
    year = datetime.date.today().year
    os.chdir(subprocess.run(["git", "rev-parse", "--show-toplevel"], check=True, capture_output=True, text=True).stdout.strip())
    if "--update-years" in arguments:
        update_years(outdated_years(staged_files(), read_staged, year), year)
        return 0
    outdated = outdated_years(staged_files(), read_staged, year) if "--staged" in arguments else []
    for path in outdated:
        print(f"{path} is edited, but its copyright header does not end in {year}.", file=sys.stderr)
    if outdated:
        print("Run python3 .github/scripts/check_license_headers.py --update-years, then stage these files again.", file=sys.stderr)
    missing = missing_headers(tracked_files(), read_file)
    for path in missing:
        print(f"::error file={path}::{path} does not start with the MPL-2.0 header.", file=sys.stderr)
    return 1 if missing or outdated else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
