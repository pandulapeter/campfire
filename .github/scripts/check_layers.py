# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Keeps the two rules of :presentation's modules (presentation/CLAUDE.md) that their dependency graph cannot say; the
graph itself keeps imports going down the shared modules and a feature from another feature or the shell.

- A package lives in one module: a file declares a package no other module's main code declares, since a file put in
  the wrong module compiles there and splits its package. Tests are left out (a test that drives a higher module's code
  sits in that module, in its own package), and so is :presentation:testing, which is test code.
- `ui.CampfireViewModel` is imported only by the `ui` package itself (the shells, the app's own effects, and the
  builders of each screen's holders); everything else is handed what it uses. Only the shell sees the view model, so
  this judges its `chrome` package.

Each judged file has every import judged, so that nothing is stored and no list of exceptions is kept; the tree is
clean, and a change keeps it so.

With no arguments it judges the staged files (.githooks/pre-commit); `--base <rev>` judges the files changed since that
revision (tests.yml); `--hook` judges the file a Claude Code edit wrote, read from the hook's JSON on stdin
(.claude/settings.json). A deleted file is judged by nothing.
"""

import json
import os
import re
import subprocess
import sys

ROOT = "com.pandulapeter.campfire.presentation"
# The module folder and the source set of a Kotlin file of :presentation or one of its modules.
SOURCES = re.compile(r"^(presentation(?:/[\w-]+)*?)/src/(\w+)/kotlin/.+\.kt$")
PACKAGE = re.compile(r"^package\s+([\w.]+)", re.MULTILINE)
IMPORT = re.compile(r"^import\s+(" + re.escape(ROOT) + r"(?:\.[\w`]+)*)", re.MULTILINE)
# The helpers tests share, which are test code whatever source set they sit in.
TESTING = "presentation/testing"

VIEW_MODEL = f"{ROOT}.ui.CampfireViewModel"


def module_of(path):
    """The module folder of a judged file of :presentation, or None for a test, the test helpers, or any other file."""
    match = SOURCES.match(path)
    if not match or match.group(1) == TESTING or match.group(2).lower().endswith("test"):
        return None
    return match.group(1)


def problems(path, text, modules_by_package):
    """The failures of one source file: its package declared by another module, or the view model imported."""
    module = module_of(path)
    if module is None:
        return []
    found = PACKAGE.search(text)
    if not found or not (found.group(1) == ROOT or found.group(1).startswith(ROOT + ".")):
        return []
    package = found.group(1)
    result = []
    others = sorted(modules_by_package.get(package, set()) - {module})
    if others:
        result.append(f"{path}: declares {package}, which {', '.join(others)} holds; a package lives in one module, "
                      "move the file there.")
    if package != f"{ROOT}.ui" and VIEW_MODEL in IMPORT.findall(text):
        result.append(f"{path}: imports {VIEW_MODEL}; only the ui package itself takes the view model, hand a screen "
                      "the holders it uses (its *Holders class).")
    return result


def git(*arguments):
    return subprocess.run(["git", *arguments], check=True, capture_output=True).stdout.decode("utf-8", "replace")


def read_file(path):
    with open(path, encoding="utf-8", errors="replace") as file:
        return file.read()


def modules_by_package(read, judged_paths=()):
    """The modules whose main code declares each package, from the files git knows, judged files left out (their own
    package is what is being judged, and a moved file would otherwise count at its old place)."""
    result = {}
    skipped = set(judged_paths)
    for path in git("ls-files", "-z", "--", "presentation").split("\0"):
        module = module_of(path)
        if module is None or path in skipped or not os.path.isfile(path):
            continue
        found = PACKAGE.search(read(path))
        if found:
            result.setdefault(found.group(1), set()).add(module)
    return result


def judged(paths, read):
    packages = modules_by_package(read_file, paths)
    failures = []
    for path in paths:
        if module_of(path) is not None:
            text = read(path)
            if text is not None:
                failures.extend(problems(path, text, packages))
    return failures


def shown(path):
    result = subprocess.run(["git", "show", f":{path}"], capture_output=True)
    return result.stdout.decode("utf-8", "replace") if result.returncode == 0 else None


def main(arguments):
    if "--hook" in arguments:
        path = ((json.load(sys.stdin).get("tool_input") or {}).get("file_path")) or ""
        if not path or not os.path.isfile(path):
            return 0
        top = subprocess.run(
            ["git", "-C", os.path.dirname(path), "rev-parse", "--show-toplevel"], capture_output=True, text=True,
        ).stdout.strip()
        if not top:
            return 0
        os.chdir(top)
        failures = judged([os.path.relpath(os.path.realpath(path), os.path.realpath(top))], read_file)
        if failures:
            print("\n".join(failures), file=sys.stderr)
            return 2
        return 0
    if "--base" in arguments:
        base = arguments[arguments.index("--base") + 1]
        paths = git("diff", "--name-only", "--diff-filter=ACMR", "-z", base).split("\0")
        failures = judged([path for path in paths if path and os.path.isfile(path)], read_file)
    else:
        paths = git("diff", "--cached", "--name-only", "--diff-filter=ACMR", "-z", "HEAD").split("\0")
        failures = judged([path for path in paths if path], shown)
    for problem in failures:
        print(f"::error::{problem}" if "--base" in arguments else problem, file=sys.stderr)
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
