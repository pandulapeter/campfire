<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Executing the 85th review's plans

The brief for the orchestrating agent, started with "Follow `documentation/issues/EXECUTION.md`." Load the
`codebase-review` skill (its section 4 is the procedure this restates), `commit-messages`, and `code-style` first.

## Preconditions

Stop and tell the owner if one fails: `git status` is clean and this folder is committed; every plan carries its
`**Challenged:**` line; `./gradlew desktopTest` passes. Then `START=$(git rev-parse HEAD)`.

## Lanes

| Lane | Plans, in order | Worktree and branch |
|---|---|---|
| D | 01 | `.claude/worktrees/lane-d`, `lane-d` |
| G | 02 | `.claude/worktrees/lane-g`, `lane-g` |

`git worktree add .claude/worktrees/lane-<x> -b lane-<x> $START` for each, both cut from `START`: neither builds on the
other. Two plans of about a screen each: do them yourself, one after the other, unless the owner asks for subagents
(then one `general-purpose` subagent per lane on `opus`, in one message, given the procedure below with `<x>`, the plan,
and the absolute `<worktree>` filled in).

## Per plan

Every command starts with `cd <worktree> &&` or uses `git -C <worktree>`; scratch files go to `<scratchpad>/lane-<x>/`
only; never `git stash`; never another branch, a merge, a push, a version bump, or a dispatched workflow from a lane.

1. Read the plan and the files it names, and the nearest `CLAUDE.md` of every directory it changes.
2. Implement exactly the plan, finding moved code by the quoted snippet. If the plan is wrong or impossible, do not
   improvise another fix: revert the working tree, leave the plan file, note why, and go on.
3. Both plans preserve behaviour: check the move mechanically as the plan says, and add no test.
4. Verify: `./gradlew :presentation:design-system:desktopTest :app:desktop:compileKotlin` and
   `./gradlew :tools:screenshots:test --tests '*Search*'` for 01; `./gradlew :presentation:song-view:desktopTest
   :app:desktop:compileKotlin` and `./gradlew :tools:screenshots:test` for 02.
5. `git rm` the plan file in the same commit as its fix.
6. Commit with one `-m` sentence, one plan one commit, as `CAMPFIRE_DEFER_GRADLE=1 git commit -m "…"`, then check it:

   ```
   test "$(git cat-file commit HEAD | sed '1,/^$/d' | wc -l | tr -d ' ')" = "1" || echo "MORE THAN ONE LINE"
   git log -1 --format=%B | grep -qiE 'co-authored|generated with|claude code|anthropic\.com' && echo "ATTRIBUTION"
   git show --stat HEAD
   ```

   and amend on the spot if either line prints or the commit touched a file outside the plan's.
7. With nothing uncommitted: `git rebase main` and `.githooks/verify --branch`; a failure is fixed in a commit of its
   own on top.

## Landing

In the order **D, G**: list what each commit touched (`git -C <worktree> log --stat --format=%s main..lane-<x>`) and
stop on a path outside the lane's files (the README's Lanes table); in the lane's worktree `git rebase main`; if the
rebase replayed onto anything new, `.githooks/verify --branch` again; then, in the main checkout,
`git merge --ff-only lane-<x>`. After the last lane, the full build:

```
./gradlew :app:android:assembleDebug :app:ios:linkDebugFrameworkIosSimulatorArm64 :app:desktop:packageDistributionForCurrentOS
./gradlew :app:web:wasmJsBrowserDistribution
```

A break is fixed by one more commit, never by rewriting landed ones. Then `git worktree remove
.claude/worktrees/lane-<x>` and `git branch -d lane-<x>`.

## Finish

`git log --format=%B $START..HEAD | grep -ciE 'co-authored|generated with|claude code|anthropic\.com'` prints 0;
`git log --oneline $START..HEAD` is one line per plan; `git status` is clean; `git worktree list` and `git branch` show
no lane left. With no plan file left, delete this folder and commit it as `Remove the review plans.` without asking;
a skipped plan keeps the folder, the README trimmed to it, until the owner decides. Update the memory note
`85th-review.md`. **Do not push.**
