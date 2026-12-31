#!/usr/bin/env python3
# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""Runs a command once it is its turn among every worktree of the clone.

`build_queue.py build <command>`: one of SLOTS slots, since builds of several worktrees at once each take a Gradle daemon of
their own (6 GB, gradle.properties). While a branch lands, the last slot is the landing's alone, so that it waits for one
build at most, whoever else is in line. All others go in the order they came.
`build_queue.py landing <command>`: the one landing under way (.githooks/land), so that no branch is checked against a main
that another is about to move. The command and all it starts have CAMPFIRE_LANDING set.

The locks are the system's, on files in the git common directory: whatever ends their holder frees them.
"""

import os
import signal
import subprocess
import sys
import time

SLOTS = 2
POLL = float(os.environ.get("CAMPFIRE_QUEUE_POLL", "3"))


def taken(path):
    """The open file that holds the lock at [path] until it is closed, or None while another process holds it."""
    file = open(path, "a+b")
    try:
        if os.name == "nt":
            import msvcrt
            file.seek(0)
            msvcrt.locking(file.fileno(), msvcrt.LK_NBLCK, 1)
        else:
            import fcntl
            fcntl.flock(file, fcntl.LOCK_EX | fcntl.LOCK_NB)
        return file
    except OSError:
        file.close()
        return None


def is_landing(folder):
    file = taken(os.path.join(folder, "landing"))
    if file:
        file.close()
    return not file


def ticket(line, folder):
    """A place in [line]: a file named by when it came, which its owner holds locked for as long as it waits."""
    path = os.path.join(folder, f"{line}-{time.time_ns():020}-{os.getpid()}")
    return path, taken(path)


def is_first(line, folder, path):
    """Whether nobody who came before [path] still waits. What a killed one left behind is removed."""
    earlier = sorted(name for name in os.listdir(folder) if name.startswith(f"{line}-") and name < os.path.basename(path))
    for name in earlier:
        file = taken(os.path.join(folder, name))
        if not file:
            return False
        file.close()
        leave(os.path.join(folder, name))
    return True


def leave(path):
    try:
        os.remove(path)
    except OSError:
        pass


def turn(kind, folder):
    """The lock of [kind], or None while it is not its turn."""
    if kind == "landing":
        return taken(os.path.join(folder, "landing"))
    slots = range(1, SLOTS + 1)
    if os.environ.get("CAMPFIRE_LANDING"):
        slots = [SLOTS]
    elif is_landing(folder):
        slots = range(1, SLOTS)
    return next(filter(None, (taken(os.path.join(folder, f"slot-{slot}")) for slot in slots)), None)


def main(kind, command):
    common = subprocess.run(["git", "rev-parse", "--path-format=absolute", "--git-common-dir"], check=True, capture_output=True, text=True)
    folder = os.path.join(common.stdout.strip(), "build-queue")
    os.makedirs(folder, exist_ok=True)
    # What a landing builds has a line, as it has a slot, of its own.
    line = "landed" if os.environ.get("CAMPFIRE_LANDING") else kind
    path, waiting = ticket(line, folder)
    lock = turn(kind, folder) if is_first(line, folder, path) else None
    if not lock:
        print("Waiting for another branch to land." if kind == "landing" else
              f"Waiting for a Gradle slot: {SLOTS} builds of this clone are running, or one and a landing.", file=sys.stderr, flush=True)
    while not lock:
        time.sleep(POLL)
        lock = turn(kind, folder) if is_first(line, folder, path) else None
    leave(path)
    if waiting:
        waiting.close()
    if kind == "landing":
        os.environ["CAMPFIRE_LANDING"] = "1"
    # The lock is not inherited (PEP 446): the daemon Gradle leaves behind would hold it for as long as it lives.
    # Both commands are shell scripts, which Windows does not start by themselves.
    process = subprocess.Popen(["sh", *command] if os.name == "nt" else command)
    signal.signal(signal.SIGTERM, lambda *_: process.terminate())
    # The terminal sends it to the command as well, whose end is what is waited for.
    signal.signal(signal.SIGINT, signal.SIG_IGN)
    status = process.wait()
    return status if status >= 0 else 128 - status


if __name__ == "__main__":
    if len(sys.argv) < 3 or sys.argv[1] not in ("build", "landing"):
        print(__doc__, file=sys.stderr)
        sys.exit(2)
    sys.exit(main(sys.argv[1], sys.argv[2:]))
