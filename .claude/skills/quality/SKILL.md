---
name: quality
description: The Campfire quality run — finds and fixes what users can run into (lost work, crashes, dead ends, slowness, screens that look broken or behave confusingly) in the whole app, one area, or everything since a version, by strengthening the standing tests first, then driving the real builds and reading code on ground no earlier run has covered, until four rounds in a row find nothing serious. Invoke this skill WHENEVER the user asks for a quality run or session, to review, audit, test, sweep, or bug hunt the app, a feature, an area, or a refactor, or to check it before a release. Not for a single diff or PR (that is /code-review), one platform check of a change (platform-verification), or the release itself (prepare-release).
---

<!--
 This file is part of Campfire.
 Copyright (c) Pandula Péter 2017-2026.
 https://github.com/pandulapeter/campfire

 This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 If a copy of the MPL was not distributed with this file, You can obtain one at
 https://mozilla.org/MPL/2.0/.
-->

# Quality run

`/quality` takes the whole app, `/quality <area>` one part of it, `/quality since <version>` what changed. What every
landing gets anyway (`.githooks/land`, the `commit-messages` skill) is not repeated here.

**Serious** is someone losing work, a crash, reading something wrong, being stuck, a common action not working, or a
screen that in ordinary use looks broken (something showing, cut off, overlapping, or jumping where it should not) or
confuses (the same control or gesture answering differently in two places, a label that does something else, an act with
no sign that it worked). A find of the last two kinds names what the screen contradicts: itself, the rest of the app, or
a written rule (`presentation/CLAUDE.md`, the working style's UI rulings). A design the hunter would have made otherwise
is no find.
**Minor** is everything else.

## 1. What is known comes first

- A red run of `main` on CI (a job that got no runner is not red), then the tests the last note names as holding its
  finds: one that no longer does outranks any hunt.
- Then every known problem of the ground: the roadmap's, and what the last three review notes accepted (`MEMORY.md`),
  and the fixes other worktrees have not landed (`git worktree list`: theirs to land, no finds of this run). What the
  owner has decided stays decided (a comment or a `CLAUDE.md` that calls a look intended is no such decision unless it
  names the owner); else **none is accepted as rare, or as no worse than `main`.** Each ends as fixed, as shown
  unreachable by a test that fails once it is reachable, as Compose's (the roadmap's Blocked section), or as a
  question to the owner with a recommendation (a stored or synced format, a product choice, something destructive). A
  minor one whose fix would add a branch, a flag, or a heuristic may stay, and the report names it.

## 2. The standing tests, before any hunt

A test that meets a new kind of input finds more than a hunt, and again on every push.

- For the first four cells section 3 picks, and for each later one before its round, name the generated test that
  holds it, or "none" (`HardName` and `HardText` in `:libs:testing`, the random walk, the simulations,
  `GeneratedSongs`). A "none" that a test can hold gets one before the cell is hunted, and the report lists the rest.
- **Compare rather than expect**: the same few thousand random sequences or inputs through this code and through the
  last release's (a worktree at its tag), every difference looked at. It has found what no written expectation did, in
  sync, imports, page turning, and restores alike.
- Break the code once under each generated test this run adds or leans on, to see that it can fail.

## 3. The hunt, on new ground alone

- **A cell is one platform (Android, iOS, web, desktop) or one code area (chordpro; storage and sync; domain and
  import; editor; song page, lists, and settings; playing and audio; platform shells) on one axis below.**
  [LEDGER.md](LEDGER.md) holds what was covered. A platform's cell is new ground again once a release was tagged
  since, an area's once `git log <commit>.. -- <its modules>` shows product code.
