<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: the CLAUDE.md files hold rulings only

**Status:** not started. Written on 2026-12-14 (6e0dccde6c), from a count of the files and the commits touching them.

## Why

The `CLAUDE.md` files exist to save tokens, and they have become the largest thing a session reads:

- 167 files, about 165,000 words (some 220,000 tokens); 57 past their budget (`check_sizes.py`), by about 51,000 words
  in all. The largest: `ui/backing` (4,776 words for 53 files), `chordpro/grid` (3,878), `songDetails/dock` (3,578),
  `songDetails` (3,545), `ui/workbench` (3,188), `ui/songView` (2,965), `ui/visual` (2,897).
- In the month to 2026-12-14, 1,390 of 2,573 commits (54 %) touched one, and almost every change ends with the
  over-budget note.

The cause is a step, not the packaging: the `code-style` skill asks for the nearest `CLAUDE.md` to be updated after every
significant change, so each change adds a sentence describing what it built, most often what the code's KDoc already
says (the Add backing name sheet, described in `ui/visual/CLAUDE.md` and in `NewBarsNameSheet`'s KDoc alike). The
skill's own rule, "only what the code cannot show", loses to that step every time. Splitting packages would only spread
the same words over more budgets.

## What a CLAUDE.md holds afterwards

Only what a reader changing code there would get wrong without it:

- **Rulings**: the owner's decisions and the product rules the root `CLAUDE.md` indexes ("a setlist shows every song it
  names"), with the one-sentence why where a plausible change would undo it.
- **Invariants across files**: what several declarations must agree on, which no single KDoc can say.
- **Constraints and quirks**: a platform's or a library's behaviour the code works around.
- **Where things are**, only where a name would not find it.

What goes: descriptions of what a screen or sheet shows and in what order, lists of the controls it holds, breadcrumb
strings, class and function names given only as a map of the package, and anything a declaration's KDoc says. A rule
that governs one declaration only moves into that declaration's KDoc rather than being lost.

## Steps

1. **Remove the step that grows them.** The `code-style` skill's "Keep the CLAUDE.md files in sync" becomes: a
   `CLAUDE.md` is edited only when a change makes, changes, or removes a ruling, invariant, or constraint, and is fixed
   when it says something false; what a change builds is described in its KDoc. `codebase-review` §6 says the same, and
   its "no trimming for budget" paragraph names this plan's cut as done. `check_sizes.py` keeps its note, with no new
   gate.
2. **The cut**, one module a commit, largest excess first. One agent per lane (Opus) rewrites each file of its modules
   to the list above, moving a one-declaration rule into its KDoc in the same commit. A second agent (Sonnet), given
   only the diff and the code, lists every removed sentence that states a rule found neither in the new file, nor in a
   KDoc, nor in the code itself; those are put back. This replaces the full re-read `codebase-review` feared: the check
   reads the removed lines, not the whole tree. The root `CLAUDE.md`'s Product rules index still points at a package
   that states each rule.
3. **Packages still past their budget after the cut** are split only where their code has a seam of its own (the
   candidates: `ui/backing`, `ui/workbench`, `ui/songView`), each a planned move with the clean build the working style
   asks for; otherwise they stay as they are, and the note is left alone.

Done when the skill's rule is changed and the cut has landed in every module; the number of files past their budget is
reported in the last commit's reply, against the 57 here.
