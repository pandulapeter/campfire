<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Executing the 79th review's plans

The brief for the orchestrating agent, started with "Follow `documentation/issues/EXECUTION.md`." It carries out
section 4 of the `codebase-review` skill for this sweep; read that section and the `commit-messages` skill first.

## Preconditions

Stop and tell the owner if any fails:

- `git status` is clean on `main` and this folder is committed.
- Every plan has its `**Challenged:**` line (all five do).
- Both decisions in `README.md` have an answer; plan 02 is carried out as the answers say.
- `./gradlew desktopTest` passes.

Then `START=$(git rev-parse HEAD)`.

## Lanes

| Lane | Worktree and branch | Plans, in order | Model |
|---|---|---|---|
| S | `.claude/worktrees/lane-s`, `lane-s` | 01 | opus |
| G | `.claude/worktrees/lane-g`, `lane-g` | 02 | opus |
| T | `.claude/worktrees/lane-t`, `lane-t` | 03, 04, 05 | opus |

`git worktree add .claude/worktrees/lane-<x> -b lane-<x> $START` for each, and one `general-purpose` subagent per lane,
all three spawned in one message. Lane G runs no Gradle build of its own beyond the hook's, so the three stay within
the two build slots the hooks queue for; a lane that runs `./gradlew` directly does so one build at a time.

## The lane prompt

> You carry out lane `<X>` of Campfire's 79th review in the worktree `<absolute worktree path>` on branch `lane-<x>`.
> Read `documentation/issues/README.md` there, then for each of your plans, in this order: `<plan files>`.
>
> Keep to your lane: scratch files go to `<scratchpad>/lane-<x>/` only, and you run no script from another lane's
> folder; every command starts with `cd <absolute worktree path> &&` or uses `git -C <absolute worktree path>`; after
> every commit `git show --stat HEAD` must show only that plan's files; never `git stash`.
>
> Per plan: read it and the files it names; load the `code-style` skill before the first edit; implement exactly the
> plan, taking its recommended option, finding moved code by the quoted snippet. If the plan is wrong, impossible, or
> its own "drop this plan if" holds, revert the working tree, leave the plan file, note why, and move on: do not
> improvise another fix. Add the tests it asks for, running a test that pins a defect once without the fix to see it
> fail (say so only in your report). Reword the `CLAUDE.md` lines it names without adding words: those files are past
> their budgets. No file, function, or constructor already past its size limit may end a commit longer than it began.
> Verify with the tests of the touched modules (`./gradlew :<module>:desktopTest`) and a compile of every platform the
> change touches (`:app:desktop:compileKotlin`, `:app:android:compileDebugKotlin`,
> `:app:ios:linkDebugFrameworkIosSimulatorArm64`, `:app:web:compileKotlinWasmJs`); plan 02 is checked as its Tests
> section says. `git rm` the plan file in the same commit as its fix. Load the `commit-messages` skill and commit
> with `CAMPFIRE_DEFER_GRADLE=1 git commit -m "<one sentence>"`, then check:
>
> ```
> test "$(git cat-file commit HEAD | sed '1,/^$/d' | wc -l | tr -d ' ')" = "1" || echo "MORE THAN ONE LINE"
> git log -1 --format=%B | grep -qiE 'co-authored|generated with|claude code|anthropic\.com' && echo "ATTRIBUTION"
> ```
>
> and amend on the spot if either prints. Never create another branch, merge, push, bump the version, or dispatch a
> workflow. After the last plan, with nothing uncommitted: `git rebase main` and `.githooks/verify --branch` (never
> piped through `tail` before `&&`: its exit code decides); a failure is fixed in a commit of its own on top.
>
> Report: `NN: <hash> "<message>" — verified: <commands>`, then `Not done: NN — <why>`, then the `verify --branch`
> result.

## Landing

In the order **S, G, T**, as lanes report: list the paths each lane's commits touched
(`git -C <worktree> log --stat --format=%s main..lane-<x>`) and stop on any outside the lane's files in `README.md`;
`git rebase main` in the lane's worktree; if it replayed onto anything new, `.githooks/verify --branch` again; then
`git -C <main checkout> merge --ff-only lane-<x>`.

After lane T, the full build:

```
./gradlew :app:android:assembleDebug :app:ios:linkDebugFrameworkIosSimulatorArm64 :app:web:wasmJsBrowserDistribution :app:desktop:packageDistributionForCurrentOS
```

and, since plans 03 and 04 change code the web tests cover, `./gradlew :libs:chordpro:wasmJsBrowserTest
:libs:abc:implementation:wasmJsBrowserTest`. A break is fixed by one more commit, never by rewriting landed ones. Then
remove each worktree (`git worktree remove -f -f`) and branch (`git branch -d`).

## Finish

`git log --format=%B $START..HEAD | grep -ciE 'co-authored|generated with|claude code|anthropic\.com'` prints 0,
`git log --oneline $START..HEAD` is one line per plan, `git status` is clean, and `git worktree list` and `git branch`
show no lane. With no plan file left, delete this folder and commit it as `Remove the review plans.`; with skipped
plans left, trim `README.md` to them and ask the owner. Update the memory note `79th-review.md`. Do not push.
