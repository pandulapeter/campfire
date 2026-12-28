# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Keeps a change from pushing a file, a function, a constructor or a CLAUDE.md past the sizes the code-style skill sets,
or from growing one already past them.

Main Kotlin sources (tests are left out) should be at most FILE_LINES lines long, a top-level function — a Composable
above all — at most FUNCTION_LINES, and the primary constructor of a class, nested or not, should take at most
CONSTRUCTOR_PARAMETERS parameters (a data class's are its fields and are not counted). A CLAUDE.md should be at most ROOT_WORDS words at the root, MODULE_WORDS in a module,
`.github` or a source set, and PACKAGE_WORDS anywhere else. Data tables are exempt by name.

A Kotlin file, function or constructor fails when the change takes it past its limit, or when it was already past it
and the change makes it longer (a constructor: gives it more parameters) than it was; staying as long or shrinking
passes, so a split that moves code out of it does. Nothing is stored: the base revision is the only reference, so no
list of exceptions is kept and nothing is to be updated when a file moves or shrinks. A file git sees as renamed is
judged against its old path, and a function or class against its old self wherever in the change it was. A CLAUDE.md
never fails: a word count cannot tell a needed rule from narration. It holds rulings only, so one that a change leaves
longer gets a note asking whether the words added are a ruling, an invariant, or a constraint, and one that a change
leaves with more lines past DOC_COLUMNS columns a note to wrap them.

With no arguments it judges the staged change against HEAD (.githooks/pre-commit); `--base <rev>` judges the working
tree against that revision (tests.yml, on a pull request or a push to main). `--hook` is the Claude Code edit hook
(.claude/settings.json): it reads the hook's JSON from stdin and judges the file the edit wrote against HEAD, so that a
file is split while it is being written; an edit that adds words to a CLAUDE.md gets the note.
`--shell-hook` is the Claude Code hook after a shell command, which may have written any file without the edit hook
seeing it: it judges the working tree against HEAD, files git does not track yet included, and reports failures only,
since a note would repeat after every command. It judges the checkout around the current directory and every worktree the
command names, since a command may write into one it was not run in.
"""

import fnmatch
import json
import os
import re
import subprocess
import sys

FILE_LINES = 500
FUNCTION_LINES = 120
CONSTRUCTOR_PARAMETERS = 12
ROOT_WORDS = 2500
MODULE_WORDS = 1500
PACKAGE_WORDS = 1000
DOC_COLUMNS = 120

EXEMPT = (
    "*ChordTable.kt",
    "*ChordTables.kt",
    "*/PdfGlyphNames.kt",
    "*/MaterialColorSchemes.kt",
)


DECLARATION = re.compile(
    r"^(?:(?:public|internal|private|protected|inline|suspend|operator|infix|override|actual|expect|tailrec|external)\s+)*fun\s"
)
FUNCTION_NAME = re.compile(r"fun\s+(?:<[^>]*>\s*)?([\w.`]+(?:<[^>]*>)?[\w.`]*)\s*\(")
CLASS = re.compile(r"(?<![\w:.])(data\s+)?class\s+([\w`]+)")
PRIMARY_CONSTRUCTOR = re.compile(
    r"\s*(?:(?:@[\w.]+(?:\([^()]*\))?|public|internal|private|protected)\s*)*(?:constructor\s*)?\("
)
PARAMETER = re.compile(
    r"\s*(?:@[\w.:]+(?:\([^()]*\))?\s*)*"
    r"(?:(?:private|internal|public|protected|override|open|final|vararg|crossinline|noinline|actual)\s+)*"
    r"(?:(?:val|var)\s+)?[\w`]+\s*:"
)
TEST_SOURCES = re.compile(r"/src/\w*[Tt]est/")
WORKTREE = re.compile(r"[\w./~$-]*\.claude/worktrees/([\w.-]+)")
CONTINUATION = tuple(".?:+-*/&|=")


def is_main_kotlin(path):
    return path.endswith(".kt") and "/src/" in path and not TEST_SOURCES.search(path) and not any(
        fnmatch.fnmatch(path, pattern) for pattern in EXEMPT
    )


def code_only(lines):
    """The lines with strings, character literals and comments taken out, so that only real brackets are counted."""
    result = []
    in_comment = False
    in_raw_string = False
    for line in lines:
        kept = []
        index = 0
        while index < len(line):
            if in_comment or in_raw_string:
                end = line.find("*/" if in_comment else '"""', index)
                if end < 0:
                    break
                index = end + (2 if in_comment else 3)
                in_comment = in_raw_string = False
            elif line.startswith("//", index):
                break
            elif line.startswith("/*", index):
                in_comment = True
                index += 2
            elif line.startswith('"""', index):
                in_raw_string = True
                index += 3
            elif line[index] in "\"'":
                quote = line[index]
                index += 1
                while index < len(line) and line[index] != quote:
                    index += 2 if line[index] == "\\" else 1
                index += 1
            else:
                kept.append(line[index])
                index += 1
        result.append("".join(kept))
    return result


def top_level_functions(text):
    """(name, first line, length in lines) of every function declared at the top level of a Kotlin file."""
    lines = text.split("\n")
    code = code_only(lines)
    functions = []
    start = 0
    while start < len(code):
        if not DECLARATION.match(code[start]):
            start += 1
            continue
        depth = 0
        has_opened = False
        end = start
        while end < len(code):
            for character in code[end]:
                if character in "([{":
                    depth += 1
                    has_opened = True
                elif character in ")]}":
                    depth -= 1
            if has_opened and depth == 0 and not code[end].rstrip().endswith("="):
                following = next((line for line in code[end + 1:] if line.strip()), "")
                if not (following[:1].isspace() and following.strip().startswith(CONTINUATION)):
                    break
            end += 1
        name = FUNCTION_NAME.search(lines[start])
        functions.append((name.group(1) if name else lines[start].strip(), start + 1, end - start + 1))
        start = end + 1
    return functions


def constructors(text):
    """(name, parameter count) of every class with a primary constructor in a Kotlin file, nested ones included.

    The parameter list is cut at the commas outside brackets, and only a piece that starts like a parameter (its
    annotations and modifiers, then `name:`) counts, so a comma inside a default's call, lambda or type arguments
    (`Map<String, Int>`) and a trailing comma do not.
    """
    code = "\n".join(code_only(text.split("\n")))
    result = []
    for match in CLASS.finditer(code):
        # A data class's parameters are its fields, not collaborators: a record with many of them is not a hub.
        if match.group(1):
            continue
        index = match.end()
        if code.startswith("<", index):
            depth = 0
            while index < len(code):
                depth += {"<": 1, ">": -1}.get(code[index], 0)
                index += 1
                if depth == 0:
                    break
        opening = PRIMARY_CONSTRUCTOR.match(code, index)
        if not opening:
            continue
        index = opening.end()
        depth = 0
        pieces = [""]
        while index < len(code) and depth >= 0:
            character = code[index]
            if character in "([{":
                depth += 1
            elif character in ")]}":
                depth -= 1
            if character == "," and depth == 0:
                pieces.append("")
            elif depth >= 0:
                pieces[-1] += character
            index += 1
        result.append((match.group(2), sum(1 for piece in pieces if PARAMETER.match(piece))))
    return result


def words(text):
    """The words of a CLAUDE.md after its license header, which every file carries and no budget should pay for."""
    if text.startswith("<!--"):
        end = text.find("-->")
        text = text[end + 3:] if end >= 0 else text
    return len(text.split())


def word_budget(path, is_module):
    directory = os.path.dirname(path)
    if not directory:
        return ROOT_WORDS
    if is_module(directory) or directory == ".github" or re.search(r"(^|/)src/\w+$", directory):
        return MODULE_WORDS
    return PACKAGE_WORDS


def measure(paths, read, is_module):
    """Every size the check limits, as {key: (size, limit, unit)}; a function's key is "<path>::<name>", a primary
    constructor's "<path>::class <name>"."""
    sizes = {}
    for path in paths:
        if os.path.basename(path) == "CLAUDE.md":
            text = read(path)
            sizes[path] = (words(text), word_budget(path, is_module), "words")
            sizes[f"{path}::wide lines"] = (sum(len(line) > DOC_COLUMNS for line in text.splitlines()), 0, "wide lines")
        elif is_main_kotlin(path):
            text = read(path)
            sizes[path] = (text.count("\n") + (0 if text.endswith("\n") else 1), FILE_LINES, "lines")
            for name, _, length in top_level_functions(text):
                key = f"{path}::{name}"
                if key not in sizes or sizes[key][0] < length:
                    sizes[key] = (length, FUNCTION_LINES, "lines")
            for name, count in constructors(text):
                key = f"{path}::class {name}"
                if key not in sizes or sizes[key][0] < count:
                    sizes[key] = (count, CONSTRUCTOR_PARAMETERS, "parameters")
    return sizes


def judged(before, after):
    """(failures, notes) of a change, from what measure() gives for the files it touched before and after it."""
    failures = []
    notes = []
    for key, (size, limit, unit) in sorted(after.items()):
        previous = before.get(key)
        if unit == "words":
            if previous is None or size > previous[0]:
                notes.append(f"{key} grew to {size} words (budget {limit}): keep only a ruling, an invariant across "
                             "files, or a constraint the code cannot show; what a change builds is its KDoc's.")
            continue
        if unit == "wide lines":
            if size > (previous[0] if previous else 0):
                notes.append(f"{key.split('::')[0]} has {size} lines past {DOC_COLUMNS} columns: wrap them, so that grep "
                             "and a diff still point at something readable.")
            continue
        if size <= limit:
            continue
        if previous is None and "::" in key:
            # A function moved to another file in the same change is still the function it was.
            name = key.split("::", 1)[1]
            previous = next((value for other, value in before.items() if other.endswith(f"::{name}")), None)
        if previous is None or previous[0] <= limit:
            advice = "give the class fewer responsibilities" if unit == "parameters" else "split it by cohesion"
            failures.append(f"{key} is {size} {unit}, past the limit of {limit}; {advice} (see the code-style skill).")
        elif size > previous[0]:
            advice = "take a responsibility out of the class" if unit == "parameters" else "move code out of it"
            failures.append(f"{key} grew from {previous[0]} to {size} {unit}, already past the limit of {limit}; "
                            f"{advice}, never into it (see the code-style skill).")
    return failures, notes


def git(*arguments):
    return subprocess.run(["git", *arguments], check=True, capture_output=True).stdout.decode("utf-8", "replace")


def shown(revision, path):
    """The content of a path at a revision ("" for the index), or "" when it did not exist there."""
    result = subprocess.run(["git", "show", f"{revision}:{path}"], capture_output=True)
    return result.stdout.decode("utf-8", "replace") if result.returncode == 0 else ""


def changed(base, staged):
    """{new path: old path or None} of every file added, modified or renamed since a revision."""
    fields = git("diff", "--name-status", "-M", "-z", *(["--cached"] if staged else []), base).split("\0")
    paths = {}
    index = 0
    while index < len(fields) and fields[index]:
        status = fields[index]
        if status[0] in "RC":
            paths[fields[index + 2]] = fields[index + 1] if status[0] == "R" else None
            index += 3
        else:
            if status[0] in "AM":
                paths[fields[index + 1]] = fields[index + 1] if status[0] == "M" else None
            index += 2
    return paths


def read_file(path):
    with open(path, encoding="utf-8", errors="replace") as file:
        return file.read()


def is_gradle_module(directory):
    return os.path.isfile(os.path.join(directory, "build.gradle.kts"))


def judged_change(paths, base, read_after):
    """judged() for {new path: old path or None}, the old content read at the base revision."""
    before = measure(list(paths), lambda path: shown(base, paths[path]) if paths[path] else "", is_gradle_module)
    return judged(before, measure(list(paths), read_after, is_gradle_module))


def checked_edit(hook_input):
    """For the Claude Code hook: (failures, notes) of the one file an edit wrote, against HEAD in its own checkout."""
    tool_input = hook_input.get("tool_input") or {}
    path = tool_input.get("file_path") or ""
    if not path or not os.path.isfile(path):
        return [], []
    top = subprocess.run(
        ["git", "-C", os.path.dirname(path), "rev-parse", "--show-toplevel"], capture_output=True, text=True,
    ).stdout.strip()
    if not top:
        return [], []
    os.chdir(top)
    relative = os.path.relpath(os.path.realpath(path), os.path.realpath(top))
    # A file the edit left as HEAD has it is not in the diff, and one HEAD lacks reads as empty there.
    failures, notes = judged_change({relative: changed("HEAD", False).get(relative, relative)}, "HEAD", read_file)
    # Every later edit of a CLAUDE.md the session has grown would repeat the note; only one that adds words earns it.
    if "old_string" in tool_input or "edits" in tool_input:
        edits = tool_input.get("edits") or [tool_input]
        added = sum(len(edit.get("new_string", "").split()) - len(edit.get("old_string", "").split()) for edit in edits)
        if added <= 0:
            notes = []
    return failures, notes


def checkouts(command):
    """The checkout around the current directory, and the worktrees of its clone that a shell command names."""
    listed = subprocess.run(["git", "worktree", "list", "--porcelain"], capture_output=True, text=True).stdout
    worktrees = [line.removeprefix("worktree ") for line in listed.splitlines() if line.startswith("worktree ")]
    named = set(WORKTREE.findall(command))
    around = subprocess.run(["git", "rev-parse", "--show-toplevel"], capture_output=True, text=True).stdout.strip()
    return [path for path in worktrees if os.path.isdir(path) and (path == around or os.path.basename(path) in named)]


def checked_tree(top):
    """For the Claude Code shell hook: the failures of a checkout's working tree against HEAD, untracked files included,
    as a new one is untracked until it is staged."""
    os.chdir(top)
    paths = changed("HEAD", False)
    for path in git("ls-files", "--others", "--exclude-standard", "-z").split("\0"):
        if path:
            paths.setdefault(path, None)
    failures, _ = judged_change(paths, "HEAD", read_file)
    return failures


def main(arguments):
    if "--shell-hook" in arguments:
        command = (json.load(sys.stdin).get("tool_input") or {}).get("command") or ""
        failures = [failure for top in checkouts(command) for failure in checked_tree(top)]
        if failures:
            print("\n".join(failures), file=sys.stderr)
            return 2
        return 0
    if "--hook" in arguments:
        failures, notes = checked_edit(json.load(sys.stdin))
        if failures:
            print("\n".join(failures + notes), file=sys.stderr)
            return 2
        if notes:
            print(json.dumps({"hookSpecificOutput": {
                "hookEventName": "PostToolUse", "additionalContext": "\n".join(notes),
            }}))
        return 0
    if "--base" in arguments:
        base = arguments[arguments.index("--base") + 1]
        failures, _ = judged_change(changed(base, False), base, read_file)
    else:
        failures, _ = judged_change(changed("HEAD", True), "HEAD", lambda path: shown("", path))
    for problem in failures:
        print(f"::error::{problem}" if "--base" in arguments else problem, file=sys.stderr)
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
