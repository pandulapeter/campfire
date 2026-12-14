<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Executing the 80th review's plans

The brief for the orchestrating agent, started with "Follow `documentation/issues/EXECUTION.md`." It carries out the
`codebase-review` skill's section 4 for this sweep; load that skill, `commit-messages`, and `code-style` first.

## Preconditions

Stop and tell the owner if any fails: the working tree is clean and these plans are committed; every plan carries a
`**Challenged:**` line; the README's Decisions table has an answer in every row; `./gradlew desktopTest` passes. Then
note `START=$(git rev-parse HEAD)`.

## Lanes

| Lane | Plans, in order | Cut from | Owns |
|------|-----------------|----------|------|
| S | 01 | `START` | `data/sync/**` |
| C | 04, 05, 07 | `START` | `libs/chordpro/.../grid/ChordProBlockTimings.kt`, `ChordProSectionTimings.kt`, `GridSectionTiming.kt`, `ChordProSongBlocks.kt`, `SongBlock.kt`, `ChordProBlockLines.kt`, and their tests |
| P | 02, 03 | `START` | `presentation/state/.../ui/state/editor/EditorImagePlace.kt`, `presentation/song-view/.../ui/chordProToolbar/ImageLines.kt`, `presentation/feature-editor/.../songEditor/backing/EditorBacking.kt`; for 03 `libs/chordpro/.../grid/ChordProSungSections.kt`, its test, and one sentence of `libs/chordpro/.../grid/CLAUDE.md` |
| V | 09, 10, 11, 12, 14 | `main`, once lane P has landed | the typed line's field (`songView/LyricLineFieldWords.kt`, `PaddedWords.kt`, `LyricLineField.kt`, `SongLineWithChords.kt`, `RememberLyricLineField.kt`, `visual/VisualLyricLine.kt`), `PartLines.kt`, `VisualSourceField.kt`, `KeptAboveKeyboard.kt`, `CoveredTextToolbar.kt`, `workbench/VisualSectionEdits.kt`, `VisualChangeSheetHost.kt`, `grid/ChordProBlockChanges.kt` with `ChordProBlockChangeRemovalTest.kt`, `EditorVisualAddTest.kt`, and `ui/visual/CLAUDE.md` after plan 02 |

Lanes S, C, and P share no file: lane C edits no `CLAUDE.md`, and only lane P's plan 03 edits `grid/CLAUDE.md`. Lane V
starts when P has landed (both edit `ui/visual/CLAUDE.md`). Its plans 09 and 12 each name one check on an Android
emulator with Gboard, which its agent runs by the `platform-verification` skill's emulator recipe (its own emulator,
never a device, the debug build), since only the keyboard's side shows whether the words still garble; plan 12 stops
and reports if the emptied toolbar still draws a bubble. S, C, and P
may run at once; at most two Gradle builds run at a time (the hooks and `.githooks/verify` queue by themselves, a
direct `./gradlew` does not), so start the third lane's direct builds as an earlier lane finishes.

One worktree and branch per lane: `git worktree add .claude/worktrees/lane-<x> -b lane-<x> $START`. Spawn one
`general-purpose` subagent per lane on Opus, all in one message, with this prompt (the worktree path filled in):

> You carry out lane `<x>` of Campfire's 80th review in the worktree `<absolute worktree>`, on its branch `lane-<x>`.
> Your plans, in this order: `<plans>` in `documentation/issues/`. Load the `code-style` and `commit-messages` skills
> before the first edit. For each plan: read it and the files it names; implement exactly the plan, taking the
> recommended option, finding moved code by its quoted snippet; if the plan is wrong, impossible, or its own "drop this
> plan if" holds, do not improvise another fix: revert the working tree, leave the plan file, note why, and go on. Add
> the tests it asks for, and run a test that pins a defect once without the fix to see it fail (say so only in your
> report). Update the `CLAUDE.md` files and strings it names. Verify with the tests of the modules you touched
> (`./gradlew :libs:chordpro:desktopTest`, `:data:sync:implementation:desktopTest`, `:presentation:song-view:desktopTest`,
> `:presentation:state:desktopTest`, and for lane P `./gradlew :tools:screenshots:test --tests '*EditorVisual*'`) and a
> compile of every platform the change touches (`:app:desktop:compileKotlin`; lanes touching only `commonMain` need no
> more before the branch check). `git rm` the plan file in the same commit as its fix. Commit with one `-m` sentence, one
> fix one commit, as `CAMPFIRE_DEFER_GRADLE=1 git commit -m "…"`, then check
> `test "$(git cat-file commit HEAD | sed '1,/^$/d' | wc -l | tr -d ' ')" = "1"` and that `git show --stat HEAD` touched
> only that plan's files. Scratch files go only to `<scratchpad>/lane-<x>/`; run no script from another lane's folder.
> Every command starts with `cd <absolute worktree> &&` or uses `git -C <absolute worktree>`. Never `git stash`, never
> another branch, a merge, a push, a version bump, or a workflow dispatch. After the last plan, with nothing
> uncommitted: `git rebase main`, then `.githooks/verify --branch` (never piped through `tail` before `&&`); a failure
> is fixed in a commit of its own on top. Report: `NN: <hash> "<message>" — verified: <commands>`, then
> `Not done: NN — <why>`, then the `verify --branch` result.

## Landing

Merge order **S, C, P, V**: S stands alone; C changes the library functions the Visual pane reads; P follows because
its plan 03 edits the same package's notes; V is cut after P and lands last. For each lane as it reports: list the
paths its commits touched (`git -C <worktree> log --stat --format=%s main..lane-<x>`) and stop on any outside the lane's
files; in the lane's worktree `git rebase main`; if that replayed onto anything new, `.githooks/verify --branch` again;
then `git -C /Users/pandulapeter/Projects/Campfire merge --ff-only lane-<x>`.

After the last lane, the full build (the web link alone if the combined build runs out of memory):

```
./gradlew :app:android:assembleDebug :app:ios:linkDebugFrameworkIosSimulatorArm64 :app:web:wasmJsBrowserDistribution :app:desktop:packageDistributionForCurrentOS
```

A break is fixed by one more commit, never by rewriting landed ones. Then remove every lane's worktree and branch.

## Finish

`git log --format=%B $START..HEAD | grep -ciE 'co-authored|generated with|claude code|anthropic\.com'` prints 0;
`git log --oneline $START..HEAD` is one line per plan; `git status` is clean; no lane worktree or branch is left. With no
plan file left, delete this folder and commit it as `Remove the review plans.`; plans skipped stay, with the README
trimmed to them. Report the commit count and the skipped plans with reasons, and update the review's memory note. **Do
not push.**
