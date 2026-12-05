<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Execution: flow tests, steps 1 and 2

Written for the unattended `fix-issues.yml` run, which works alone in its checkout; its prompt's overrides hold over
this brief and over the codebase-review skill.

- **Preconditions**: none open. Every plan is `tests` work in `tools/screenshots` (the desktop JVM, headless): nothing
  needs iOS, a device, a network, or a change under `.github/workflows/`.
- **Order**: numeric, 01 to 06, one lane. 01 adds the `restart()` every other plan calls: if 01 cannot land, stop
  there. Each later plan stands alone on 01, so a run cut short keeps every plan that landed.
- **Per plan**: read only the plan and the files it names; load `code-style` before the first edit and
  `commit-messages` before the first commit. One commit per plan, its plan file `git rm`'d in that commit. A flow that
  exposes a real defect in the app gets the defect fixed first, in a commit of its own with a unit test where one can
  show it; a defect whose fix is not small stops that plan (revert, leave its file, say why in the report). No
  `@Ignore`, no retry, no fixed wait (`Thread.sleep`, `delay`, `mainClock.advanceTimeBy` as a wait): wait for what the
  screen shows or what lands on disk (`waitUntil`, `waitForLibrary`). Before every `restart()`, wait on disk for what
  the step before wrote: the restart settles only the debounced writes, the draft, and an import (plan 01).
- **Verification**, per plan:

  ```
  ./gradlew :tools:screenshots:test --tests '<the plan's test classes>'   # while iterating
  ./gradlew :tools:screenshots:test                                       # before the commit: the whole UI suite
  ./gradlew desktopTest                                                   # too, when the plan fixed app code
  ```

  and the time the plan's flows take: the `time` attribute of each
  `tools/screenshots/build/test-results/test/TEST-<test class>.xml`, against the plan's budget. A flow over its budget
  is trimmed (fewer steps of the same kind, one restart instead of two) before it lands; the ten flows together get
  about five minutes on this runner.
- **Finish**: after the last plan, `./gradlew desktopTest :tools:screenshots:test`. Plan 06 updates
  `documentation/plans/flow-tests.md` and `tools/screenshots/CLAUDE.md`; if it is skipped, leave both as they are.
