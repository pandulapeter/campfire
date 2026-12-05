<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Add flow tests of a setlist filled, reordered, exported, and imported, and of a song transposed and back with a tab and a capo, each restarted

**Challenged:** amended — the setlist flow starts and imports from the empty state's own buttons (no New menu
while there is no setlist), a new setlist's file has no `songs` key, an import is always reviewed and its snackbar
joins counts, the delete question's button is `delete`, the export's Save is a content description and the saved zip
a temporary file, the picker change needs no opt-out flag, the transposed song is read in a tall window, and every
result that arrives off the main thread is waited for.

**Kind:** tests  ·  **Severity:** medium  ·  **Platforms:** all (the desktop JVM runs the UI tests)
**Files:** `tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/setlists/SetlistFlowTest.kt` (new),
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/playing/TranspositionFlowTest.kt` (new),
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/screenshots/AppTest.kt` and `AppTestScope.kt` (the
picker's saved files and changing picks), `AppTestNavigation.kt` (only for a helper moved out of a test),
`tools/screenshots/CLAUDE.md` (one line on them), and the app code a flow
proves wrong (see the last section)

Flows 5 and 6 of step 2 of `documentation/plans/flow-tests.md`. Needs plan 01's `AppTestScope.restart()`. Read
`tools/screenshots/CLAUDE.md`'s "UI tests" section first.

## Harness: a picker that keeps what is saved, and picks that can change

`TestFilePicker` (private, `AppTest.kt`) returns `false` from `saveFile`, so an export saves nothing and stays open
(`ExportSaver.save` in `presentation/feature-export/…/export/ExportSaver.kt`), and `pickFiles()` hands over the same
`pickedFiles` every time. Add, in the smallest form:

- `AppTestScope.savedFiles`, the saved bytes by file name: `saveFile` keeps the file's bytes and returns `true`. The
  content is an `ExportedContent` (`data/model/src/commonMain/kotlin/com/pandulapeter/campfire/data/model/library/ExportedContent.kt`):
  `Bytes(bytes)`, or `TemporaryFile(path, size, storedName)`, read from `path` and then deleted, as a platform would.
  A setlist's zip is always a `TemporaryFile` (`ExportedArchive.kt` in `domain/implementation`). With `true`,
  `ExportSaver.save` sends its message and closes the export sheet; with `false` (today, `AppTest.kt`) it stays open
  without a word. No existing UI test presses Save (`SharedLinksTest` only opens the export), so `true` becomes the
  only behaviour: no opt-out flag.
- `AppTestScope.pickedFiles` as a `var` the picker reads at each call, defaulting to `runAppTest`'s `pickedFiles`, so a
  test can pick another file later (here: the exported zip after a restart). `runApp` builds the picker with today's
  list (`TestFilePicker(pickedFiles, pickedPhotos)`), so hand it a lambda reading the `var` instead. It survives
  `restart()` (the picker is the test's, not the app's).

One line in `tools/screenshots/CLAUDE.md`'s "**What may be faked**" bullet names them; replace words rather than add,
since the file is past its word budget.

## Flow 5: a setlist filled, reordered, exported, and imported (`SetlistFlowTest.kt`, `ui/screens/setlists`)

Close tests: `dialogs/sheet/SheetKeyboardBudgetTest.kt` (the create steps), `screens/settings/SharedLinksTest.kt`
(picking an export format), `screens/songDetails/UpdateFileNameTest.kt` (typing into a labelled field),
`state/AppExitTest.kt` (`storedSetlist`), `screens/importReport/ImportReviewTest.kt` (the review's confirm). No test
reorders yet. Songs: the demo two plus `songs = listOf("campfire_tests-a_tune.cho")`, three titles to order. No
setlist is passed, so the Setlists screen shows its empty state (`Placeholder.NO_SETLISTS`), which has its own
"Create a setlist" and "Import files" buttons and **no New menu in the bar** (`allowsNewItemMenu`,
`presentation/design-system/…/components/list/ListPlaceholder.kt`); `SheetKeyboardBudgetTest` reaches the menu only
because it passes a setlist.

1. Create: `tap(hasText(string(Res.string.setlists)) and hasClickAction())`, wait until the empty state shows (it is
   `LOADING` first), `tap(hasText(string(Res.string.setlists_create_setlist)) and hasClickAction())`; type the title
   into `hasText(string(Res.string.setlists_new_setlist_title)) and hasSetTextAction()`; tap `create`. The file is
   `library/setlists/<normalized title>.setlist.json` (`waitForLibrary`), with no `songs` key: an empty list is left
   out, as every default is (`SetlistDocumentFormat.encode`); read a missing `songs` as empty.
2. Fill: the song picker (`setlists_choose_songs`) opens by itself after Create (`SetlistsController`, when the library
   has songs); tick the three songs by title in a known order (each tick appends and writes; an entry holds only
   `"file"`). A ticked song is listed again in the selected group at the top of the picker (`SongPicker.kt`), so a
   title then matches two nodes: tap the first match not yet ticked, or scope by the sheet. Close it with the header's
   icon button (`hasContentDescription(string(Res.string.close))`). Assert the order of
   `storedSetlist(name)["songs"]`'s `file` fields (`waitForLibrary`).
3. Reorder: each row has the custom accessibility actions `setlists_move_up` / `setlists_move_down` (only in a
   direction it can move; `SetlistSongRow.kt`), also in the row's `songs_actions` menu. Use
   `performCustomAccessibilityActionWithLabel(string(Res.string.setlists_move_down))` on the row (ui-test 1.13 has it);
   every row's menu button is described `songs_actions`, so scope any menu tap by its row. Wait for the file's new
   order (the screen shows the dragged order before the file agrees, so assert the file).
4. `restart()`: the Setlists tab lists the setlist, opened in the new order.
5. Export: `setlists_actions` → `share_or_export`; tap `hasText(string(Res.string.print_format_zip)) and
   hasClickAction()` (the default format is Link, `PrintSettings.format`, offered since a sync provider exists); the
   FAB crossfades from Create link to Save, and Save is its content description (`ExportActionButton.kt`), so
   `waitUntil` `hasContentDescription(string(Res.string.print_save))` and tap it. `waitUntil` `export_setlist_saved`
   shows and `savedFiles` holds the zip (named after the setlist's title, `exportFileName(title, ".zip")`, not its file
   name); its root entry `<file name>.setlist.json` equals the stored file byte for byte (read with
   `java.util.zip.ZipInputStream`), the songs beside it.
6. Delete the setlist (`setlists_actions` → `setlists_delete_setlist`; the question's title is that string, its button
   `delete`: `hasText(string(Res.string.delete)) and hasAnyAncestor(isDialog())`), `waitForLibrary` it gone, and
   `restart()`.
7. Import: `pickedFiles = listOf(ImportedFile(<zip name>, <zip bytes>))`; the Setlists screen is empty again, so wait
   for its empty state and tap its own `hasText(string(Res.string.import_files)) and hasClickAction()` (no popup). An
   import the user starts is always reviewed (`domain/implementation/CLAUDE.md`): `waitUntil` the confirm and press
   `onNodeWithContentDescription(pluralString(Res.plurals.import_review_confirm, 1))` (the songs are identical, so
   "already there" and not counted, as `ImportReviewTest` shows). The snackbar joins every count with " · " (for
   example "1 setlist imported · 3 songs already in your library", `Messages.kt`): `waitUntil` a node with
   `pluralString(Res.plurals.import_result_setlists, 1)` and `substring = true`. The file is back with the reordered
   `songs` (`waitForLibrary`).

Budget: **about 35 seconds**.

## Flow 6: a song transposed and back, with a tab and a capo (`TranspositionFlowTest.kt`, `ui/playing`)

Close tests: `playing/CapoKeepsKeyTest.kt` (99 lines: reading a stepper's value from the button's
`SemanticsProperties.StateDescription`, e.g. "0 · Am"; `tapScrolledTo(hasContentDescription(string(Res.string.song_details_capo_increase)))`;
its `clickLabelled` for the resets, which exist only while there is something to reset), `playing/SetlistOverrideTest.kt`
(waiting for the file, then for the stepper: `waitUntil { transposition().startsWith("+1 ") }`),
`screens/songDetails/KeyChipTest.kt` (the chip's `song_details_capo` description), and `songView/SongDirectionTest.kt`
(`blockBounds`: finding a tab or chord line by its content description in the unmerged tree). Read `ui/playing`'s
`CLAUDE.md` first.

The song: `songs = listOf("campfire_tests-the_long_road_north.cho")` (`{key: G}`, an `{start_of_tab: Intro riff}` with
a chord row over frets, and lines like `We [G]left the harbour [C]early…`). A tab block's content description is its
lines joined by `\n` (`SongTabBlock.kt`); a chord line's is the whole line with its chords inline (`[G]…`,
`SongLineWithChords.kt`); both are of the transposed text. On the 360 × 640 phone in pages the wrapped tab comes
first and the verse may be on a page not composed: run in a tall window (`TestWindow(width = 360.dp, height =
1100.dp)`, as `ToolCapoPresenceTest`'s `TALL_PHONE`) or `songLayout = SongLayout.SCROLLING`, whichever shows both.
`CapoKeepsKeyTest`'s `clickLabelled` and `SongDirectionTest`'s `blockBounds` are private: copy the few lines or move
them to `AppTestNavigation.kt`.

How it is stored: a song opened from the library keeps its overrides per device in `preferences.json`:
`"transpositions": {"<file>": n}` at once, and the key removed again at 0 (wrapping from −5 to +6);
`"capos"` after the stepper has held still for half a second, or at once on a reset or on the way out (the restart
writes it). The song file is never touched.

1. Open the song, note the tab block's and a chord line's descriptions, `openPlayingSheet()`, tap
   `song_details_transpose_up` twice: `waitForLibrary` the `transpositions` entry is 2; the chord line now reads
   `[A]…` (`waitUntil`); the tab's description differs from the original.
2. Capo up twice (`song_details_capo_increase`): `waitUntil` the key chip's description holds
   `string(Res.string.song_details_capo, 2)` (`substring = true`, as `KeyChipTest` matches it); under the default chord
   names (`ChordNames.SHAPES`) a capo moves no chord name. The capo waits half a second for its debounce; the restart
   writes it (`pendingWrites.flushAll()` in the settle), so no wait for it on disk is needed here.
3. `restart()`: open the song again: `waitUntil` the chord line reads `[A]…` and the chip says capo 2 (the preferences
   are read after the start), `storedPreferences()` holds both overrides, and the song file is byte for byte the
   resource.
4. Transpose down twice: `waitUntil` the chord line and the tab's description are again exactly the originals, and
   `waitForLibrary` until `transpositions` no longer names the song. Reset the capo (`song_details_capo_reset`, which
   exists only while there is a capo): `waitForLibrary` until `capos` no longer names it.
5. `restart()`: the song as at the start (`waitUntil` the originals show): no capo on the chip, neither override
   stored.

Budget: **about 25 seconds**.

## Tests

The two files are the tests, each named as one sentence. Run while iterating:

```
./gradlew :tools:screenshots:test --tests 'com.pandulapeter.campfire.presentation.ui.screens.setlists.SetlistFlowTest' --tests 'com.pandulapeter.campfire.presentation.ui.playing.TranspositionFlowTest'
```

and the whole `./gradlew :tools:screenshots:test` before the commit (the picker change touches every test). Measure
each by the `time` attribute of its `tools/screenshots/build/test-results/test/TEST-<class>.xml`; this plan's share of
the five-minute budget is about one minute. No fixed waits.

**A flow that fails on a real defect** (an order lost at a restart, an exported setlist that does not equal the
stored one, an import that writes the setlist twice or loses its order, a transposition back at 0 that leaves the tab
or a chord moved, an override left in the preferences, or one lost at a restart) gets the defect fixed in the app
first, in its own commit with a unit test in the owning module where one can show it, then this plan's commit; read
the owning package's `CLAUDE.md` first (`ui/screens/setlists`, `ui/screens/export`, `ui/playing`, `ui/tabs`,
`chordpro`). A defect whose fix is not small stops the plan: revert, leave this file, and say why in the report.
Never `@Ignore`.
