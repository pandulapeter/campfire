<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Run the random walk nightly from a fresh seed for about nine minutes, and mark step 4 of the flow tests done

**Challenged:** amended — the heap note names the likely leak (each start's repository scope outlives
`CampfireAppHost.stop()`), the check of the nightly configuration says that the configuration cache keeps a seed for a
second local run, and a stuck nightly step is named by plan 01's watchdog in the console rather than lost to the timeout.

**Kind:** tests  ·  **Severity:** medium  ·  **Platforms:** all (the desktop JVM runs the UI tests)
**Files:** `tools/screenshots/build.gradle.kts`, `gradle.properties`, `documentation/plans/flow-tests.md`,
`tools/screenshots/CLAUDE.md`, the walker (`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/screenshots/RandomWalk.kt`,
`WalkTargets.kt`) only where a long walk shows the harness wrong, and the app code a defect needs

Needs plan 01 (`RandomWalkTest`, `campfire.randomWalk.seed` and `campfire.randomWalk.steps` passed as system
properties in `tasks.test`). If plan 01 did not land, skip this plan.

## Problem

Plan 01's walk is a few seconds from one seed: it keeps that one path working, and finds nothing new. The review's
walk found its value in length (11,800 steps) and in new paths. Step 4 of `documentation/plans/flow-tests.md` asks for a
long walk every night from a seed of its own, printed so that a failure can be replayed and turned into a flow.

## Fix

**No workflow change**: the fix-issues run cannot push one, and none is needed. `.github/workflows/tests.yml` already
runs every night (`schedule: - cron: '23 3 * * *'`), its jobs `test` (Ubuntu) and `test-macos` both run
`:tools:screenshots:test`, and GitHub sets `GITHUB_EVENT_NAME=schedule` in every step's environment. A release's run
(`workflow_call` from `publish-all.yml`) carries its caller's event, and the fix-issues run's dispatch carries
`workflow_dispatch`: both keep the short walk, so a release is never held up by a seed nobody chose. Decide it in one
place, the build script, which reads the variable itself rather than relying on the test JVM inheriting it, and makes
the choice a task input.

1. In `tasks.test { }` of `tools/screenshots/build.gradle.kts`, replace plan 01's two `val`s with:

   ```kotlin
   // tests.yml's nightly run walks far, from a seed of its own: a push walks the fixed seed's few seconds, which can never
   // fail for a path nobody changed. The nightly seed is named in the log before the tests start.
   val isNightly = providers.environmentVariable("GITHUB_EVENT_NAME").orNull == "schedule"
   val walkSeed = if (isNightly) Random.nextInt(1, Int.MAX_VALUE).toString() else project.property("campfire.randomWalk.seed").toString()
   val walkSteps = project.property(if (isNightly) "campfire.randomWalk.nightlySteps" else "campfire.randomWalk.steps").toString()
   ```

   (`kotlin.random.Random`; plan 01's `systemProperty` lines and `doFirst` stay, and now log the nightly seed.) Raise
   the task's bound on a nightly run only: `timeout = Duration.ofMinutes(if (isNightly) 30 else 20)`, keeping the
   existing comment's reason. The environment variable is a configuration cache input, so a local run never reuses a
   nightly configuration.
2. `gradle.properties`, the Random walk section of plan 01: add `campfire.randomWalk.nightlySteps=<measured>` and say in
   its comment that tests.yml's nightly run takes that many from a random seed, which its log names ("The random walk
   starts from seed …"), and that `-Pcampfire.randomWalk.seed=<seed> -Pcampfire.randomWalk.steps=<nightlySteps>`
   replays it.
3. **Size it**: from plan 01's time per step (its report; else run 500 steps and read the `time` of
   `TEST-com.pandulapeter.campfire.presentation.ui.RandomWalkTest.xml`), set `nightlySteps` so the walk takes **about
   nine minutes** on this runner, rounded down to a multiple of 100. tests.yml's Ubuntu `test` job ran its unit and UI
   test step in about 14 minutes on a run that read no cached UI results (run 47495206411, 2026-12-05; the
   `:tools:screenshots:test` task about six of them), and the macOS job about 8 to 18 minutes, so this adds about nine
   minutes to each and stays inside the 30-minute bound.
4. **Check it**: run the nightly configuration as tests.yml's nightly would, once at full length:

   ```
   GITHUB_EVENT_NAME=schedule ./gradlew :tools:screenshots:test --tests 'com.pandulapeter.campfire.presentation.ui.RandomWalkTest' --rerun
   ```

   Its log must name a seed other than `campfire.randomWalk.seed`; its time must be under ten minutes. Then two shorter
   walks of 1,000 steps from other seeds (`-Pcampfire.randomWalk.seed=<any> -Pcampfire.randomWalk.steps=1000`). Note
   the test JVM's heap (Gradle's default for a test task is 512 MB): if a long walk runs out of memory, a restart
   leaks. The first suspect: `CampfireAppHost.stop()` cancels only `ApplicationScope` and stops Koin, while the
   repositories' scopes (`RepositoryEnvironment`, `SupervisorJob() + Dispatchers.Default`, data/repository's
   `Module.kt`) and sync's are never cancelled, so every start's repositories and their caches may stay reachable from
   their jobs. Fixing that is in the harness (cancel the old graph's `RepositoryEnvironment` context in `stop()`) if it
   is small; else set `maxHeapSize` on the nightly run only and name the leak in the report. A run of this configuration
   again on the same machine reuses the stored configuration, and with it the seed drawn at configuration time; that is
   harmless (each CI run has a fresh checkout and no stored configuration), and `--no-configuration-cache` draws anew.
5. `documentation/plans/flow-tests.md`: the Status line says steps 1, 2, and 4 are done (`RandomWalkTest`, short on
   every push and long from a fresh seed every night) and step 3 still to do, keeping its sentence on the goal. In step
   4's text, say how a nightly seed is replayed (the two properties) and that the walk presses nothing that leaves the
   JVM. Leave Why, step 3, and Rules as they are.
6. `tools/screenshots/CLAUDE.md`: amend plan 01's random walk line to say a nightly run walks
   `campfire.randomWalk.nightlySteps` from a seed the log names, without the word count growing (count it as plan 01
   says; replace words rather than add). Then `python3 .github/scripts/check_doc_names.py tools/screenshots/CLAUDE.md`.
7. `documentation/ROADMAP.md`'s "**Automated tests of whole flows**" entry stays (step 3 remains); change it only if a
   word of it is now untrue.

## Tests

The nightly configuration itself is the test (step 4 above); there is no unit test of a build script's choice. Before
the commit, the whole `./gradlew :tools:screenshots:test` (without `GITHUB_EVENT_NAME`, which must keep the short walk:
check the log line names `campfire.randomWalk.seed`), and `./gradlew desktopTest` if app code changed.

**A long walk that fails on a real app defect**: fix it first, in its own commit with a unit test where one can show it,
if it is small. If not, land this plan anyway (the nightly walk exists to find such defects) and name the seed, the
steps, and the trail in the report as a defect left for the owner: the first nightly runs will fail on it until it is
fixed, which is the point. A failure the harness causes (a target that vanished, a control that leaves the JVM and was
not avoided, or a screen that never idles, which plan 01's watchdog names in the console) is fixed in the walker in
this plan's commit. Never `@Ignore`, never a retry.
