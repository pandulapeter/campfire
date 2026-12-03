<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Executing the 65th review's plans

For the orchestrating agent. Load the `codebase-review` skill (section 4 is the procedure) and `commit-messages`; this
file fills in what is specific to this sweep. Read `README.md` here first.

## Preconditions (stop and tell the user if one fails)

- `git status` in `/Users/pandulapeter/Projects/Campfire` is clean and the plans are committed.
- The challenge has run on all eight plans (`README.md`, "The challenge"); no decision is open.
- `./gradlew desktopTest` passes.
- `START=$(git rev-parse HEAD)`.

## Lanes

| Lane | Plans, in order | Worktree | Verification beyond the touched modules' `desktopTest` |
|---|---|---|---|
| I | 02, 03, 05 | `.claude/worktrees/lane-i` | `:app:desktop:compileKotlin`, `:app:web:compileKotlinWasmJs`; for 03 and 05 the private corpora before and after, as each plan says |
| P | 06, 10, 07 | `.claude/worktrees/lane-p` | `:app:desktop:compileKotlin`, `./gradlew :tools:screenshots:test --tests '*.songDetails.*'` |
| C | 01, 09 | `.claude/worktrees/lane-c` | `:app:desktop:compileKotlin`, `:app:android:compileDebugKotlin`, `:app:web:compileKotlinWasmJs` |

Each: `git worktree add .claude/worktrees/lane-<x> -b lane-<x> $START`. The lanes are independent; at most two Gradle
builds run at once (the hooks queue; a direct `./gradlew` does not), so start I and P together and C when one reports.
Copy `local.properties` into lane I's worktree for the corpus properties.

## Subagent prompt (one `general-purpose` agent per lane, on the most capable model)

> You carry out lane `<X>` of the 65th Campfire review: plans `<NN, NN>` in that order, from
> `documentation/issues/` in your worktree `<absolute worktree path>` (branch `lane-<x>`). Load the `codebase-review`
> skill and follow its section 4, "Per plan, in the lane's order", exactly, with the `code-style` and `commit-messages`
> skills loaded before the first edit and the first commit.
> - Every command starts with `cd <absolute worktree path> &&` or uses `git -C <absolute worktree path>`. Never edit
>   the main checkout, never `git stash`, never create another branch, merge, push, or bump the version.
> - Scratch files go to `<scratchpad>/lane-<x>/` only; run no script from another lane's folder.
> - Implement exactly the plan. Re-locate code by the quoted snippet, not the line number. If the plan is wrong or
>   impossible, or its own "drop this plan if" holds, revert the tree, leave the plan file, note why, and move on; do
>   not improvise another fix.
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

- **I:** 02's timing tests must pass before its commit; if one still fails after the named fixes, sample the stack and
  fix what it shows in the same commit, or stop and report. 03 and 05 are reverted, their plan files left, if a corpus
  score falls. The corpora are private: name no document of them in a commit, a test, or a doc.
- **P:** 06 changes no fold key of a song without a `{chord}`; its existing `~n` tests must pass unchanged.
- **C:** 09 applies after 01 (both edit `libs/chordpro/CLAUDE.md`, on different lines). Its three strings are translated
  properly into all 13 other languages in the same commit and name no input device. In 01, if a test resists, drop the
  Title button part first, then the header layout part; the editors' own joining must land.

## Landing (the orchestrator, in the order I, P, C)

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
`Remove the review plans.`; update the memory note `65th-review.md`. **Do not push.**
