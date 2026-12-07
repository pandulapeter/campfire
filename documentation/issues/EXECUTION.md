<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Executing the 72nd review's plans

Started by the owner with "Follow `documentation/issues/EXECUTION.md`." Read `README.md` here first (lanes, merge
order, decisions), and the `codebase-review` skill's section 4, which this restates for this sweep.

## Preconditions

Stop and tell the owner if any fails: the main checkout's tree is clean and these plans are committed; `./gradlew
desktopTest` passes; no plan file lacks its `**Decided**` line where the README names a decision for it. Another
session may be landing backing work on `main`: that is expected, and why every plan is found by its quoted snippet.
Note `START=$(git rev-parse HEAD)`.

## Lanes

Three waves; within a wave one worktree, one branch, and one Opus `general-purpose` subagent per lane, spawned in one
message:

1. **F** (16, 18, 19), **E** (01, 02, 04, 07, 05, 03, 06), **M** (09, 08, 10, 12, 15), each
   `git worktree add .claude/worktrees/lane-<x> -b lane-<x> $START`. Land F, then E, then M.
2. **U** (20, 21, 23, 11, 22, 24, 28, 26, 27, 30, 25), cut from `main` once M has landed.
3. **T** (17, 14), cut from `main` once U has landed.

At most two Gradle builds run at once: the hooks and `.githooks/verify` queue by themselves, a direct `./gradlew` does
not, so in wave 1 a lane runs its targeted tests through `verify` or waits its turn.

## The lane prompt

> You carry out the plans of lane **<X>** of Campfire's 72nd review in the worktree `<absolute worktree path>`, on
> branch `lane-<x>`. Plans, in this order: **<numbers>**, each `documentation/issues/NN-*.md`. Read
> `documentation/issues/README.md` (the decisions), then for each plan:
>
> 1. Read the plan and the files it names, and the nearest `CLAUDE.md`. Load the `code-style` skill before the first
>    edit. A `**Decided**` line under the plan's header overrides whatever the plan says below it.
> 2. Implement exactly the plan, taking the decided option, else the recommended one. Find moved code by the quoted
>    snippet: the Backing screen changes on `main` meanwhile. If the plan is wrong, impossible, or its own "drop this
>    plan if" holds, do not improvise: revert the tree, leave the plan file, note why, move on.
> 3. Add its tests; a test that pins a defect is run once without the fix and seen failing (said only in your report).
>    Update the `CLAUDE.md` lines and strings it names, a new string translated into every `values-*` folder.
> 4. Verify: the touched modules' `desktopTest`; `:app:desktop:compileKotlin` for `:presentation`;
>    `:app:web:compileKotlinWasmJs` and the module's `wasmJsBrowserTest` for `wasmJsMain`;
>    `:app:android:compileDebugKotlin` for `androidMain`; `:app:ios:linkDebugFrameworkIosSimulatorArm64` for
>    `iosMain`; `./gradlew :tools:screenshots:test --tests '*BackingFlowTest*'` where the plan adds a UI test. What
>    needs a device or a browser's sound is skipped, and named in your report only where a mistake would hurt.
> 5. `git rm` the plan file in the same commit as its fix.
> 6. Load the `commit-messages` skill; `CAMPFIRE_DEFER_GRADLE=1 git commit -m "<one sentence>"`, one plan one commit;
>    then check `test "$(git cat-file commit HEAD | sed '1,/^$/d' | wc -l | tr -d ' ')" = "1"` and `git show --stat
>    HEAD` (only that plan's files), amending on the spot if either fails.
> 7. After the last plan, with nothing uncommitted: `git rebase main` and `.githooks/verify --branch`; a failure is
>    fixed in a commit of its own on top.
>
> Rules: every command starts with `cd <absolute worktree path> &&` or uses `git -C` it; scratch files only in
> `<scratchpad>/lane-<x>/`; never `git stash`, another branch, a merge, a push, a version bump, or a workflow
> dispatch; no test is ever `@Ignore`d. Report: `NN: <hash> "<message>" — verified: <commands>; skipped: <what, why>`
> per plan, then `Not done: NN — <why>`, then the `verify --branch` result.

Lane notes to add to the prompt:

- **E**: 01 first, and before its browser test is committed, run it on Linux (the Lima VM `campfire-linux`, Playwright's
  Chromium) as the plan says: `test-web` runs on every push, and a clock that does not run there would turn `main`
  red. 03 before 06.
- **M**: 09 first (it gives the test's `player()` its `arrange` parameter and the controller its `stopSound`).
- **U**: 11 before 22 (the one `ShortcutScope.BACKING`); 22's buttons go on the click's pill, as its `**Decided**` line
  says; 26 lays the heads out on the left; all UI tests go into `BackingFlowTest`.
- **T**: 17 before 14; 14 is the two-bar option only, with no change to `:libs:metronome`.

## Landing

In the README's order, as lanes report: `git -C <worktree> log --stat --format=%s main..lane-<x>` (stop on a path
outside the lane's files), `git rebase main` in the worktree (conflicts in a `CLAUDE.md` or `strings.xml` keep every
sentence and key of both sides), `.githooks/verify --branch` again if the rebase replayed onto anything new, then
`git -C <main checkout> merge --ff-only lane-<x>`, `git worktree remove`, and `git branch -d`. After the last lane,
the full build, the web link on its own:

```
./gradlew :app:android:assembleDebug :app:ios:linkDebugFrameworkIosSimulatorArm64 :app:desktop:packageDistributionForCurrentOS
./gradlew :app:web:wasmJsBrowserDistribution
```

A break is fixed by one more commit, never by rewriting landed ones.

## Finish

Plan files still present are the skipped ones: leave them with the README trimmed to them, and ask. With none left,
delete this folder and commit `Remove the review plans.` Check `git log --format=%B $START..HEAD | grep -ciE
'co-authored|generated with|claude code|anthropic\.com'` prints 0, one line per commit, a clean `git status`, and no
lane left in `git worktree list` or `git branch`. Update the `72nd-review` memory. Do not push.
