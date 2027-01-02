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

A read is a line in a file every worktree of the clone shares: the two commits between which the reader read, and what
came of it. What it is worth to the branch now is found by replaying what was read onto the commit the branch now starts
from, and counting the lines of product code in which the branch differs from that. None: the read is of the branch as it
stands, whatever was rebased meanwhile. A few: what changed since is a fix, to be read by one more. Many, as for a read
of another branch: it was read by nobody. So a branch may land once

- one reader, or two for a change that is not small, read it as it stands or but for a few lines,
- one of them read it exactly as it stands and found nothing serious, and
- nothing found in it as it stands is left unanswered.

Texts, documentation, tests, and build files land unread. Nothing keeps an author from writing a read of their own: this
makes one impossible to forget, not to forge.

`--brief` prints what a reader is to do, `--read <base> <head> clear|found "<what>"` records it, `--answer "<why>"` is the
author's to a finding that is wrong, and `--check` exits 1 while something is missing. `--hook` is the Claude Code hook
before a shell command (.claude/settings.json): it refuses the merge into the main checkout that
sessions used to type, and a build that does not wait for its turn.
"""

import json
import os
import re
import subprocess
import sys

PRODUCT = re.compile(r"\.(kt|java|swift|c|cpp|m|h|js|mjs|html|pro|plist|entitlements)$|/AndroidManifest\.xml$")
NOT_PRODUCT = re.compile(r"(^|/)src/\w*[tT]est/|^(tools|\.github|gradle|documentation)/|/testing/|/Generated\w*\.kt$")
# Up to this many changed lines a change, or what became of one since it was read, is small. In a blind trial on four past
# landings one reader found 43 % of the defects known by then, and two, reading apart, 62 %.
SMALL = 60
LATEST = 60
BY_HAND = re.compile(r"""\bgit\s+-C\s+("[^"]*"|\S+)\s+merge\s+--ff-only\s""")

# A build outside the queue: the wrapper where a command starts, after any variables and commands that run another.
BARE_BUILD = re.compile(r"""
    (?: ^ | [;&|(\n] | \bsh\s+-c\s+["'] ) \s*
    (?: \w+=(?: \$\([^)]*\) | "[^"]*" | '[^']*' | [^\s"';&|] )*\s+
      | (?: nohup | time | exec | then | do | ! | env | sh | bash | nice | caffeinate | timeout ) \s+ (?: -\S+\s+ | \d+\w?\s+ )*
    )*
    ["']? [^\s"';&|()=]* \bgradlew(?:\.bat)? ["']? (?= \s | ["')] | $ )""", re.VERBOSE)
# What a command writes to a file is no command.
HERE_DOCUMENT = re.compile(r"""<<-?\s*(["']?)(\w+)\1.*?^\s*\2$""", re.DOTALL | re.MULTILINE)

BRIEF = """You did not write this change, and it is about to reach users on Android, iOS, macOS, Windows, Linux, and the web.
Break it: find an input, or a sequence of what a user or the system does, that ends in a wrong outcome.

The change:   git -C {top} diff {base} {head} -- . ':(exclude)*.md'
The tree:     {top} (read all of every class it changes, their callers, and the nearest CLAUDE.md; edit nothing)
{earlier}
Report scenarios only, each with the input or the sequence, the path through the code, the wrong outcome, and whether it is
serious: work lost or damaged, a crash, someone stuck, or, for something people plausibly do, an outcome worse than main's
today (name what they do, and what main does there). A change made for how something looks is serious too where the
fault it names would still show: work the pixels out at each platform's insets and at the desktop's `interfaceScale`, and
name the window. All else is minor: what main does no better, a rare input, and a suggestion or a guess that is off but no
worse than main's and undone with a tap. Report also a second mechanism beside one that did the job, a test that would
pass with its defect in place, and a fix or a new kind of input that did not enter the generated test of its area. Name what you could not settle by reading.

Then record the read, with `found` if anything is serious and `clear` if not:
  cd {top} && .githooks/land --read {base} {head} clear|found "<one line>"
"""


def git(*arguments):
    return subprocess.run(["git", *arguments], check=True, capture_output=True, text=True, errors="replace").stdout


def is_product(path):
    return bool(PRODUCT.search(path)) and not NOT_PRODUCT.search(path)


def product_lines(before, after):
    """The lines of product code added or taken out between two trees, a binary file counting as one."""
    lines = 0
    for entry in git("diff", "--numstat", "--no-renames", "-z", before, after).split("\0"):
        if entry:
            added, removed, path = entry.split("\t", 2)
            if is_product(path):
                # At least one, so that a change of mode alone is a change.
                lines += max(1, int(added) + int(removed)) if added != "-" else 1
    return lines


def replayed(read_base, read_head, base):
    """The tree of what was read, brought onto the commit the branch starts from now, or None where the commits are gone. A
    conflict leaves its marks in the tree, so that the file it is in counts as unread, and every other as read."""
    result = subprocess.run(
        ["git", "merge-tree", "--write-tree", f"--merge-base={read_base}", base, read_head], capture_output=True, text=True,
    )
    return result.stdout.split("\n")[0] if result.returncode < 2 else None


def reads_file():
    return os.path.join(git("rev-parse", "--path-format=absolute", "--git-common-dir").strip(), "landing-reads")


