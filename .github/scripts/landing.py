# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Knows whether the product code of a branch has been read, as it now stands, by someone who did not write it. Run by
.githooks/land, in the worktree of the branch.

What is read is the branch's product code against main, named by its patch ID: the ID stays the same through a rebase that
changes nothing, and any later edit, a fix for what a reader found above all, gives it another, so that a fix is read too.
Texts, documentation, tests, and build files have no ID and land unread. The reads are lines in a file named after the ID,
in the folder every worktree of the clone shares. Nothing keeps an author from writing one: this makes a read impossible to
forget, not to forge.

`--brief` prints what a reader is to do, `--read clear|found "<what>"` records a read, `--check` exits 1 while reads are
missing. `--hook` is the Claude Code hook before a shell command (.claude/settings.json): it refuses a fast-forward merge
typed by hand, which would go around all of this.
"""

import json
import os
import re
import subprocess
import sys

PRODUCT = re.compile(r"\.(kt|swift|c|h|js|mjs|html)$")
NOT_PRODUCT = re.compile(r"(^|/)src/\w*[tT]est/|^(tools|\.github|gradle|documentation)/|/testing/|/Generated\w*\.kt$")
# Up to this many changed lines a change is small, and one reader is enough. In a blind trial on four past landings one
# found 43 % of the defects known by then, and two, reading apart, 62 %.
SMALL = 60
BY_HAND = re.compile(r"\bgit\s+(?:-\S+\s+(?:[^\s-]\S*\s+)?)*merge\s[^|;&\n]*--ff-only")

BRIEF = """You did not write this change, and it is about to reach users on Android, iOS, macOS, Windows, Linux, and the web.
Break it: find an input, or a sequence of what a user or the system does, that ends in a wrong outcome.

The change:   git -C {top} diff {base} {head} -- . ':(exclude)*.md'
The tree:     {top} (read all of every class it changes, their callers, and the nearest CLAUDE.md; edit nothing)
{since}
Report scenarios only, each with the input or the sequence, the path through the code, the wrong outcome, and whether
someone loses work, reads something wrong, or is stuck (serious) or not (minor). Report also a second mechanism beside one
that did the job, and a test that would pass with its defect in place. Name what you could not settle by reading.

Then record the read, with `found` if anything is serious and `clear` if not:
  cd {top} && .githooks/land --read clear|found "<one line>"
"""


def git(*arguments, text=None):
    return subprocess.run(["git", *arguments], check=True, capture_output=True, text=True, input=text, errors="replace").stdout


def is_product(path):
    return bool(PRODUCT.search(path)) and not NOT_PRODUCT.search(path)


def product_change(base, head):
    """(patch ID, changed lines) of the product code between two commits; the ID is empty where there is none."""
    paths = [path for path in git("diff", "--name-only", "--no-renames", "-z", base, head).split("\0") if path and is_product(path)]
    if not paths:
        return "", 0
    # Without context lines, which a neighbouring change on main would alter under a branch that did not change.
    diff = git("diff", "-U0", "--no-renames", "--no-color", "--no-ext-diff", base, head, "--", *paths)
    lines = sum(line[:1] in "+-" and not line.startswith(("+++", "---")) for line in diff.splitlines())
    return git("patch-id", "--stable", text=diff).split(" ")[0], lines


def folder():
    path = os.path.join(git("rev-parse", "--path-format=absolute", "--git-common-dir").strip(), "landing-reads")
    os.makedirs(path, exist_ok=True)
    return path


def reads_in(directory):
    """Every read recorded, as (patch ID, commit read, verdict)."""
    reads = []
    for name in sorted(os.listdir(directory)):
        with open(os.path.join(directory, name), encoding="utf-8") as file:
            reads += [(name, *line.split(" ", 2)[:2]) for line in file.read().splitlines() if line]
    return reads


def missing_reads(patch, lines, commits, reads):
    """How many clear reads the change still lacks: two if it is not small, or one once two have read an earlier state of
    the same branch, since what is new to them is then a fix."""
    if not patch:
        return 0
    earlier = sum(commit in commits and read != patch for read, commit, _ in reads)
    clear = sum(read == patch and verdict == "clear" for read, _, verdict in reads)
    return max(0, (1 if lines <= SMALL or earlier >= 2 else 2) - clear)


def state():
    base = git("merge-base", "main", "HEAD").strip()
    head = git("rev-parse", "HEAD").strip()
    patch, lines = product_change(base, head)
    return base, head, patch, lines, git("rev-list", f"{base}..{head}").split()


def brief():
    base, head, _, _, commits = state()
    read = {commit for _, commit, _ in reads_in(folder())}
    last = next((commit for commit in commits if commit in read), None)
    since = f"Since its last read: git -C {{top}} diff {last} {head} (a fix breaks things too: start there)\n" if last and last != head else ""
    top = git("rev-parse", "--show-toplevel").strip()
    return BRIEF.format(top=top, base=base, head=head, since=since.format(top=top))


def record(verdict, summary):
    _, head, patch, _, _ = state()
    if not patch:
        return "No product code to read."
    with open(os.path.join(folder(), patch), "a", encoding="utf-8") as file:
        file.write(f"{head} {verdict} {' '.join(summary.split())}\n")
    return f"Recorded as {verdict}."


def main(arguments):
    if arguments[:1] == ["--hook"]:
        command = (json.load(sys.stdin).get("tool_input") or {}).get("command") or ""
        if BY_HAND.search(command):
            print("Land with .githooks/land, run in the branch's worktree: it rebases, checks that a fresh reader has read "
                  "the product code as it now stands, verifies, and merges (commit-messages skill).", file=sys.stderr)
            return 2
        return 0
    if arguments[:1] == ["--brief"]:
        print(brief())
        return 0
    if arguments[:1] == ["--read"] and len(arguments) == 3 and arguments[1] in ("clear", "found"):
        print(record(arguments[1], arguments[2]))
        return 0
    if arguments == ["--check"]:
        _, _, patch, lines, commits = state()
        missing = missing_reads(patch, lines, commits, reads_in(folder()))
        if missing:
            print(f"Not read as it now stands: {lines} changed lines of product code lack {missing} clear "
                  f"read{'s' if missing > 1 else ''}. Start {'two fresh agents, apart' if missing > 1 else 'a fresh agent'}, "
                  "told only to run `.githooks/land --brief` in this worktree and do what it says.", file=sys.stderr)
            return 1
        return 0
    print(__doc__, file=sys.stderr)
    return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
