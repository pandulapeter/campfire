<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Flow tests: step 4, the random walk

Commit: `4abd4bd67`. The angle: `documentation/plans/flow-tests.md` step 4, for the unattended fix-issues run
(`.github/workflows/fix-issues.yml`: Ubuntu, 4 cores, 16 GB, no display, no iOS, one agent, a hard budget, no change
under `.github/workflows/`). Not a review sweep: these plans add a test, and fix only the defects it exposes.

## Headlines

- **01 adds the walk**: `RandomWalkTest` taps, long-presses, types, scrolls, goes back, resizes, changes the language,
  and restarts at random from `campfire.randomWalk.seed`, failing on any exception (the app's own scopes' included,
  which the harness only prints today) or on a screen with nothing to press, with the seed, the step, the command that
  replays it, and the last 30 actions. A push runs about 15 seconds of it from a fixed seed.
- **02 makes it nightly**: the build script sees tests.yml's `schedule` event and walks about nine minutes from a
  random seed it logs before the tests start. No workflow change. It also marks step 4 done.
- The walk stays in the JVM: four repositories that reach the network are faked for it (`offlineFakes`), and the few
  controls that leave the JVM or fail only because it is headless are never pressed, in every language.

## Fixed during the review

None.

## Challenge

Both plans were checked against `4abd4bd67` on 2026-12-06, without Gradle (section 1, step 7 of the codebase-review
skill): every path, helper, string key, and repository signature they name exists as they say; the build script,
`gradle.properties`, tests.yml's events (`workflow_call` from a `release`, the dispatch, a push, the schedule), the hook's
`ui_test_args`, and the time estimates (the UI tests' reports add up to about six minutes) hold. Both were **amended**:

- 01: a `viewModelScope` crash is collected by kotlinx-coroutines-test's `runTest` and fails the test only at its end,
  never reaching a default handler, so the test now attaches the trail there and the recorder's own test asserts both
  paths; `waitForIdle` is unbounded in this harness, so a watchdog names a stuck step on standard error, which the test
  task now shows; each step settles on the import and re-picks a vanished target, so a slower runner cannot fail it by
  timing; taps stay above the keyboard; the locale, the time zone, and the random picks are pinned; an attachment (named by
  its file, not a string) is avoided by the picked file's name, and the text selection menu is probed with the clipboard.
- 02: the heap note points at the repository scopes no restart cancels, the configuration cache's kept seed is noted, and
  a stuck nightly step is named by 01's watchdog.

Nothing was dropped.

## Index

| # | Title | Severity | Budget | Lane |
|---|-------|----------|--------|------|
| 01 | [Add a random walk UI test from a fixed seed](01-add-a-random-walk-ui-test-from-a-fixed-seed.md) | medium | ~15 s a push | A |
| 02 | [Run the random walk nightly from a fresh seed](02-run-the-random-walk-nightly-from-a-fresh-seed.md) | medium | ~9 min a night | A |

## Lanes

| Lane | Area | Plans | Files owned |
|------|------|-------|-------------|
| A | `tools/screenshots` UI tests | 01, 02 | `tools/screenshots/**`, `gradle.properties`, `documentation/plans/flow-tests.md`, the app code a defect needs |

**Merge order**: numeric. 01 is worth having alone (a walk on every push, replayable by hand); 02 needs it. A run cut
short after 01 keeps the walk, with the nightly configuration and the plan's status left for the next run.

Shared files: `tools/screenshots/build.gradle.kts` and `gradle.properties` (01 adds the seed and steps, 02 the nightly
switch), and `tools/screenshots/CLAUDE.md` (both; past its word budget, so each edit replaces words rather than adds).

## Decisions

Each has its recommended default, which the unattended run takes; the owner may overturn any afterwards.

1. **Where the nightly choice lives**: the build script reads `GITHUB_EVENT_NAME` and picks the steps, the seed, and
   the task's timeout. Recommended over the test reading it, since the seed is then logged before any test runs (a walk
   killed by the timeout still names it) and the choice is a task input.
2. **Both runners walk nightly**: the Ubuntu `test` job and `test-macos`, each from its own seed, as both run the UI
   tests already. Recommended: two walks a night, over two file systems, for runner time a public repository does not
   pay for. Restricting it to Linux would be `System.getenv("RUNNER_OS")` in the same build script line.
3. **The library walked**: the demo songs, four test songs (ABC, Hebrew, tabs and grids, a bridge), and the dated
   setlist, not a first run. Recommended: a first run plants the demo through the import in the background, which makes
   a seed's path depend on timing. The onboarding is the first-launch flow's (`FirstLaunchFlowTest`).
4. **One picked file**: the file picker hands over one ChordPro file, so the walk imports and attaches; opening the
   attachment is avoided. Recommended over picking nothing, since imports are where the review's bugs were.
5. **`offlineFakes` for the walk only**, not added to `testFakes`. Recommended: `runAppTest`'s KDoc lets a test open a
   lookup for real, and widening every test's fakes is a change of its own.
6. **The push walk's length**: about 15 seconds on the runner, beside about six minutes of UI tests. Recommended: long
   enough to keep the walker working, short enough to be nearly free.

## Checked and found solid

- `CampfireAppHost.Content` passes `urlOpener = {}`, so every link in Settings, the dialogs, and the stores opens nothing.
- The test file picker cannot share or email (`canShare`, `canEmailFiles` false) and has no photo library unless
  `pickedPhotos` is given; sync, the metronome, and the tuner (the only audio output) are `Fakes.kt`'s;
  `DesktopConnectivityMonitor` is an empty flow; `SyncProviders` is empty where `campfire.dropbox.appKey` is (CI).
- `tests.yml` runs on a nightly `schedule` and its UI test steps call `:tools:screenshots:test`; a release reaches it
  through `workflow_call` with its caller's event, and fix-issues through a dispatch, so neither gets the long walk.
- An exception in composition or in a `LaunchedEffect` fails a UI test already (the composition runs on the test's
  dispatcher). One in `viewModelScope` (Swing's main thread) fails it too, but only when the test ends: kotlinx-coroutines-test's
  `runTest`, which `SkikoComposeUiTest.runTest` runs in, collects it (plan 01's test attaches the trail there). One in
  `ApplicationScope` or a repository's or sync's scope is handled and only printed, which plan 01's `CrashRecorder` catches.
- No UI test's output holds "exception nothing caught" or writes to standard error today (the 92 classes' reports of
  run 47495206411), so the recorder and the console's standard error start from silence.

## Known limits

- **The nightly schedule fires late**: its first run since the cron re-landed (`82a5365ec`, 2026-12-04) started at
  12:16 UTC on 2026-12-05, nine hours after `23 3 * * *` (run 47518758136; its Ubuntu `test` job took 20 minutes and
  `test-macos` 23, with the build cache off). A late night still walks; if GitHub drops it, plan 02's walk never runs.
- A seed replays exactly only where nothing depends on the IO threads' timing; plan 01 checks the push seed twice, and
  a nightly seed may wander on replay, which the trail of the last 30 actions makes up for.
- The walk asserts crashes and dead ends, never data: a lost write is still the flows' to catch.
- The wall clock is not pinned: a date picker opens on the current month, so the push seed's path may change from one
  month to the next (it can then fail only on a real defect).
- Never covered by it: the clipboard, the system's settings, attachments opened with another app, and a song scrolling
  by itself (never idle in a test with a clock that advances by itself; `AutoScrollTest` drives it).
