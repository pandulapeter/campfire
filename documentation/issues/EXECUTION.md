<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Executing the 69th review's plans

For the orchestrating agent. Load the `codebase-review` skill (section 4 is the procedure) and `commit-messages`; this
file fills in what is specific to this sweep. Read `README.md` here first.

## Preconditions (stop and tell the user if one fails)

- `git status` in `/Users/pandulapeter/Projects/Campfire` is clean and the plans are committed.
- The challenge has run on all three plans and no decision is open (`README.md`).
- `./gradlew desktopTest` passes.
- `START=$(git rev-parse HEAD)`.

## Lanes

In parallel, each in `.claude/worktrees/lane-<x>` (`git worktree add .claude/worktrees/lane-<x> -b lane-<x> $START`), without
`local.properties`:

- **S**: plan 01. Tests: `:data:sync:implementation:desktopTest` (the simulation included), `:domain:implementation:desktopTest`.
  Compile: `:app:desktop:compileKotlin`, `:app:android:compileDebugKotlin`, `:app:ios:linkDebugFrameworkIosSimulatorArm64`,
  `:app:web:compileKotlinWasmJs`.
- **R**: plans 02, then 03. Tests: `python3 -m unittest discover -s .github/scripts -p 'test_*.py'`, also once with
  `GITHUB_EVENT_NAME=release`; `actionlint` on the changed workflows where it is installed. No Gradle.

## Subagent prompt (one `general-purpose` agent per lane, on the most capable model)

> You carry out lane <X> of the 69th Campfire review: plans <NN> in that order, from `documentation/issues/` in your worktree
> `<absolute worktree path>` (branch `lane-<x>`). Load the `codebase-review` skill and follow its section 4, "Per plan, in the
> lane's order", exactly, with the `code-style` and `commit-messages` skills loaded before the first edit and the first commit.
> - Every command starts with `cd <absolute worktree path> &&` or uses `git -C <absolute worktree path>`. Never edit the main
>   checkout, never `git stash`, never create another branch, merge, push, bump the version, or dispatch, rerun, or cancel a
>   workflow.
> - Scratch files go to `<scratchpad>/lane-<x>/` only.
> - Implement exactly the plan. Re-locate code by the quoted snippet, not the line number. If the plan is wrong or impossible,
>   revert the tree, leave the plan file, note why, and move on; do not improvise another fix.
> - A test that pins a defect is run once without the fix and seen failing; say so only in your report.
> - Verify with your lane's commands in `EXECUTION.md`.
> - `git rm` the plan file in its fix's commit; one fix, one commit, one `-m` sentence
>   (`CAMPFIRE_DEFER_GRADLE=1 git commit -m "…"`), then the two commit checks of section 4, step 6, and `git show --stat HEAD`.
> - Keep `SyncEngine.kt` within 500 lines (lane S).
> - After the last plan: `git rebase main`, `.githooks/verify --branch`; a failure is fixed in a commit of its own.
> - Report: `NN: <hash> "<message>" — verified: <commands>; skipped manual: <what, why>`, then `Not done: NN — <why>`, then
>   the `verify --branch` result.

## Landing and finish

Section 4's "Landing", "Finish", and "Last step", in the order S, R. After landing, the full build, the web link on its own:

```
./gradlew :app:android:assembleDebug :app:ios:linkDebugFrameworkIosSimulatorArm64 :app:desktop:packageDistributionForCurrentOS
./gradlew :app:web:wasmJsBrowserDistribution
```

With no plan file left, delete `documentation/issues/`, commit `Remove the review plans.`, and update the memory note
`69th-review.md`. **Do not push.**