def judged_reads(base, head):
    """Every read recorded, as (lines read by nobody since, commit read, verdict, summary), the last one last."""
    try:
        with open(reads_file(), encoding="utf-8") as file:
            # Those of the branches under way: replaying each takes tens of milliseconds.
            lines = file.read().splitlines()[-LATEST:]
    except FileNotFoundError:
        return []
    unread = {}
    reads = []
    for line in lines:
        read_base, read_head, verdict, summary = line.split(" ", 3)
        if (read_base, read_head) not in unread:
            tree = replayed(read_base, read_head, base)
            unread[read_base, read_head] = product_lines(tree, head) if tree else None
        if unread[read_base, read_head] is not None:
            reads.append((unread[read_base, read_head], read_head, verdict, summary))
    return reads


def open_findings(exact):
    """What was found in the change as it stands and not answered since: an answer is to all found before it, never after."""
    found = []
    for verdict, summary in exact:
        if verdict == "answered":
            found = []
        elif verdict == "found":
            found.append(summary)
    return found


def missing(lines, reads):
    """What a change of so many lines still lacks before it may land, or an empty string."""
    if not lines:
        return ""
    # A read of another branch, or of one that has landed, leaves at least the whole of this one unread.
    near = [read for read in reads if read[0] <= SMALL and read[2] != "answered"]
    exact = [read[2:] for read in reads if not read[0]]
    found = open_findings(exact)
    if found:
        return "A reader found: " + "; ".join(found) + ". Fix it, or answer what is wrong with .githooks/land --answer \"<why>\"."
    readers = max((1 if lines <= SMALL else 2) - len(near), 0 if any(verdict == "clear" for verdict, _ in exact) else 1)
    if not readers:
        return ""
    return (f"Its {lines} lines of product code lack {readers} read{'s' if readers > 1 else ''} as they now stand. Start "
            f"{'two fresh agents, apart' if readers > 1 else 'a fresh agent'}, told only to run `.githooks/land --brief` in "
            "this worktree and do what it says, and run `.githooks/verify --branch` here while they read, so that landing "
            "has little left to test.")


def branch():
    return git("merge-base", "main", "HEAD").strip(), git("rev-parse", "HEAD").strip()


def brief():
    base, head = branch()
    lines = product_lines(base, head)
    own = git("rev-list", f"{base}..{head}").split()
    # Not what another reader made of this very state: the two are to read apart.
    near = [read for read in judged_reads(base, head) if read[0] and (read[0] < min(lines, SMALL + 1) or read[1] in own)]
    top = git("rev-parse", "--show-toplevel").strip()
    earlier = ""
    if near:
        earlier = f"Read before, but for {near[-1][0]} lines: git -C {top} diff {near[-1][1]} {head} (after a rebase with what main brought)\n"
        found = [summary for _, _, verdict, summary in near if verdict == "found"]
        if found:
            earlier += "Found then, and to be gone now with nothing new broken by the fix: " + "; ".join(found) + "\n"
    return BRIEF.format(top=top, base=base, head=head, earlier=earlier)


def record(base, head, verdict, summary):
    base, head = (git("rev-parse", "--verify", f"{commit}^{{commit}}").strip() for commit in (base, head))
    with open(reads_file(), "a", encoding="utf-8") as file:
        file.write(f"{base} {head} {verdict} {' '.join(summary.split()) or '-'}\n")


def main(arguments):
    if arguments[:1] == ["--hook"]:
        command = HERE_DOCUMENT.sub("", (json.load(sys.stdin).get("tool_input") or {}).get("command") or "")
        if BY_HAND.search(command):
            print("Land with .githooks/land, run in the branch's worktree (git rebase main first, if it lacks the script): it "
                  "rebases, checks that a fresh reader has read the product code as it now stands, verifies, and merges "
                  "(commit-messages skill).", file=sys.stderr)
            return 2
        if not os.environ.get("CI") and "CAMPFIRE_UNQUEUED=1" not in command and BARE_BUILD.search(command):
            print("Build with .githooks/gradle <tasks> in place of ./gradlew: it waits for one of the slots all sessions share. "
                  "While working, build the touched modules and their tests; .githooks/land checks the whole once, and the other "
                  "platforms are CI's unless the change is theirs. Only what keeps running (:app:desktop:run, the web's "
                  "development server) goes around the queue: CAMPFIRE_UNQUEUED=1 ./gradlew <task>.", file=sys.stderr)
            return 2
    elif arguments == ["--brief"]:
        print(brief())
    elif arguments[:1] == ["--read"] and len(arguments) == 5 and arguments[3] in ("clear", "found"):
        record(*arguments[1:])
    elif arguments[:1] == ["--answer"] and len(arguments) == 2:
        base, head = branch()
        found = open_findings([read[2:] for read in judged_reads(base, head) if not read[0]])
        if found:
            record(base, head, "answered", arguments[1])
        print("Answered: " + "; ".join(found) if found else "Nothing is open in the change as it stands.")
    elif arguments == ["--check"]:
        base, head = branch()
        lines = product_lines(base, head)
        lack = missing(lines, judged_reads(base, head) if lines else [])
        if lack:
            print(lack, file=sys.stderr)
            return 1
    else:
        print(__doc__, file=sys.stderr)
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
