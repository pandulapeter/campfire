<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Hide the Backing screen's saves, and its picker's Rename and Delete, in read only mode

**Kind:** ux (consistency)  ·  **Severity:** low  ·  **Platforms:** all
**Files:**
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingGrooves.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/CLAUDE.md`,
`presentation/shell/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/CampfireViewModel.kt`,
`presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingScreen.kt`,
`presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/CLAUDE.md`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/groovePicker/GroovePickerSheet.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/groovePicker/CLAUDE.md`,
`presentation/shell/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/AppShortcuts.kt`,
`presentation/shell/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/CLAUDE.md`,
`presentation/CLAUDE.md`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingGroovesTest.kt`
**Challenged:** amended — the state now reaches every picker through `BackingGrooves` (one flow, read by `GroovePickerSheet` and the screen's menu) instead of a `canChangeLibrary` flag threaded through `BackingWorkbench` → `BackingStyleControls` → `BackingSettingsRow`, which left the Backing screen's section pickers (`BackingChartPart` → `BackingChordLaneHost` → `SectionSheetHost` → `SectionGroovePicker`) showing Rename and Delete in read only mode; `BackingHolders`, `ScreenHolders`, `BackingWorkbench`, `BackingStyleControls`, `BackingSettingsRow`, and `EditorBackingPage` drop out of the Files, and the UI test's button lookup is scoped to the sheet.

Apply after plan 36 (it adds the picker's Yours rows menu, gated here, and `GroovePickerSheet`'s `libraryGrooves`).
Independent of plans 39, 41, 47, and 48. If plan 36 is dropped, leave out step 3.

## Problem

`presentation/CLAUDE.md`, "Read only mode": it "Hides every way to change the library". Song details honours it for
grooves (`SongPageBacking.kt`, `rememberSongBackingControls`: `canPickGrooves = !isReadOnly`, so a grid's groove chip
is gone), and the editor is unreachable. The Backing screen does not read the mode at all: nothing in
`presentation/feature-backing` or `ui/workbench` asks `PreferencesController.isPerformanceModeEnabled` (the state of
`isReadOnlyInEffect`, `presentation/state/.../ui/state/ReadOnlyInEffect.kt`), and `BackingHolders` does not even carry
it. Yet three of its menu entries write the library (`BackingScreen.kt`):

```kotlin
BackingMenu(
    onSave = if (isSaveEnabled != null) grooves::save else null,
    isSaveEnabled = isSaveEnabled == true,
    onSaveAsNew = grooves::saveAsNew,
    onSaveAsSong = grooves::saveAsSong,
```

Save writes over a library groove, Save as new… writes a new one, and Save as song… creates a song
(`BackingGrooves.saveAsSongTitled`: `openSong(useCases.createSongFromText(song))`), the very thing read only mode
removes everywhere else. Their keys do too: `AppShortcuts.kt`'s `saveBackingByKey()` and
`saveBackingAsNewByKey(metronomeController.backingSession)` check only that nothing covers the screen, while the New key
next to them (`newItemByKey`) refuses in read only mode. Plan 36's Rename groove and Delete groove on the picker's Yours
rows would be two more.

The draft itself is "kept on the device, never in the library" (`ui/screens/backing/CLAUDE.md`), so editing and playing
it is no library change, and stays.

**Decision needed:** does read only mode reach the Backing screen?
- **(a) Hide its library writes, recommended (this plan)**: Save, Save as new…, Save as song…, their keys, and (with
  plan 36) the Yours rows' Rename and Delete; everything else on the screen stays, the draft being the device's. One
  rule for the whole app, and a performer cannot overwrite a saved groove or make a song by a stray Ctrl / Cmd + S.
- **(b) Leave the Backing screen out**: say in `presentation/CLAUDE.md` that the mode covers the library's songs and
  setlists, and that the Backing screen, a tool, keeps its saves. No code, but the rule then has an exception to
  remember, and Save as song… still makes a song while every New button is hidden.

## Fix (option a)

1. **The state reaches the grooves**: `BackingGrooves` gains a constructor parameter
   `isLibraryReadOnly: StateFlow<Boolean>` (a `val`, KDoc: "Whether read only mode is in effect, which hides every
   library write this offers"), which `CampfireViewModel` passes as `preferencesController.isPerformanceModeEnabled`
   (already the mode in effect, `isReadOnlyInEffect`: off while the songs are switched off; `preferencesController` is
   built before `backingGrooves`). `BackingGrooves` is built by hand, not by Koin, so the parameter rule for Koin
   definitions does not apply. Every host of the groove picker (the Backing screen's style pill and section and sung-part
   pickers, the song editor's, and song details' Starting point) already holds this one `BackingGrooves`, so no host
   changes.
2. **The menu** (`BackingScreen.kt`): `val isReadOnly by grooves.isLibraryReadOnly.collectAsStateWithLifecycle()`; while
   it is on pass `onSave = null`, `onSaveAsNew = null`, `onSaveAsSong = null` (all three are nullable already; the menu
   then holds New groove, Start over, and Preferences, plus Find and the Shortcuts fold on Text; New groove and Start
   over change only the draft, which is the device's). Skip `rememberGrooveSaveEnabled` only by its result; keep the
   call unconditional so the composition does not change shape. `GrooveSavingHost` stays: nothing opens it in the
   mode, and a question already open when the mode is switched on (from the Preferences sheet the same menu opens) is
   let finish, as the rest of the app lets an open sheet finish. Leaving the screen asks nothing today (the draft is
   kept on the device), so hiding Save leaves no unsaved-changes question without an answer.
3. **The picker's Yours rows** (plan 36): `GroovePickerSheet` collects `libraryGrooves?.isLibraryReadOnly` and draws the
   rows' three-dot button only while it is false, in every host at once. Picking a groove into the draft stays. The
   editor's Visual pane needs nothing: the editor is never open in the mode (Edit song file is hidden, and a link to it
   opens song details), and song details' groove chip, the way to its Starting point picker, is already hidden there
   (`SongPageBacking.kt`, `canPickGrooves = !isReadOnly`).
4. **The keys** (`AppShortcuts.kt`): in `saveBackingByKey()` and in the `CampfireDestination.Backing` branch of
   `AppShortcut.SaveBackingAsNew`, return `false` (unconsumed, as `newItemByKey` does) while
   `preferencesController.isPerformanceModeEnabled.value`; add it to both KDocs. The editor's branch is unchanged.
5. **No breadcrumb**: nothing happens to log (hidden entries, an unconsumed key), as for the other hidden actions.
6. **Docs**: `presentation/CLAUDE.md`'s "Hides every way to change the library" list gains "the Backing screen's Save,
   Save as new…, and Save as song… (and their keys), and the groove picker's Rename and Delete; its draft, the device's,
   stays editable"; `ui/screens/backing/CLAUDE.md`'s menu bullet says the three saves are hidden in read only mode;
   `ui/backing/CLAUDE.md` and `ui/groovePicker/CLAUDE.md` name `isLibraryReadOnly` and the hidden row menu; the shell `ui/CLAUDE.md`'s App-wide shortcuts sentence ("New only outside read only mode and the selection") adds
   "S and Shift + S on the Backing screen only outside read only mode".

## Tests

`BackingGroovesTest` (UI): `runAppTest(extraPreferences = mapOf("isPerformanceModeEnabled" to JsonPrimitive(true)))`
(as `SongBackingTest` sets it), open the Backing screen and its menu: no Save as new… or Save as song… entry, New groove
and Preferences there; Ctrl + Shift + S on a `TestWindow.DESKTOP` with `ImpersonatedPlatform.WINDOWS` opens no name
sheet and writes no `.groove` file; a cell edit still changes the stored draft. With plan 36 applied: the Yours tab of
the style picker, holding a library groove written into `library/grooves` before the launch, shows no "Groove actions"
button inside the sheet (`hasContentDescription(backing_actions) and hasAnyAncestor(isDialog())`: the screen's own menu
button behind it has the same label), and nor does a section's groove picker opened from the Chart part's section sheet.
