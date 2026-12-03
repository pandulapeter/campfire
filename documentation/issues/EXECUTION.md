<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Executing the 68th review's plans

For the orchestrating agent. Load the `codebase-review` skill (section 4 is the procedure) and `commit-messages`; this
file fills in what is specific to this sweep. Read `README.md` here first.

## Preconditions (stop and tell the user if one fails)

- `git status` in `/Users/pandulapeter/Projects/Campfire` is clean and the plans are committed.
- The challenge has run on all three plans and no decision is open (`README.md`).
- `./gradlew desktopTest` passes.
- `START=$(git rev-parse HEAD)`.

## Lane

One lane, S: plans 01, 02, 03 in that order, in `.claude/worktrees/lane-s`
(`git worktree add .claude/worktrees/lane-s -b lane-s $START`). It needs no `local.properties`.

Tests: `:data:source:local:implementation:desktopTest :data:repository:implementation:desktopTest
:data:sync:implementation:desktopTest :domain:implementation:desktopTest`, and after 01 and 03 also
`:data:source:local:implementation:iosSimulatorArm64Test`. Compile: `:app:desktop:compileKotlin`,
`:app:android:compileDebugKotlin`, `:app:ios:linkDebugFrameworkIosSimulatorArm64`, and `:app:web:compileKotlinWasmJs`.

## Subagent prompt (one `general-purpose` agent, on the most capable model)

> You carry out lane S of the 68th Campfire review: plans 01, 02, and 03 in that order, from `documentation/issues/` in your
> worktree `<absolute worktree path>` (branch `lane-s`). Load the `codebase-review` skill and follow its section 4, "Per plan,
> in the lane's order", exactly, with the `code-style` and `commit-messages` skills loaded before the first edit and the first
> commit.
> - Every command starts with `cd <absolute worktree path> &&` or uses `git -C <absolute worktree path>`. Never edit the main
>   checkout, never `git stash`, never create another branch, merge, push, or bump the version.
> - Scratch files go to `<scratchpad>/lane-s/` only.
> - Implement exactly the plan. Re-locate code by the quoted snippet, not the line number. If the plan is wrong or impossible,
>   revert the tree, leave the plan file, note why, and move on; do not improvise another fix.
> - A test that pins a defect is run once without the fix and seen failing; say so only in your report.
> - Verify with the tests and compiles of `EXECUTION.md`. The sync simulation's tests are part of `:data:sync:implementation`.
> - `git rm` the plan file in its fix's commit; one fix, one commit, one `-m` sentence
>   (`CAMPFIRE_DEFER_GRADLE=1 git commit -m "…"`), then the two commit checks of section 4, step 6, and `git show --stat HEAD`.
> - Keep `SyncEngine.kt`, `SyncRunner.kt`, and `JvmFileStorage.kt` within 500 lines.
> - After the last plan: `git rebase main`, `.githooks/verify --branch`; a failure is fixed in a commit of its own.
> - Report: `NN: <hash> "<message>" — verified: <commands>; skipped manual: <what, why>`, then `Not done: NN — <why>`, then
>   the `verify --branch` result.

## Landing and finish

Section 4's "Landing", "Finish", and "Last step". After landing, the full build, the web link on its own:

```
./gradlew :app:android:assembleDebug :app:ios:linkDebugFrameworkIosSimulatorArm64 :app:desktop:packageDistributionForCurrentOS
./gradlew :app:web:wasmJsBrowserDistribution
```

With no plan file left, delete `documentation/issues/`, commit `Remove the review plans.`, and update the memory note
`68th-review.md`. **Do not push.**
