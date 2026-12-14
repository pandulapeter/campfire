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

**Status:** not started. Written on 2026-12-14 (6e0dccde6c), from a count of the files and the commits touching them;
reviewed the same day against the skills, `check_sizes.py`, and `ui/visual`'s last edits.

## Why

The `CLAUDE.md` files exist to save tokens, and they have become the largest thing a session reads and writes:

- 167 files, about 156,000 words past their license headers (some 210,000 tokens); 57 past their budget
  (`check_sizes.py`), by about 51,000 words in all, while 80 are under 600 words. The largest: `ui/backing` (4,776 words
  for 53 files), `chordpro/grid` (3,878), `songDetails/dock` (3,578), `songDetails` (3,545), `ui/workbench` (3,188),
  `ui/songView` (2,965), `ui/visual` (2,897).
- In the month to 2026-12-14, 1,390 of 2,574 commits (54 %) touched one, adding 14,416 lines and removing 9,011, and
  almost every change ends with the over-budget note.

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
that governs one declaration only moves into that declaration's KDoc rather than being lost; a description is deleted,
never moved, so the narration does not grow back in the KDoc.

**The test for a ruling** is that it says no to something: a sentence that forbids, picks one way over another, or
gives a why ("never", "only", "rather than", "so that", "rejected", "no … note") is one, however much it reads as a
description ("with no “No backing” beside it"). That the code does it today does not make the sentence redundant: the
code shows what is, not what must stay. In doubt, it stays.

## Steps

1. **Remove the step that grows them**, everywhere it is said, in one commit:
   - The `code-style` skill's "Keep the CLAUDE.md files in sync" becomes: a `CLAUDE.md` is edited only when a change
     makes, changes, or removes a ruling, invariant, or constraint, and is fixed when it says something false; what a
     change builds needs no doc at all beyond the KDoc its declarations would have anyway. The skill's `description`
     (read by every session) stops naming "keeping the per-module `CLAUDE.md` files in sync" among its jobs.
   - `codebase-review` §6 says the same, and its "no trimming for budget" paragraph names this plan's cut as done.
   - **The rule is held in the loop, by the note that exists**: `check_sizes.py --hook` already notes an edit that adds
     lines to a `CLAUDE.md` past its budget. It notes any edit that leaves a `CLAUDE.md` longer instead, in one line
     asking the test above (a ruling, an invariant, or a constraint, or else it does not belong here). A prose rule
     lost to a habit once; the note is the cheap check after the edit, still no gate. After the cut the budget alone
     would say nothing until a file had grown back.
2. **The cut, of the 57 files past their budget only**, one module a commit, largest excess first. The others are left
   as they are: step 1 stops their growth, and reading 110 small files to trim them costs more than they hold. One
   agent per lane (Opus) rewrites each file of its modules to the list above, moving a one-declaration rule into its
   KDoc in the same commit. A second agent (Sonnet), given only the diff, lists every removed sentence that passes the
   test for a ruling and is found neither in the new file nor in a KDoc; those are put back. It reads the removed
   lines, not the whole tree. The root `CLAUDE.md`'s Product rules index still points at a package that states each
   rule.
   - **`:presentation:song-view` lands first, alone** (`ui/visual`, `ui/workbench`, `ui/songView`): its words before and
     after and the number of sentences put back say whether the two briefs hold. Many put back, or a file barely
     shorter, means the brief is fixed before the other lanes start, not after.

Not in this plan: splitting a package still past its budget after the cut (`ui/backing`, `ui/workbench`, and
`ui/songView` are the likely ones). That is a move of code between modules or packages, with its clean build, and earns
a roadmap entry of its own only if the note still bothers anyone then.

Done when the skills and the note are changed and the cut has landed in the 57 files; the number still past their
budget is reported in the last commit's reply.
