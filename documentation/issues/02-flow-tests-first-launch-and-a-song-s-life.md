<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Add flow tests of the first launch finished and of a song written, edited, renamed, and deleted, each restarted

**Challenged:** amended — the onboarding's FEATURES page is reached by three Nexts (the pager builds the next page
ahead, so waiting for its title stops a page early), the preferences are read with `preferencesOrNull()` while they
may not exist, the demo song is matched by substring (its list title carries its subtitle), the Metronome tab's
absence is checked after a neighbour's presence, the restored-draft snackbar is waited for at once and is secondary
to the editor's text, and the draft is said to go at Save, not at Close.

**Kind:** tests  ·  **Severity:** high  ·  **Platforms:** all (the desktop JVM runs the UI tests)
**Files:** `tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/firstRun/FirstLaunchFlowTest.kt` (new),
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/SongLifeFlowTest.kt` (new),
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/screenshots/AppTestNavigation.kt` (only for a helper two
flows share), and the app code a flow proves wrong (see the last section)

Flows 1 and 2 of step 2 of `documentation/plans/flow-tests.md`: the startup and the songs are what every user meets
first. Needs plan 01's `AppTestScope.restart()` (the app closed and started again on the same data directory, with what
was waiting written first, through `settleSynchronizationBeforeExit`, the editor's draft included). Read
`tools/screenshots/CLAUDE.md`'s "UI tests" section and plan 01's KDoc of `restart()` first; read `viewModel` again after
a restart, never a copy. Put each flow in the package of the screen it mostly drives, so the pre-commit hook runs it
when that screen changes (`ui_test_args` in `.githooks/lib.sh`).

## Goal

Two tests, each one user's session with a restart in the middle, asserting only what the user sees (texts read with
`string(Res.string.…)`) and what is on disk (`songFileNames()`, `storedPreferences()`, files under `library` /
`dataDirectory`).

## Flow 1: the first launch, finished (`FirstLaunchFlowTest.kt`, `ui/firstRun`)

Plan 01 already covers the onboarding skipped and restarted (`FirstRunTest`); this one finishes it with answers and
checks they hold. Crib `FirstRunTest.kt`'s private helpers (`isOnboardingPending()`, `preferencesOrNull()`,
`libraryFiles()`, `DEMO_LIBRARY`, `HOUSE_TITLE`, `HOME_TITLE`, `SONGS_TIMEOUT_MILLIS`); if both files need them, move
them to an `internal` file `FirstRunTestSupport.kt` in that package rather than copying.

The onboarding's pages (`OnboardingStep` in `presentation/state/…/ui/navigation/OnboardingStep.kt`): WELCOME
(`onboarding_welcome_title`, its Skip `onboarding_skip`), LOOK (`onboarding_look_title`), INSTRUMENT
(`onboarding_instrument_title`), FEATURES (`onboarding_features_title`: cards `metronome`, `tuner`, `scales`,
`settings_chords` toggled by a tap), NOTATION (only while chords are on), and SYNC (only while a provider is offered;
the default fake shows a connected account). Do not count pages: `openOnboardingLastPage()` (`AppTestNavigation.kt`)
taps `onboarding_next` until `onboarding_start_playing` shows. Every answer is written as it is tapped
(`PreferencesController.changeUserPreferences`), with no draft.

1. `runAppTest(isFirstRun = true)`; `waitForLibrary { libraryFiles() == DEMO_LIBRARY }`.
2. Tap `onboarding_next` exactly three times (WELCOME, LOOK, and INSTRUMENT always show, `OnboardingStep.kt`), to the
   FEATURES page. Do not loop until `onboarding_features_title` exists: the pager builds one page ahead
   (`beyondViewportPageCount = 1`, `OnboardingScreen.kt`), so it exists already on INSTRUMENT, off screen. Tap the
   `metronome` card off (the cards are chords, scales, metronome, tuner, each `selectable` with `Role.Checkbox`), and
   `waitForLibrary { preferencesOrNull()?.get("isMetronomeEnabled")?.jsonPrimitive?.boolean == false }`
   (`storedPreferences()` throws while the file is missing, and a throw inside `waitUntil` fails rather than retries).
3. `restart()` before finishing: the onboarding opens again at the welcome page (`onboarding_welcome_title`), the
   answer kept (the next steps show it).
4. `openOnboardingLastPage()`, tap `onboarding_start_playing`, `waitForIdle()` (finishing plays a short zoom), and
   `waitForLibrary { isOnboardingPending() == false }`. The songs list shows `HOUSE_TITLE` (wait as `FirstRunTest`
   does).
5. Delete the demo song `HOME_ON_THE_RANGE` through the UI as flow 2 does (Song actions → Delete song → Delete). The
   list shows it as "Home on the Range (My Western Home)" (its `{subtitle:}`), so open it with `hasText(HOME_TITLE,
   substring = true) and hasClickAction()` (`openSong()` opens only House of the Rising Sun), and
   `waitForLibrary { "songs/$HOME_ON_THE_RANGE" !in libraryFiles() }`.
