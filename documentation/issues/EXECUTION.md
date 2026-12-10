<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Executing the 78th review plans

Preconditions: the plans committed, every plan challenged, the one decision (01) answered. One worktree
`.claude/worktrees/lane-78` (branch `lane-78`) cut from main; the lanes run in it one after another in the README's
order D (01), C (06, 07, 09), B (08), I (04), T (03); lane U (02, 05) starts only after the editor-grooves branch is on
main, rebased first. Per plan: read it and the files it names, load `code-style`, implement the recommended option
exactly (a plan whose premise fails is reverted and left, with why), add its tests, update its CLAUDE.md lines and
strings, verify with the module's `desktopTest` and a compile of every platform touched, `git rm` the plan file in
the same commit, load `commit-messages`, and commit one sentence with `CAMPFIRE_DEFER_GRADLE=1`. After each lane:
`git rebase main`, `.githooks/verify --branch`, and the parent lands it with `merge --ff-only`. Never push.
