<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Executing the 63rd review's plans

For the orchestrating agent. Load the `codebase-review` skill (section 4 is the procedure) and `commit-messages`; this
file fills in what is specific to this sweep. Read `README.md` here first.

## Preconditions (stop and tell the user if one fails)

- `git status` in `/Users/pandulapeter/Projects/Campfire` is clean apart from `documentation/issues/`.
- The challenge has run on all five plans (`README.md`, "The challenge") and every decision is answered ("Decisions").
- `./gradlew desktopTest` passes.
- Commit the plans if untracked (`Add the 63rd review plans.`), then `START=$(git rev-parse HEAD)`.

## Lanes

| Lane | Plans, in order | Worktree | Verification beyond `desktopTest` |
|---|---|---|---|
| P | 05 | `.claude/worktrees/lane-p` | `./gradlew :app:ios:linkDebugFrameworkIosSimulatorArm64`, then the plan's Manual check (`xcodebuild -showBuildSettings` for both configurations and a `plutil` comparison of the Release `Info.plist`) |
| C | 03, 04 | `.claude/worktrees/lane-c` | `./gradlew :libs:chordpro:desktopTest :libs:chordsheet:desktopTest :domain:implementation:desktopTest`, `:app:desktop:compileKotlin`, `:app:web:compileKotlinWasmJs` |
| D | 01, 02 | `.claude/worktrees/lane-d` | `:app:desktop:compileKotlin`, `./gradlew :tools:screenshots:test --tests '*.songDetails.dock.*' --tests '*.songDetails.PageCountTest'` |

Each: `git worktree add .claude/worktrees/lane-<x> -b lane-<x> $START`. All three lanes are independent; at most two
Gradle builds run at once (the hooks queue; a direct `./gradlew` does not), so start P and C together and D when P
reports.

## Subagent prompt (one `general-purpose` agent per lane, on the most capable model, all in one message)

> You carry out lane `<X>` of the 63rd Campfire review: plans `<NN, NN>` in that order, from
> `documentation/issues/` in your worktree `<absolute worktree path>` (branch `lane-<x>`). Load the `codebase-review`
> skill and follow its section 4, "Per plan, in the lane's order", exactly, with the `code-style` and `commit-messages`
> skills loaded before the first edit and the first commit.
> - Every command starts with `cd <absolute worktree path> &&` or uses `git -C <absolute worktree path>`. Never edit
>   the main checkout, never `git stash`, never create another branch, merge, push, or bump the version.
> - Scratch files go to `<scratchpad>/lane-<x>/` only; run no script from another lane's folder.
> - Implement exactly the plan. Re-locate code by the quoted snippet, not the line number. If the plan is wrong or
>   impossible, revert the tree, leave the plan file, note why, and move on; do not improvise another fix.
> - A test that pins a defect is run once without the fix and seen failing; say so only in your report.
> - Verify with `./gradlew desktopTest` for the touched modules and: `<the lane's verification from the table>`.
> - `git rm` the plan file in its fix's commit; one fix, one commit, one `-m` sentence
>   (`CAMPFIRE_DEFER_GRADLE=1 git commit -m "…"`), then the two commit checks of section 4, step 6, and
>   `git show --stat HEAD` to confirm only the plan's files were touched.
> - Your lane owns only: `<the lane's files from README.md's Lanes table>`. A needed edit outside them stops the plan.
> - After the last plan: `git rebase main`, `.githooks/verify --branch`; a failure is fixed in a commit of its own.
> - Report: `NN: <hash> "<message>" — verified: <commands>; skipped manual: <what, why>`, then `Not done: NN — <why>`,
>   then the `verify --branch` result.

Lane notes to add to the prompt:

- **P:** no Dropbox key is needed. The Release `Info.plist` must come out byte-for-byte as before; if it does not,
  revert and report.
- **C:** 04 applies on top of 03 and makes `isPlacedChordLine` `internal` without changing it. 04's reach is every
  rewrite (the owner's decision); its costs are listed in the plan and need no further question.
- **D:** 02 applies on top of 01. The 96 dp beats minimum and "the card shares the panel where it fits" are decided.
  The UI tests take minutes; run only the dock package's and `PageCountTest`, the hook runs the changed packages'.

## Landing (the orchestrator, in the order P, C, D)

As section 4's "Landing": list each lane commit's paths and stop on any outside the lane's files, `git rebase main` in
the lane's worktree, `.githooks/verify --branch` again if the rebase replayed onto anything new, then
`git -C /Users/pandulapeter/Projects/Campfire merge --ff-only lane-<x>`. After the last lane, the full build (run the
web link on its own if the combined build runs out of memory):

```
./gradlew :app:android:assembleDebug :app:ios:linkDebugFrameworkIosSimulatorArm64 :app:desktop:packageDistributionForCurrentOS
./gradlew :app:web:wasmJsBrowserDistribution
```

A break is fixed by one more commit. Remove each lane's worktree and branch.

## Finish

Section 4's "Finish" and "Last step": the attribution grep prints 0, one commit per plan since `START` (plus the plans'
own), `git status` clean, no lane worktree or branch left; with no plan file left, delete `documentation/issues/` and
commit `Remove the review plans.`; update the memory note `63rd-review.md`. **Do not push.**
