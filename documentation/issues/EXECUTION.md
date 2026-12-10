<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Executing the 77th review's plans

The brief for the orchestrating agent, started with "Follow `documentation/issues/EXECUTION.md`." Load the
`codebase-review` skill (section 4 is the procedure this restates) and `commit-messages` first. Never push.

## Preconditions

Stop and tell the owner if any fails:

- `git status` is clean and this folder is committed.
- Every row of the README's Decisions table has the owner's answer recorded in the README. A plan whose answer is not
  its recommended option is rewritten to the chosen one before its lane starts; a plan the owner declined is deleted.
- `./gradlew desktopTest` passes.

Then `START=$(git rev-parse HEAD)`.

## Lanes

| Lane | Cut from | Plans, in order |
|---|---|---|
| E | `START` | 23, 24, 25 |
| F | `START` | 10, 11, 12, 14, 37, 13, 16, 15 |
| S | `START` | 01, 02, 07, 03, 35, 04, 05, 06 |
| W | `main` once E, F, and S have landed | 20, 21, 22, 36, 39, 41, 42, 44, 47, 48, 52, 50, 51, 38, 40, 43, 45, 49, 46, 53 |

`git worktree add .claude/worktrees/lane-<x> -b lane-<x> <cut>`; E, F, and S are spawned in one message, one
`general-purpose` subagent each on the most capable model; W when the three have landed. At most two Gradle builds run
at once: the hooks and `.githooks/verify` queue by themselves, a direct `./gradlew` does not.

## The lane prompt

> You carry out lane `<X>` of Campfire's 77th review in the worktree `<absolute worktree>` (branch `lane-<x>`), and
> nowhere else. Your plans, in this order: `<numbers>`, each a file `documentation/issues/NN-*.md` in your worktree.
> Read `documentation/issues/README.md` (the lanes, the shared-file rules, the file size budgets) first, and load the
> `code-style` and `commit-messages` skills before the first edit.
>
> Per plan: read it and the files it names; implement exactly it, taking the recommended option unless the README's
> Decisions table records another; find moved code by the quoted snippet. If the plan is wrong, impossible, or its own
> "drop this plan if" holds, do not improvise: revert the tree, leave the plan file, note why, and go on. Add its tests
> (a test pinning a defect is seen failing once without the fix, which only your report mentions), its `CLAUDE.md`
> lines, and its strings in all 15 languages. Verify with the tests of the touched modules and a compile of every
> platform the change touches (below). `git rm` the plan file in the fix's commit. Commit with
> `CAMPFIRE_DEFER_GRADLE=1 git commit -m "<one sentence>"`: one fix, one commit, one line, no trailer; then
> `git show --stat HEAD` to confirm it touched only that plan's files.
>
> Rules: every command starts with `cd <absolute worktree> &&` or uses `git -C <absolute worktree>`; scratch files go
> to `<scratchpad>/lane-<x>/` only; never `git stash`, another branch, a merge, a push, or a version bump. A file,
> function, or constructor past its size limit may not end a commit longer than it began.
>
> After the last plan, with nothing uncommitted: `git rebase main`, then `.githooks/verify --branch`; a failure is
> fixed in a commit of its own on top. Report: `NN: <hash> "<message>" — verified: <commands>`, then
> `Not done: NN — <why>`, then the `verify --branch` result.

## Verification commands

- Unit tests: `./gradlew :<module>:desktopTest --tests "<class>"`; the lane's last check is `.githooks/verify --branch`.
- UI tests: `./gradlew :tools:screenshots:test --tests "<class>"`.
- Other platforms where a change is not common code only: `:<module>:compileDebugKotlinAndroid`,
  `:<module>:compileKotlinIosSimulatorArm64`, `:<module>:compileKotlinWasmJs` (lane E's 24 and 25 touch `wasmJsMain`:
  also `./gradlew :libs:metronome:implementation:wasmJsBrowserTest`).

## Landing

In the order **E, F, S, W**, as lanes report: list what each commit touched
(`git -C <worktree> log --stat --format=%s main..lane-<x>`) and stop on a path outside the lane's files; in the lane's
worktree `git rebase main`, resolving `strings.xml` and `CLAUDE.md` conflicts by keeping every key and sentence of both
sides; if the rebase replayed onto anything new, `.githooks/verify --branch` again; then
`git -C <main checkout> merge --ff-only lane-<x>`, `git worktree remove`, and `git branch -d`. After W, the full build
(`./gradlew desktopTest :tools:screenshots:test` and the release compiles `.githooks/verify --branch` names); a break is
fixed by one more commit.

## Finish

Plan files still present are the skipped ones: leave them, trim the README to them, and report why. With none left,
delete this folder as `Remove the review plans.` Check that `git log --format=%B START..HEAD` holds no attribution line
and one line per plan, that no lane worktree or branch is left, and update the memory note `77th-review.md`. Tell the
owner that the website's backing format page needs a pass against lane F's specification changes.
