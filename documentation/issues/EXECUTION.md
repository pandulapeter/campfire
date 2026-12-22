<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# Carrying out the 90th review's plans

The brief for the orchestrating agent. The rules are section 4 of `.claude/skills/codebase-review/SKILL.md`, the plans,
lanes, and decisions in [README.md](README.md).

## Preconditions

Stop and say so if any fails: `git status` is clean; every decision in the README has an answer; `./gradlew desktopTest`
passes. Then `START=$(git rev-parse HEAD)`. **03, 08, and 09 have to land before the release that first ships preferences
sync and MusicXML import.**

## Lanes

From the main checkout, for each of a, b, c, d: `git worktree add .claude/worktrees/lane-<x> -b lane-<x> $START`. Then one
`general-purpose` subagent on `opus` per lane, all in one message, each with this prompt, its placeholders filled in:

> Carry out plans <plans, in order> of `documentation/issues/` in the worktree <absolute path>, branch `lane-<x>`. Read
> `documentation/issues/README.md` (your lane's files, the decisions) and section 4 of the `codebase-review` skill, "Per
> plan", and follow it exactly. Load `code-style` before the first edit and `commit-messages` before the first commit.
> Start every command with `cd <absolute path> &&`. Keep scratch files in <scratchpad>/lane-<x>/ and run nothing from
> another lane's. Never `git stash`, push, merge, or touch a file of another lane. Take each plan's recommended option and
> the README's decisions; where a plan is wrong or impossible, revert, leave its file, and report why. See every new test
> fail without its fix. One commit a plan, its plan file removed in it (`CAMPFIRE_DEFER_GRADLE=1 git commit -m "…"`, one
> sentence, no trailer). At most one Gradle build of yours at a time. After the last plan: `git rebase main`, then
> `.githooks/verify --branch`. Report each plan's hash, message, and the commands that verified it, and what was not done.

Four lanes share two build slots, and a direct `./gradlew` does not queue: have A and B start building first, and C and D
write their changes and tests meanwhile.

## Verification

- A: `:presentation:state:desktopTest`, `:presentation:music:desktopTest`, `:presentation:feature-editor:desktopTest`, and
  the followed links' and the editor's UI tests (`:tools:screenshots:test --tests …`).
- B: `:data:sync:implementation:desktopTest`.
- C: `:data:repository:implementation:desktopTest`, `:domain:implementation:desktopTest`,
  `:data:source:local:implementation:desktopTest`, `:data:sync:implementation:desktopTest`.
- D: `:libs:chordpro:desktopTest`, `:data:formats:desktopTest`, `:data:source:local:implementation:desktopTest`,
  `:domain:implementation:desktopTest`, and the import review's UI tests.
- Every lane once at its end: `:app:android:compileDebugKotlin :app:ios:linkDebugFrameworkIosSimulatorArm64
  :app:web:compileKotlinWasmJs` in one call.

## Landing and finish

In the order B, C, D, A, as section 4's "Landing" says: check the paths each lane touched, rebase, verify again where it
replayed onto anything new, `merge --ff-only`. After the last, the full build of the skill's repository section. Remove
the worktrees and branches. With no plan file left, delete this folder (`Remove the review plans.`); else trim the README
to those left. Update the memory note `90th-review.md`. **Do not push.**
