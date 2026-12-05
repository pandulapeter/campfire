<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Add flow tests of every Features switch turned off with its screen open, and of the search, the editor, and a sheet with the keyboard up

**Challenged:** amended — flow 7 follows how Settings really navigates (opening it drops the screen it came from,
Back from Features goes to General first, a restart opens it on General), switches off in an order that moves the
home at each step, finds switches by `isToggleable()`, opens the tools by their own items once they are no longer
grouped, and uses the Song page's real `settings_show_chords` row and its stored `isLyricsOnlyModeEnabled`; flow 8
closes the search before the editor and returns to Songs before the New song sheet, names the private helpers to copy,
and says how the line's place above the keyboard is measured.

**Kind:** tests  ·  **Severity:** medium  ·  **Platforms:** all (the desktop JVM runs the UI tests)
**Files:** `tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/settings/FeaturesOffFlowTest.kt` (new),
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/dialogs/sheet/KeyboardUpFlowTest.kt` (new),
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/screenshots/AppTestNavigation.kt` (only for a helper two
flows share), and the app code a flow proves wrong (see the last section)

Flows 7 and 8 of step 2 of `documentation/plans/flow-tests.md`. Needs plan 01's `AppTestScope.restart()`. Read
`tools/screenshots/CLAUDE.md`'s "UI tests" section first. Plan 06 runs flow 8 again in Hebrew and at the largest text
size, so write flow 8 as a function of `TestAppearance` from the start (see below).

## Flow 7: every Features switch turned off while its screen is open (`FeaturesOffFlowTest.kt`, `ui/screens/settings`)

How it works (`presentation/state/…/ui/navigation/CLAUDE.md`, `Navigator.kt`): Settings is a top level item, and
opening it resets the stack to `[home, Settings]` (`selectTopLevelDestination`): the screen it was opened from is no
longer on the stack. A switch never navigates: Settings stays in front, and `followFeatureSwitches` re-roots the stack
on the first main screen still on (`NavigationState.rootedAt`). A Back from any Settings tab but General goes to
General first (`isSettingsBackToHome`), so leaving Settings from Features takes **two** Backs. With every screen off,
Settings is the home and the Features tab says so (`settings_everything_off`). At a start with no saved state (a
restart) the stack starts as `[Songs]` and is re-rooted on the first preferences read (`CampfireViewModel`'s
`followFeatureSwitches` collector), so a start is asserted with `waitUntil`, not on its first frame;
`withoutDisabledFeatures` runs only on a restored stack, which a restart does not hand over.

The switches, on Settings → `settings_features` (`openSettingsTab(string(Res.string.settings_features))`,
`FeaturesSections.kt`), under the Screens group (`settings_group_screens`): `songs` (`areSongsEnabled`), `setlists`
(`areSetlistsEnabled`; disabled, not hidden, while Songs is off), `metronome` (`isMetronomeEnabled`), `tuner`
(`isTunerEnabled`), `chords` (`isChordLibraryEnabled`, the Chords tool), and `scales` (`areScalesEnabled`). Their
titles are the navigation items' labels too, and the bar stays on screen under Settings: find a switch by
`hasText(title) and isToggleable()` (the row is `toggleable(role = Role.Switch)`, `SwitchListItem.kt`) and assert it
with `assertIsOff()`. No test flips them through the UI yet; the tests that set them do it with `extraPreferences`
(`SettingsTabPagerTest.kt`, `DockTunerTest.kt`). The tools are grouped behind Tools only while more than five screens
are on and more than one is a tool (`areToolsGrouped`, `ui/chrome`): `openScales()`, `openChords()`, and `openTuner()`
(`AppTestNavigation.kt`) tap Tools first, so they work only while the tools are grouped; once fewer screens are on, a
tool is its own item, tapped by `hasText(string(…)) and hasClickAction()`.

1. `runAppTest()`. Switch them off in this order, which moves the home at every step after the first (the main screens are ordered Songs, Setlists, Metronome, Tuner, Chords, Scales, `CampfireDestination.TopLevel.entries`): Setlists,
   Songs, Metronome, Tuner, Chords, Scales. For each: open its screen (Setlists by its item, as `openSetlistDetails()`
   finds it; Songs is the home; once Songs and Setlists are off, every tool is its own item: tap it by its label),
   open Settings → Features, tap its switch off, `waitForLibrary` its key `false` in `storedPreferences()`, then
   `pressBack()` twice: `waitUntil` the screen shown is the first main screen still on (the home), and the
   switched-off screen's item is gone.
2. Halfway (after Metronome), `restart()`: `waitUntil` the app shows the first screen still on (Tuner) and the
   switched-off items are gone.
3. After the last one: Settings is in front, and `settings_everything_off` shows on the Features tab. Back twice
   leaves Settings in front: no test asserts that yet (`PredictiveBackTest` does not), so assert Settings still shows
   and `runOnIdle { viewModel.navigator.backStack.toList() } == listOf(CampfireDestination.Settings)`, as other tests
   read `viewModel.navigator` (`ChromeUnderCardTest.kt`). `restart()`: the app opens on Settings, on its General tab
   (the tab is not handed over), so open Features again (`openSettingsTab`) and see `settings_everything_off`. Then
   switch Songs back on: `waitUntil` the Songs item is back, and two Backs reach it.