6. `restart()`: no onboarding (`onboarding_welcome_title` absent), no What's new (`whats_new_title` with
   `System.getProperty("campfire.screenshots.versionName")`, absent), the deleted demo song not planted again
   (`libraryFiles()` lacks it, and once `HOUSE_TITLE` shows, no node holds `HOME_TITLE` with `substring = true`), and
   the metronome still off: open Settings (`openSettingsTab` shows how its tabs are found), see a neighbouring tab
   (the Tuner's, `string(Res.string.tuner)` with `Role.Tab`) so the row is there, then assert no tab named
   `string(Res.string.metronome)` with `Role.Tab` exists (`SettingsTabs.kt` shows the Metronome tab only while
   `isMetronomeEnabled != false`; the tab row is not lazy, so every tab is built).

Budget: **about 25 seconds**.

## Flow 2: a song written, edited, renamed, and deleted (`SongLifeFlowTest.kt`, `ui/screens/songEditor`)

Close tests to crib, by step: `dialogs/forms/NewSongDialogTest.kt` (create), `screens/songEditor/EditorSaveTest.kt`
and `EditorPasteTest.kt` (type, Save), `screens/songDetails/UpdateFileNameTest.kt` (rename), `state/AppExitTest.kt`
(the draft).

1. `runAppTest()`; `openNewSong()` (`AppTestNavigation.kt`: `songs_new_song`, then `songs_create_song`, keyboard up);
   type the title into `onAllNodes(hasSetTextAction())[0]` and an artist into `[1]`; tap `create`. The file is written
   at once as `<artist>-<title>.cho` in lower snake case (e.g. "Campfire Tests" and "A Flow Song" give
   `campfire_tests-a_flow_song.cho`; check `NewSongDialogTest` for the exact rule):
   `waitForLibrary { NAME in songFileNames() }`, and the editor opens (`waitUntil` the title shows).
2. Type a line into the editor (`onNode(hasSetTextAction()).performTextInput(…)`; to append at the end crib the
   `performTextInputSelection(TextRange(…))` line in `EditorPasteTest.kt`), then `restart()` **without saving**. The
   restart writes the editor's draft (`preferences/editor-draft.json`) as the way out does; the next start reopens the
   editor with the typed text and the snackbar `song_editor_draft_restored` ("The unsaved changes were restored").
   Assert the editor's text first (`waitUntil`): it is what the rule promises. Then `waitUntil` the snackbar right
   after the restart, as `MessagePlacesTest` waits for one: it is a short one (4 s), and `waitUntil` advances the test
   clock a frame per spin, so the restart's own wait may outlast it; if it flakes, drop that check rather than read the
   view model. Assert that the song file on disk does not hold the line yet.
3. Save (`onNodeWithContentDescription(string(Res.string.save))`): `waitForLibrary { LINE in File(songsFolder,
   NAME).readText() }`, and `waitForLibrary { !File(dataDirectory, "preferences/editor-draft.json").exists() }`: the
   draft goes as soon as nothing is unsaved (`EditorSession.startRecovery`'s collector), before the editor is closed.
   Close it (`close`): the restored editor was pushed over the song's details, which step 4 starts from.
4. Rename: change the title as `UpdateFileNameTest.kt` does (it edits `{title:}` through the About sheet's metadata
   form, `song_editor_insert_title`, and waits for the sheet to close with `waitUntil { onAllNodes(isDialog())
   .fetchSemanticsNodes().isEmpty() }`), then Song actions (`songs_actions`) → `songs_update_file_name`, which appears
   only after a rescan sees the title and the name apart (`waitUntil` it, as that test does). No question is asked:
   `waitForLibrary { NEW_NAME in songFileNames() && NAME !in songFileNames() }`.
5. `restart()`: the songs list shows the new title and not the old one; open the song and see the saved line.
6. Delete: Song actions → `songs_delete_song`, then `delete` inside the dialog (`hasAnyAncestor(isDialog())`; the
   dialog's title is `songs_delete_song` too, and its question `songs_delete_song_confirmation` with the title filled
   in, so match it with `text(…)` or a substring). `waitForLibrary { NEW_NAME !in songFileNames() }`.
7. `restart()`: the title is on no list, and `songFileNames()` is the two demo songs only.

Budget: **about 35 seconds**. If over, drop the restart of step 5 (steps 2 and 7 matter most).

## Tests

The two files above are the tests; each is named as one sentence (`` `a song written, left unsaved, restarted,
saved, renamed, and deleted survives each start as the user left it` ``). Run while iterating:

```
./gradlew :tools:screenshots:test --tests 'com.pandulapeter.campfire.presentation.ui.firstRun.FirstLaunchFlowTest' --tests 'com.pandulapeter.campfire.presentation.ui.screens.songEditor.SongLifeFlowTest'
```

and the whole `./gradlew :tools:screenshots:test` before the commit. Measure each flow by the `time` attribute of its
`tools/screenshots/build/test-results/test/TEST-<class>.xml`; the plan's share of the five-minute budget is about one
minute. No fixed waits: `waitUntil`, `waitForLibrary`, and `waitForIdle` only.

**A flow that fails on a real defect** (the onboarding or the demo coming back, a draft lost or not dropped, a rename
that leaves a file behind, a deleted song back after a restart) gets the defect fixed in the app first, in its own
commit with a unit test in the owning module where one can show it, then this plan's commit. Read the owning package's
`CLAUDE.md` before the fix (`ui/firstRun`, `ui/screens/songEditor`, `domain/implementation` for renames). A defect
whose fix is not small stops the plan: revert, leave this file, and say why in the report. Never `@Ignore`.
