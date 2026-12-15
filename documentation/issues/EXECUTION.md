<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Executing the 81st review's plans

The brief for the orchestrating agent, started with "Follow `documentation/issues/EXECUTION.md`." Load the
`codebase-review` skill (its section 4 is the procedure this restates), `commit-messages`, and `code-style` first.

## Preconditions

Stop and tell the owner if one fails: `git status` is clean and this folder is committed; every plan carries its
challenge (the README's "The challenge"); plan 07's decision in the README has an answer (lane W is skipped while it has
none, or dropped if the answer is to leave it); `./gradlew desktopTest` passes. Then `START=$(git rev-parse HEAD)`.

## Lanes

| Lane | Plans, in order | Worktree and branch |
|---|---|---|
| W | 07 | `.claude/worktrees/lane-w`, `lane-w` |
| I | 01 → 08 → 06 | `.claude/worktrees/lane-i`, `lane-i` |
| V | 05 → 02 → 03 → 04 | `.claude/worktrees/lane-v`, `lane-v` |

`git worktree add .claude/worktrees/lane-<x> -b lane-<x> $START` for each. All three are cut from `START`: none builds on
another. Spawn one `general-purpose` subagent per lane on `opus`, in one message; at most two Gradle builds run at once
(the hooks and `.githooks/verify` queue by themselves, a direct `./gradlew` does not), so start lane W's agent with the
others only because its checks are Node's, and let I and V hold the two slots.

## The lane prompt

Fill in `<x>`, the plans, and `<worktree>` (the absolute path):

> You execute lane `<x>` of Campfire's 81st review: the plans `<NN, NN, …>` in `documentation/issues/`, in that order,
> in the worktree `<worktree>` on the branch `lane-<x>`. Load the `code-style` skill before the first edit and
> `commit-messages` before the first commit; read the nearest `CLAUDE.md` of every directory you change.
>
> Keep to your lane: every command starts with `cd <worktree> &&` or uses `git -C <worktree>`; scratch files go to
> `/private/tmp/claude-501/s/950573494441/scratchpad/lane-<x>/` only (or the session's own scratchpad under the same
> name) and you run no script from another lane's folder; never `git stash`; never create another branch, merge, push,
> bump the version, or dispatch a workflow.
>
> Per plan: (1) read the plan and the files it names; (2) implement exactly the plan, its recommended option, finding
> moved code by the quoted snippet; if the plan is wrong, impossible, or its own "drop this plan if" holds, do not
> improvise another fix: revert the working tree, leave the plan file, note why, and go on; (3) add the tests it asks
> for, running each defect's test once without the fix to see it fail (say so only in your report), and update the
> `CLAUDE.md` lines and strings it names; no file, function, or constructor past its size limit ends longer than it
> began unless the plan says so; (4) verify: the touched modules' `desktopTest`, `:app:desktop:compileKotlin` for
> `:presentation` code, `:app:android:compileDebugKotlin`, `:app:ios:linkDebugFrameworkIosSimulatorArm64`, or
> `:app:web:compileKotlinWasmJs` for a platform source set touched, `node --test app/web/tests/offline.test.cjs` for the
> web loader, `:tools:screenshots:test --tests '<class>'` for a UI test added; (5) `git rm` the plan file in the same
> commit as its fix; (6) commit with one `-m` sentence, one fix one commit, as
> `CAMPFIRE_DEFER_GRADLE=1 git commit -m "…"`, then check it:
>
> ```
> test "$(git cat-file commit HEAD | sed '1,/^$/d' | wc -l | tr -d ' ')" = "1" || echo "MORE THAN ONE LINE"
> git log -1 --format=%B | grep -qiE 'co-authored|generated with|claude code|anthropic\.com' && echo "ATTRIBUTION"
> git show --stat HEAD
> ```
>
> and amend on the spot if either line prints or the commit touched a file outside the plan's. A rough edge a test
> turns up on the way is fixed in a commit of its own and mentioned.
>
> After the last plan, with nothing uncommitted: `git rebase main` and `.githooks/verify --branch`; a failure is fixed
> in a commit of its own on top. Report: `NN: <hash> "<message>" — verified: <commands>`, then
> `Not done: NN — <why>`, then the `verify --branch` result. Name a check only a device or a person can make only
> where a mistake would lose data, crash, or fail a store review.

## Landing

In the order **W, I, V**, as lanes report: list what each commit touched
(`git -C <worktree> log --stat --format=%s main..lane-<x>`) and stop on a path outside the lane's files (the README's
Lanes table); in the lane's worktree `git rebase main`, resolving a `CLAUDE.md` conflict sentence by sentence with both
sides kept; if the rebase replayed onto anything new, `.githooks/verify --branch` again; then
`git -C /Users/pandulapeter/Projects/Campfire merge --ff-only lane-<x>`. After the last lane, the full build, the web
link alone if the combined one runs out of memory:

```
./gradlew :app:android:assembleDebug :app:ios:linkDebugFrameworkIosSimulatorArm64 :app:desktop:packageDistributionForCurrentOS
./gradlew :app:web:wasmJsBrowserDistribution
```

A break is fixed by one more commit, never by rewriting landed ones. Then `git worktree remove` each lane's worktree
and `git branch -d` its branch.

## Finish

Plan files still present are the skipped ones: leave them, with the README trimmed to them, and tell the owner why.
`git log --format=%B $START..HEAD | grep -ciE 'co-authored|generated with|claude code|anthropic\.com'` prints 0,
`git log --oneline $START..HEAD` is one line per plan (plus any fix on top), `git status` is clean, and
`git worktree list` and `git branch` show no lane. When only `README.md` and `EXECUTION.md` are left, delete the folder
and commit it as `Remove the review plans.` Update the sweep's memory note (`81st-review.md`). Do not push.
