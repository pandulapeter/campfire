<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Execution: flow tests, step 4

Written for the unattended `fix-issues.yml` run, which works alone in its checkout; its prompt's overrides hold over
this brief and over the codebase-review skill.

- **Preconditions**: none open; the README's decisions take their recommended defaults. Both plans are `tests` work in
  `tools/screenshots` (the desktop JVM, headless) and the build's properties: nothing needs iOS, a device, a network, or
  a change under `.github/workflows/`.
- **Order**: 01, then 02, one lane. 02 needs 01's walk: if 01 cannot land, stop there.
- **Per plan**: read only the plan and the files it names; load `code-style` before the first edit and
  `commit-messages` before the first commit. One commit per plan, its plan file `git rm`'d in that commit. A defect the
  walk exposes in the app is fixed first, in a commit of its own with a unit test where one can show it, if the fix is
  small; otherwise the plan says how to land around it and the report names the seed. No `@Ignore`, no retry, no fixed
  wait (`Thread.sleep`, `delay`, `mainClock.advanceTimeBy` as a wait): wait for what the screen shows, bounded.
- **Verification**, per plan:

  ```
  ./gradlew :tools:screenshots:test --tests 'com.pandulapeter.campfire.presentation.ui.RandomWalkTest'   # while iterating
  ./gradlew :tools:screenshots:test                                                                       # before the commit
  ./gradlew desktopTest                                                                                   # too, when app code changed
  ```

  and the walk's time: the `time` attribute of
  `tools/screenshots/build/test-results/test/TEST-com.pandulapeter.campfire.presentation.ui.RandomWalkTest.xml`, about
  15 seconds on a push (01) and about nine minutes with `GITHUB_EVENT_NAME=schedule` (02). Gradle waits are long in
  02; run one build at a time.
- **Finish**: after the last plan, `./gradlew desktopTest :tools:screenshots:test`. The report gives the push walk's
  steps and seconds, the nightly steps and minutes, and every seed that failed with why.
