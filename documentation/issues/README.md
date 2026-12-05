<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Flow tests: steps 1 and 2

Reviewed commit: `14c950ac4`. The angle: `documentation/plans/flow-tests.md` steps 1 and 2, for the unattended
fix-issues run (`.github/workflows/fix-issues.yml`: Ubuntu, 4 cores, 16 GB, no display, no iOS, one agent, a hard
budget). Not a review sweep: these plans add tests, and fix only the defects the tests expose.

## Headlines

- **01 lets a UI test restart the app** on the same data directory, with a new Koin graph and a new view model, and
  makes the onboarding test start the app twice for real. Every later plan depends on it.
- **02 to 06 add the ten flows** of step 2, two each, the most valuable first, each restarting in the middle. Plan 06
  also marks steps 1 and 2 done in the plan and updates `tools/screenshots/CLAUDE.md`.
- The flows share about five minutes of CI time; each plan states its share and measures it from
  `tools/screenshots/build/test-results/test/TEST-<class>.xml`.

## Fixed during the review

None.

## Challenge

Ran on 2026-12-05: every claim checked against `14c950ac4`, and the restart's threading and lifecycle traced. All six
plans **amended**, none dropped; each says what changed under its header. The most costly errors found:

- **01**: the host split is prescribed as two `inline` functions (`Benchmark.kt` calls `withCampfireApp` with a
  suspending block); `restart()` waits for idle before the settle, or the draft is stale; the writes the settle does
  not await (any tap's `NonCancellable` write, the old graph's picture prune) are named, with the rule that a flow
  waits for them on disk before restarting.
- **02**: the onboarding loop would stop a page early (the pager builds the next page ahead); the demo song's list
  title carries its subtitle.
- **03**: a staging check that could never fail is dropped; the shelf's tidying after a restart is asynchronous.
- **04**: with no setlist the screen has no New menu (its empty state has the buttons); a new setlist's file has no
  `songs` key; an import is always reviewed.
- **05**: opening Settings drops the screen it came from, Back from Features goes to General first, and the tools
  are their own items once few screens are on; the Song page's switch is `settings_show_chords`, stored inverted.
- **06**: the Hebrew songs' titles are Latin, so the Hebrew typed is the editor's line.

A short snackbar (`song_editor_draft_restored`, 4 s) may expire while the restart waits for the app, as `waitUntil`
advances the test clock a frame per spin: the flows wait for it at once and treat it as secondary to the text it
announces.

## Index

| # | Title | Flows | Severity | Budget | Lane |
|---|-------|-------|----------|--------|------|
| 01 | [Restart the app inside UI tests](01-restart-the-app-inside-ui-tests.md) | (step 1) | high | < 10 s | A |
| 02 | [First launch and a song's life](02-flow-tests-first-launch-and-a-song-s-life.md) | 1 first launch finished, 2 song written to deleted | high | ~60 s | A |
| 03 | [Imports and pictures](03-flow-tests-imports-and-pictures.md) | 4 import with a second file, 3 pictures | high | ~55 s | A |
| 04 | [A setlist and a transposed song](04-flow-tests-a-setlist-and-a-transposed-song.md) | 5 setlist, 6 transposition with tab and capo | medium | ~60 s | A |
| 05 | [Features off and the keyboard up](05-flow-tests-features-switched-off-and-the-keyboard-up.md) | 7 Features switches, 8 keyboard up | medium | ~65 s | A |
| 06 | [Hebrew and the largest text size](06-flow-tests-in-hebrew-and-at-the-largest-text-size.md) | 9 Hebrew, 10 text size 2×; docs | medium | ~50 s | A |

Total: about 5 minutes.

## Lanes

| Lane | Area | Plans | Files owned |
|------|------|-------|-------------|
| A | `tools/screenshots` UI tests | 01 to 06, numeric | `tools/screenshots/**`, `documentation/plans/flow-tests.md`, the app code a flow's defect needs |

**Merge order**: numeric. 01 is the foundation; then the flows by value, so a run cut short by its budget keeps the
most useful ones. A first run of about $40 is expected to land 01 to 03 (the workflow's default budget is $20: pass more); the second
run takes the rest.

Shared files: `AppTest.kt` / `AppTestScope.kt` (01, 04), `AppTestNavigation.kt` (any plan, for a helper two flows
share), `KeyboardUpFlowTest.kt` (05, 06), and `tools/screenshots/CLAUDE.md` (01, 04, 06; past its word budget, so each
edit replaces words rather than adds them).

## Decisions

None open. Settled in the plans, each with its reason there:

- A restart writes what was waiting through `settleSynchronizationBeforeExit` (awaitable), not the lifecycle's
  ON_PAUSE (whose writes cannot be awaited and would race the next start), and hands over no saved state, as iOS and
  an Android task swiped away come back.
- Each flow sits in the package of the screen it mostly drives, named `*FlowTest`, so the pre-commit hook runs it when
  that screen changes.
- A flow that exposes a real defect fixes it first, in its own commit; a defect whose fix is not small stops its plan.

## Checked and found solid

- Koin's Compose `currentKoinScope()` resets to a new graph once the old root scope is closed (koin-compose 4.2.2,
  `KoinApplication.kt`), so a new graph in the same composition host works, as the existing tests' many starts per JVM
  show.
- Nothing in the harness holds a file lock (the desktop's `SingleInstance.kt` is `:app:desktop`'s, not used here), and
  nothing in the app watches the library folder, so the old graph only acts on what it was already doing.
- JVM file writes are a temporary file moved over the target, so a late write is never torn, only late.
- The import staging is named by a random session per `ImportStaging` instance, so the new graph's clearing at its
  start never takes a file the new start stages.
- The editor leaving composition keeps the draft (`EditorSession.onEditorClosed` checks the back stack), so hiding the
  app before the stop loses nothing.

## Known limits

- The internal `RepositoryEnvironment` and `SyncEnvironment` scopes outlive a restart (as they already outlive each
  test), and so does any `NonCancellable` write a tap started. A flow therefore waits on disk for what a step wrote
  before restarting (plan 01's rule); a late write is the test's race, not the app's defect, unless the flow did wait.
- The UI suite (276 tests) took about six minutes on `tests.yml`'s Ubuntu runner (run 47437772492); the flows' five
  minutes nearly double it. The budgets are estimates; each plan measures its own.
- Steps 3 and 4 (the real platforms, the random walk) need devices, iOS, or workflow changes, and are not in this run.