- **Never by choice**: cells never covered first, a platform's and an area's in turn, each round on the next axis, but
  a platform whose space cell is new ground takes that one first; platforms in the order above, areas by the product
  lines changed since the version asked for (or the ledger's newest commit). Covered ones come after them, likewise. A
  pair that cannot meet (chordpro on space) is no cell.
- **Only the app's own languages** (the `values-*` folders) are hunted in: no Chinese, Japanese, or Korean input,
  encodings, or tickets about them (the owner's).
- A round is one cell: one hunter, at most 90 minutes, who edits nothing, does each common act in the middle of
  another, and reports whatever looks wrong or confuses on the way, whatever the axis. Live rounds run release builds
  (`platform-verification`): debug builds hide what shrinking breaks and exaggerate what is slow. Reading rounds look
  for what a run cannot show: a write that may lose data, two presses racing, work repeated per song, line, or letter.
- The axes, the costliest first: interruption (killed in an import, a save, a sync; process death; a full disk; two
  web tabs; a system service that hangs), **one name in many hands** (deleted, restored, renamed, imported, synced,
  with unsaved text, in any order), typing (fast, in the middle, phone keyboards and dead keys, undo), presses (twice
  fast, held, with a field focused), broken input, scripts other than Latin, size (3,000 songs, 2,000 lines, a setlist
  of 500, a large zip), slowness (the web at 4x throttling, Android on the emulator), space (the smallest phone, the
  widest split layout, font scale 2.0, every language; each main screen at rest, scrolled, and as a pinned title is
  pushed out), an update over the last release's data, live sync, and screen readers.
- A finding is an input or a sequence, the path through the code, and the wrong outcome, seen twice. **Verify each
  against HEAD**; what does not hold is dropped, with a sentence why in the memory note.
- Performance is measured, never argued from reading, on the platform that is slow.

## 4. Fix by cause

- **Look for the same mistake elsewhere first**: it changes the design. Then one lane a cause, its design written in
  two lines, with every case it has, before the code; findings in one class are one question about it.
- A test fails without the fix, and the input that showed it enters the generator of its area. What was slow gets a
  test that its cost stays in proportion (`EditorTypingCostTest`).
- **Expect the first version of a fix to be wrong**: half were, and only a reader who had not written it saw it. Give
  each reader another side of the change (states and layouts, threads and records, ordinary days and rare sequences)
  and the ways it could be worse than `main`.
- The right version is most often the smaller one, whose rule fits in a sentence. A fix wrong for the third time is
  taken out: back to what a reader cleared, or to `main`.
- A dependency's bug is searched for in its tracker, and a report prepared for the owner to post.

## 5. When to stop

- **Four rounds in a row on new ground, two live and two reading, without a serious find of ours, or no new ground
  left**, and twelve rounds at the most: what is left is the next
  run's, by the ledger. Not when time has passed, and not one round more: the owner pays for each.
- What only a real phone or account can show is named once in the report, where a mistake would lose work or crash.

## 6. The machine

One live platform at a time with at most two code readers beside it; two lanes of fixes, one while another session has
a worktree (`git worktree list`). A landing that waited 20 minutes (`landing-log` in the git common directory) means a
lane fewer. Nothing is timed beside a build.

## 7. Finish

- The ledger's lines, and "Last measured" in `.claude/working-style.md`: serious defects in code the landings' readers
  let through (`git blame`: from 2026-12-29 on), over the landings since the last run. Where it has not fallen,
  `BRIEF` (`landing.py`) or a generated test changes, never the wording of a rule. **A run that left the ledger
  unchanged did not run this skill.**
- A memory note, `<ordinal>-review.md`: decisions, what was disproven, and the test that holds each serious find now.
- The full suites and every platform's build of the merged result (`:app:android:compileDebugKotlin`,
  `:app:ios:linkDebugFrameworkIosSimulatorArm64`, `:app:web:compileKotlinWasmJs`,
  `:app:desktop:createReleaseDistributable`); push only if told to.
- The report: rounds run and serious finds in each, in order, so that the owner sees the curve; the fixes; every
  problem left, with why. **It never calls the app or its own work ready**: it names the commit from which a fresh
  session starts `/quality since <commit>`.
