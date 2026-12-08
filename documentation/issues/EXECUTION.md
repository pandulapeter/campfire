<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Executing the 73rd review's plans

Started by the owner with "Follow `documentation/issues/EXECUTION.md`." Read `README.md` here first (lanes, merge
order, decisions), and the `codebase-review` skill's section 4, which this restates for this sweep.

## Preconditions

Stop and tell the owner if any fails: the main checkout's tree is clean and these plans are committed; `./gradlew
desktopTest` passes; plans 01, 02, 32, and 40 each carry the `**Decided**` line of their decision (README, Decisions).
Another session may be landing work on `main`: every plan is found by its quoted snippet. Note
`START=$(git rev-parse HEAD)`.

## Lanes

Two waves; one worktree, one branch, and one `general-purpose` subagent per lane, spawned in one message:

1. **C** (12, 13, 14, 11, 10), **G** (31, 30, 34), **E** (01, 02, 03, 04, 05), and **S** (32), each
   `git worktree add .claude/worktrees/lane-<x> -b lane-<x> $START`. Land C, then G, then E; S whenever it reports.
2. **U** (20, 24, 21, 22, 23, 25), cut from `main` once E has landed, and **D** (40), cut from `main` once every
   other lane has landed.

At most two Gradle builds run at once: the hooks and `.githooks/verify` queue by themselves, a direct `./gradlew` does
not, so start C and G first and E and S as they finish, or have each lane run its targeted tests through `verify`.

## The lane prompt

> You carry out the plans of lane **<X>** of Campfire's 73rd review in the worktree `<absolute worktree path>`, on
> branch `lane-<x>`. Plans, in this order: **<numbers>**, each `documentation/issues/NN-*.md`. Read
> `documentation/issues/README.md` (the decisions and the shared-file rules), then for each plan:
>
> 1. Read the plan and the files it names, and the nearest `CLAUDE.md`. Load the `code-style` skill before the first
>    edit. A `**Decided**` line under the plan's header overrides whatever the plan says below it.
> 2. Implement exactly the plan, taking the decided option, else the recommended one. Find moved code by the quoted
>    snippet. If the plan is wrong, impossible, or its own "drop this plan if" holds, do not improvise: revert the
>    tree, leave the plan file, note why, move on.
> 3. Add its tests; a test that pins a defect is run once without the fix and seen failing (said only in your report).
>    Update the `CLAUDE.md` lines and strings it names, a new string translated into every `values-*` folder.
> 4. Verify: the touched modules' `desktopTest`; `:app:desktop:compileKotlin` for `:presentation`;
>    `:app:web:compileKotlinWasmJs` for anything `commonMain` in `:libs` or `:presentation:music`;
>    `./gradlew :tools:screenshots:test --tests '<the test class>'` where the plan adds or changes a UI test. What
>    needs a device or a browser is skipped, and named in your report only where a mistake would hurt.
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

- **E**: 04 starts with its measuring probe (a throwaway test in the lane's scratch folder, never committed) and drops
  itself where the numbers say so; report the numbers either way.
- **G**: 34's `GroovePlanner.plan(…)` call takes the signature 30 leaves.
- **S**: run the Dropbox simulation's seed 31953 before and after, as the plan says, and report both; if a seed the
  Google Drive plan records stops reproducing, say which, and change nothing in that plan.
- **U**: 20 before 24 (both edit `StepCell` and `CellMark`); 21, 22, and 23 in that order (all edit
  `BackingChordLaneHost`); 25's drag test relies on 22.
- **D**: docs only; no Gradle.

## Landing

In the order above, as lanes report: list what each commit touched (`git -C <worktree> log --stat --format=%s
main..lane-<x>`) and stop on a path outside the lane's files; `git rebase main` in the lane's worktree, resolving the
shared files word by word with both sides kept; `.githooks/verify --branch` again if the rebase replayed onto anything
new; `git -C <main checkout> merge --ff-only lane-<x>`; then `git worktree remove` and `git branch -d`.

After the last lane, the full build: `./gradlew :app:android:assembleDebug
:app:ios:linkDebugFrameworkIosSimulatorArm64 :app:web:wasmJsBrowserDistribution
:app:desktop:packageDistributionForCurrentOS`. A break is fixed by one more commit, never by rewriting landed ones.

## Finish

Plan files still present are the skipped ones: leave them, with the README trimmed to them. With none left, delete the
folder and commit `Remove the review plans.` Check `git log --format=%B $START..HEAD | grep -ciE 'co-authored|generated
with|claude code|anthropic\.com'` prints 0, the log is one line per plan, `git status` is clean, and no lane worktree or
branch is left. Update the `73rd-review` memory. Do not push.
