# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Fails when a process of a release build that a CI script started did not turn its update check off.

Every launch in CI is marked as automated, so that the daily update check sends nothing from a runner (ui/update/CLAUDE.md),
and the app prints `Update check: off for this launch` once a process composes with the mark. The scripts cannot count
their processes (a link reaches a running one, Maestro starts them inside a flow), so the rule is checked per process
instead: every one that printed the app's start line (`Campfire <version> (<build>) started`) printed the marker too,
unless it printed `Screen tour started.`, the tour's, which is unmarked and offline by its definitions.

    marked_launches.py [--by-pid] --at-least N < LOG

Without `--by-pid` the log is iOS's process log (one process after another, each line behind a timestamp), split into
sessions at each start line; what comes before the first is the head a rotation cut and is ignored. With it the log is
Android's logcat in `-v threadtime`, where a session is a PID that printed the start line (a second activity of one
process prints it again); lines that are not threadtime lines (`--------- beginning of main`) are skipped. A PID reused
within one dump would only merge two sessions. `--at-least` fails a log with fewer sessions checked, so that a renamed
start line or an empty log cannot pass by finding nothing.
"""

import argparse
import re
import sys

START = re.compile(r"Campfire \S+ \(\w+\) started$")
MARKER = "Update check: off for this launch"
TOUR = "Screen tour started."
THREADTIME = re.compile(r"^\d\d-\d\d \d\d:\d\d:\d\d\.\d+\s+(\d+)\s+\d+\s+\w\s")


def sessions_in_order(lines):
    """Returns the sessions of a log written one process after another, each as (index, its lines)."""
    sessions = []
    for line in lines:
        if START.search(line):
            sessions.append((str(len(sessions) + 1), []))
        if sessions:
            sessions[-1][1].append(line)
    return sessions


def sessions_by_pid(lines):
    """Returns the sessions of a threadtime logcat dump, each as (PID, its lines), the PIDs that never started left out."""
    by_pid = {}
    for line in lines:
        match = THREADTIME.match(line)
        if match:
            by_pid.setdefault(match.group(1), []).append(line)
    return [(pid, session) for pid, session in by_pid.items() if any(START.search(line) for line in session)]


def unmarked_sessions(sessions):
    """Returns the sessions checked and those of them that are not marked; the tour's are not checked."""
    checked = [(name, lines) for name, lines in sessions if not any(TOUR in line for line in lines)]
    return checked, [(name, lines) for name, lines in checked if not any(MARKER in line for line in lines)]


def main(arguments, log=sys.stdin):
    parser = argparse.ArgumentParser()
    parser.add_argument("--by-pid", action="store_true")
    parser.add_argument("--at-least", type=int, required=True)
    options = parser.parse_args(arguments)
    lines = [line.rstrip("\r\n") for line in log]
    sessions = sessions_by_pid(lines) if options.by_pid else sessions_in_order(lines)
    checked, unmarked = unmarked_sessions(sessions)
    mark = "--ez com.pandulapeter.campfire.NO_UPDATE_CHECK true" if options.by_pid else "-CampfireNoUpdateCheck YES"
    if unmarked:
        names = ", ".join(f"{'PID ' if options.by_pid else 'session '}{name}" for name, _ in unmarked)
        print(f"::error::A release build's launch was not marked as automated ({mark}): {names}.")
        for name, session in unmarked:
            print(f"--- {name} ---")
            print("\n".join(session[:20]))
        return 1
    if len(checked) < options.at_least:
        print(f"::error::Only {len(checked)} launches of the release build found in its log, fewer than {options.at_least}: "
              f"has the start line ('Campfire <version> (<build>) started') changed?")
        return 1
    print(f"Every one of the {len(checked)} launches found was marked as automated.")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
