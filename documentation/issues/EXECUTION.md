<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Executing the 67th review's plans

For the orchestrating agent. Load the `codebase-review` skill (section 4 is the procedure) and `commit-messages`; this
file fills in what is specific to this sweep. Read `README.md` here first.

## Preconditions (stop and tell the user if one fails)

- `git status` in `/Users/pandulapeter/Projects/Campfire` is clean and the plans are committed.
- The challenge has run on all three plans (`README.md`, "The challenge"); the open decision has an answer.
- `./gradlew desktopTest` passes.
- `START=$(git rev-parse HEAD)`.

## Lanes

| Lane | Plans, in order | Worktree | Verification beyond the touched modules' `desktopTest` |
|---|---|---|---|
| A | 01, 03 | `.claude/worktrees/lane-a` | `:app:desktop:compileKotlin`, `:app:web:compileKotlinWasmJs`, `:app:android:compileDebugKotlin` |
| B | 02 | `.claude/worktrees/lane-b` | `:app:desktop:compileKotlin`, `:app:web:compileKotlinWasmJs` |

The touched modules' tests: lane A `:presentation:foundation:desktopTest :data:model:desktopTest
:domain:implementation:desktopTest :presentation:state:desktopTest`; lane B `:data:source:local:implementation:desktopTest`.

Each: `git worktree add .claude/worktrees/lane-<x> -b lane-<x> $START`. The lanes are independent; two lanes are within
the two Gradle builds allowed at once, so start both together. No lane needs `local.properties`.

## Subagent prompt (one `general-purpose` agent per lane, on the most capable model)

> You carry out lane `<X>` of the 67th Campfire review: plans `<NN, NN>` in that order, from
> `documentation/issues/` in your worktree `<absolute worktree path>` (branch `lane-<x>`). Load the `codebase-review`
> skill and follow its section 4, "Per plan, in the lane's order", exactly, with the `code-style` and `commit-messages`
> skills loaded before the first edit and the first commit.
> - Every command starts with `cd <absolute worktree path> &&` or uses `git -C <absolute worktree path>`. Never edit
>   the main checkout, never `git stash`, never create another branch, merge, push, or bump the version.
> - Scratch files go to `<scratchpad>/lane-<x>/` only; run no script from another lane's folder.
> - Implement exactly the plan, taking its recommended option. Re-locate code by the quoted snippet, not the line
>   number. If the plan is wrong or impossible, revert the tree, leave the plan file, note why, and move on; do not
>   improvise another fix.
> - A test that pins a defect is run once without the fix and seen failing; say so only in your report.
> - Verify with `./gradlew <the lane's desktopTest tasks>` and: `<the lane's verification from the table>`.
> - `git rm` the plan file in its fix's commit; one fix, one commit, one `-m` sentence
>   (`CAMPFIRE_DEFER_GRADLE=1 git commit -m "…"`), then the two commit checks of section 4, step 6, and
>   `git show --stat HEAD` to confirm only the plan's files were touched.
> - Your lane owns only: `<the lane's files from README.md's Lanes table>`. A needed edit outside them stops the plan.
> - After the last plan: `git rebase main`, `.githooks/verify --branch`; a failure is fixed in a commit of its own.
> - Report: `NN: <hash> "<message>" — verified: <commands>; skipped manual: <what, why>`, then `Not done: NN — <why>`,
>   then the `verify --branch` result.

Lane notes to add to the prompt:

- **A:** 01's test counts receptions open at once on a `StandardTestDispatcher`; it compares no clock or heap figure.
  03 applies after 01 (it calls 01's `ArchiveReceiver.receiveCompanion` and edits the same two platform files); check
  `wc -l` of `FilePicker.wasmJs.kt` after each plan and keep it at most 500, as 03 says. 03 leaves archives
  (`ArchiveImagePaths`) alone; if you see an archive shaped like its case (b) misbehave, name it in the report only.
- **B:** 02's stress test may pass without the fix by chance: run it a few times without the fix and report how often
  it failed; keep it either way, as the plan says.

## Landing (the orchestrator, in the order B, A)

As section 4's "Landing": list each lane commit's paths and stop on any outside the lane's files, `git rebase main` in
the lane's worktree, `.githooks/verify --branch` again if the rebase replayed onto anything new, then
`git -C /Users/pandulapeter/Projects/Campfire merge --ff-only lane-<x>`. After the last lane, the full build (the web
link on its own, since the combined build runs out of memory):

```
./gradlew :app:android:assembleDebug :app:ios:linkDebugFrameworkIosSimulatorArm64 :app:desktop:packageDistributionForCurrentOS
./gradlew :app:web:wasmJsBrowserDistribution
```

A break is fixed by one more commit. Remove each lane's worktree and branch.

## Finish

Section 4's "Finish" and "Last step": the attribution grep prints 0, one commit per plan since `START`, `git status`
clean, no lane worktree or branch left; with no plan file left, delete `documentation/issues/` and commit
`Remove the review plans.`; update the memory note `67th-review.md`. **Do not push.**