4. One switch with its screen truly in front: open House of the Rising Sun (`openSong()`), and first assert that some
   chord line's content description holds `[` (chord lines are described with their chords inline,
   `SongLineWithChords.kt`'s `withChordsInline`; read the unmerged tree). Song actions (`songs_actions`) →
   `settings_preferences` opens the Preferences sheet on its Song page; its row "Show chords" is
   `settings_show_chords` (`SongPreferencesPage.kt`; `settings_chords` is the onboarding's), maybe behind
   `tapScrolledTo` at 640 dp. Tap it off; the preference is stored inverted, so `waitForLibrary {
   storedPreferences()["isLyricsOnlyModeEnabled"]?.jsonPrimitive?.boolean == true }`. Close the sheet: no content
   description holds `[` and a lyric of the song still shows (a screen drawing nothing would pass the first check
   alone). `restart()`, open the song, and `waitUntil` it is still so.

Budget: **about 40 seconds** (twelve screens opened, two restarts). If over, test the Screens switches in two groups
in the same test rather than adding a test.

## Flow 8: the search, the editor, and a sheet with the keyboard up (`KeyboardUpFlowTest.kt`, `ui/dialogs/sheet`)

Already covered, so not repeated here: the songs search's transition (`SearchTransitionOverlapTest.kt`), five editor
lines in view with the keyboard up (`EditorRoomTest.kt`), the header action and focused field of thirteen cases (eleven sheets)
inside the room above the keyboard (`SheetKeyboardBudgetTest.kt`, whose file-private `outsideOf(room, …)` and
`isFocused` helpers to copy or move into `AppTestNavigation.kt`), and the filter sheet's tag search (`SongFilterSearchTest.kt`). This flow strings them together as one user
does, with the keyboard raised and lowered between, and checks what those leave out: typed text surviving the keyboard,
results that stay reachable, and the editor's line being typed staying above the keyboard.

Write it as `private fun keyboardFlow(appearance: TestAppearance) = runAppTest(appearance = appearance, songs = …) { … }`
with one `@Test` calling it with `TestAppearance()`, so that plan 06 adds two `@Test`s and nothing else. Read every text
through `string(…)` and pick songs by the appearance where a title is typed (the Hebrew songs are
`campfire_tests-shir_aroch.cho`, `campfire_tests-shir_laderech.cho`, and `campfire_tests-shir_hamusika.cho`; their
titles are in the files).

1. Open the songs search (`hasContentDescription(string(Res.string.songs_search)) and hasClickAction()`),
   `keyboardHeight = KEYBOARD_HEIGHT`, type part of a title: the search field and at least one matching song are
   inside `0 until 640 − 310` dp (the room above the keyboard, as `SheetKeyboardBudgetTest` computes it), and the match
   opens with a tap. Back, `keyboardHeight = 0.dp`, and close the search too (a second Back): the next step's
   `openEditor()` goes through `openSong()`, which finds House of the Rising Sun, hidden by the search.
2. The editor (`openEditor()`): focus the field (`performSemanticsAction(SemanticsActions.RequestFocus)`, as
   `EditorRoomTest.kt` does), raise the keyboard, move the caret to the end (crib `EditorPasteTest.kt`'s
   `performTextInputSelection`), type a line: the line typed is inside the room, measured as the field node's
   `boundsInRoot.top` plus its text layout's `getLineBottom` of the last line, at most 330 dp (the field scrolls inside
   a `verticalScroll`, `songEditor/CLAUDE.md`, and relies on bringing the caret into view; no test checks this yet,
   so a failure here may be the harness's, not the app's: look before fixing app code). Lower and raise the keyboard:
   the text is still there.
3. `restart()` with the editor unsaved: the editor reopens with the text and `song_editor_draft_restored` (the
   restart writes the draft, as the way out does; `waitUntil` the snackbar right after the restart, since it times
   out). Focus the field again (`RequestFocus`) and raise the keyboard: the text still in place, the line in the room.
   Close with `close` → `song_editor_discard`, then Back until the songs list shows (the editor was over the song's
   details).
4. A sheet with a text field: the New song sheet (`openNewSong()` raises the keyboard itself): type a title, lower and
   raise the keyboard, the title is still in the field and `create` is inside the room; close it with Back.

A search query is not expected to survive a restart: it lives in the view model's search state, which only a saved
state (`SavedStateStore`) would hand back. Do not assert one.

Budget: **about 25 seconds** for the one `@Test`.

## Tests

The two files are the tests, each named as one sentence. Run while iterating:

```
./gradlew :tools:screenshots:test --tests 'com.pandulapeter.campfire.presentation.ui.screens.settings.FeaturesOffFlowTest' --tests 'com.pandulapeter.campfire.presentation.ui.dialogs.sheet.KeyboardUpFlowTest'
```

and the whole `./gradlew :tools:screenshots:test` before the commit. Measure each by the `time` attribute of its
`tools/screenshots/build/test-results/test/TEST-<class>.xml`; this plan's share is about 65 seconds. No fixed waits.

**A flow that fails on a real defect** (a screen of a feature switched off still reachable, a navigation item left, a
start that opens on a feature switched off, text lost when the keyboard moves, a field under the keyboard) gets the
defect fixed in the app first, in its own commit with a test, then this plan's commit; read the owning package's
`CLAUDE.md` first (`ui/navigation`, `ui/chrome`, `ui/screens/settings`, `ui/screens/songEditor`, `presentation/CLAUDE.md`
for the keyboard and edge-to-edge rules). A defect whose fix is not small stops the plan: revert, leave this file, and
say why in the report. Never `@Ignore`.
