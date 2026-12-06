<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Executing the 71st review's plans

Follow the codebase-review skill's section 4. Concretely:

- **Preconditions:** a clean tree with these plans committed; every plan challenged (README); no open decision.
- **Lanes**, each in its own worktree cut from `main` (`git worktree add .claude/worktrees/lane-<x> -b lane-<x> main`):
  S: 04. C: 06, 07, 08. I: 01, 02, 09, 03. One `general-purpose` subagent (Opus) per lane, all spawned at once; lane C
  builds little with Gradle.
- **Per plan:** read it and the files it names, load `code-style`, implement the recommended option, run the tests it
  adds once without the fix (seen failing), verify (`./gradlew <module>:desktopTest` and the compile checks of the
  platforms touched; `python3 -m unittest` in `.github/scripts`), `git rm` the plan in the same commit, one
  one-line commit per plan (`CAMPFIRE_DEFER_GRADLE=1`), then `git rebase main` and `.githooks/verify --branch`.
- **Landing:** S, C, I, each checked for paths outside its files, rebased, verified again if anything new came under
  it, and fast-forwarded. Then the full build, the push, and the CI runs watched: 06 can turn every push red on a false
  failure, so a failure there is fixed in the next commit.
- **Finish:** no plan left → delete this folder (`Remove the review plans.`).
