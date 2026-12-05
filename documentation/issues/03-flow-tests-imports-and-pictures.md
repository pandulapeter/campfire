<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Add flow tests of a file imported with another arriving during its review, and of pictures added, removed, undone, and saved, each restarted

**Challenged:** amended — the staging check of the import flow is dropped (a `.cho` is never staged), the snackbar
and the empty review are waited for, the import's names are said to come from the songs' headers, the pruned picture
is said to move to the draft shelf (no longer uncertain), the shelf's tidying after a restart is waited for, the
picture's name is the full `libraryName()` with its extension, the restored-draft snackbar is secondary to the text,
and the picture's placeholder is matched as `ImportPreviewTest` matches it.

**Kind:** tests  ·  **Severity:** high  ·  **Platforms:** all (the desktop JVM runs the UI tests)
**Files:** `tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/importReport/ImportFlowTest.kt` (new),
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/PicturesFlowTest.kt` (new),
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/screenshots/AppTestNavigation.kt` (only for a helper two
flows share), and the app code a flow proves wrong (see the last section)

Flows 3 and 4 of step 2 of `documentation/plans/flow-tests.md`: importing is how a library is filled, and the review of
2026-12-04 found its bugs only in use (a second song arriving while the first was open). Needs plan 01's
`AppTestScope.restart()`, which writes what is waiting through `settleSynchronizationBeforeExit` (that also ends an
import under review and deletes its staging folder, `<dataDirectory>/imports`, as a quit does) and hands over no saved
state: a review is not restored. Read `tools/screenshots/CLAUDE.md`'s "UI tests" section and
`presentation/feature-import-report/…/ui/screens/importReport/CLAUDE.md` ("One review at a time") first.

## Flow 4: a file imported, another while the first is under review, then both again (`ImportFlowTest.kt`, `ui/screens/importReport`)

Close tests: `screens/importReport/ImportReviewTest.kt` (275 lines; its private `startImport` to copy),
`ImportStagesTest.kt`, `screens/songDetails/ImportPreviewTest.kt` (227), `state/ImportExitTest.kt`, and
`state/AppExitTest.kt` (`stagingFolder()`). Songs to import: `campfire_tests-a_new_song.cho` and
`campfire_tests-the_long_road_north.cho` from `tools/screenshots/src/test/resources/songs` (bytes with
`resourceText("songs/…").encodeToByteArray()`); not passed as `songs`, so the library lacks them. The import names
each file from its header (`SongLocalSourceImpl.importFileName`), which gives these same names.

How it behaves: one `.cho` picked is previewed (`import_preview_title`, its button `import_preview_import`), not
reviewed; a second batch arriving while a preview or review is up is **added to it** (a preview becomes the review of
both; Import is held until the batch is read; ticks already made stay; no message). The review is `import_review_title`,
its button found by `onNodeWithContentDescription(pluralString(Res.plurals.import_review_confirm, n))`. Nothing reaches
the library before Import.

1. `runAppTest(pickedFiles = listOf(firstSong))`. Start as `ImportReviewTest`'s `startImport` does:
   `onNodeWithContentDescription(string(Res.string.songs_new_song)).performClick()`, then
   `onNode(hasText(string(Res.string.import_files)) and hasAnyAncestor(isPopup())).performClick()` (keep `isPopup()`:
   the empty list's hint has the same button). The preview shows (`waitUntil(10_000)` on `import_preview_title`);
   `songFileNames()` unchanged.
2. The second file arrives as a platform hands one over (opened with, shared, dropped), since the screen covers the New
   menu: `runOnIdle { viewModel.importController.importFiles(listOf(secondSong)) }`, as `ImportPreviewTest` and
   `AppExitTest` do. The review of both shows: `waitUntil(10_000)` on `pluralString(import_review_confirm, 2)`.
3. `restart()` mid-review: nothing was written (`songFileNames()` as before), and the app opens on the songs list with
   no review (`waitUntil`). No staging check: a `.cho` is read whole, never staged (`ImportIntake.decide`), and
   `AppExitTest` already covers an archive's staging at the exit.
4. Import both: pick the first again through the New menu and hand the second over as in step 2; press
   `import_review_confirm` (2): `waitForLibrary { songFileNames().size == before.size + 2 }`; `waitUntil` the snackbar
   holds `pluralString(Res.plurals.import_result_songs, 2)` (`substring = true`: the parts are joined with " · ").
5. `restart()`: both songs on the songs list.
6. Both again, in one batch: `runOnIdle { viewModel.importController.importFiles(listOf(firstSong, secondSong)) }`.
   `waitUntil(10_000)` the review says `import_review_title_empty`; then it shows
   `pluralString(Res.plurals.import_review_already_there, 2)`, offers no Import, and `songFileNames()` is unchanged. Leave it with `pressBack()`.

Budget: **about 30 seconds**.

## Flow 3: pictures added, removed, undone, and saved (`PicturesFlowTest.kt`, `ui/screens/songEditor`)

Close tests: `screens/songEditor/EditorImagesTest.kt` (192 lines; crib its `png()`, `libraryName()`,
`insertPicture()`, `pickFrom()`, and `fieldText()`, or make them `internal` in a support file of that package rather
than copying) and `songView/SongImagesTest.kt` (176). Read `ui/pictures`' `CLAUDE.md` and the image paragraph of
`data/repository/implementation/CLAUDE.md` (the draft shelf, the pruning) first.

How it behaves: the editor's Image button (`song_editor_insert_image`, tapped with
`performSemanticsAction(SemanticsActions.OnClick)`) offers `picture_source_files` (the picker's `pickedFiles`) or
`picture_source_photos` (`pickedPhotos`); the picture waits in `<dataDirectory>/editor-draft-images/<name>` (`<name>` is
`libraryName()`'s, extension included) and the text gets `{image: src=<name>}`; Save copies it to
`library/files/<name>`. `openEditor()` edits House of the Rising Sun, so "the song" below is that file. Undo is the
editor bar's `song_editor_undo`. Discard empties the shelf. After a Save that drops the line, the prune deletes the
library's copy without the editor being closed (it follows the names the editor holds, a beat after typing pauses),
first copying it to the draft shelf, since this editor session named it (`prunedToDraft`), where it stays for the rest
of the process. At a start, `ImageRepositoryImpl` tidies the shelf asynchronously, once the attachments' picks are
reported, keeping what the stored `editor-draft.json` names; a picture of a restored draft shows again.

1. `runAppTest(window = TestWindow.DESKTOP, platform = ImpersonatedPlatform.WINDOWS, pickedFiles = listOf(ImportedFile("holiday.png", png())))`
   as `EditorImagesTest` starts; `openEditor()`; insert the picture: `waitUntil { "{image: src=$name}" in fieldText() }`
   and the shelf holds it.
2. `restart()` unsaved: the editor reopens with the `{image:}` line still there (`waitUntil`), and the picture still
   on the shelf (the stored draft names it); the snackbar `song_editor_draft_restored` is waited for at once, and is
   dropped from the test rather than read from the view model if it flakes (it is short, see plan 02's flow 2).
3. Save: `waitForLibrary { "{image: src=$name}" in song && File(library, "files/$name").exists() }`.
4. Remove the `{image:}` line (`performTextReplacement` of the field with its text minus that line), then
   `song_editor_undo`: the line is back (`fieldText()`). Remove it again and Save:
   `waitForLibrary { "{image:" !in song }` and `waitForLibrary { !File(library, "files/$name").exists() }` (the prune,
   with the editor still open), and the picture is on the draft shelf. Close the editor (`close`), and wait for that
   before restarting (plan 01: the old graph's prune is not cancelled by a restart).
5. `restart()`: the song, opened, shows no picture and no placeholder (both found as `ImportPreviewTest` finds them:
   `song_image` as a content description and `text(Res.string.song_image_not_found, name)` with `substring = true`,
   each with `useUnmergedTree = true`), and `library/files` lacks the file; `waitForLibrary {
   File(dataDirectory, "editor-draft-images").list().isNullOrEmpty() }`, the start's tidying.

Budget: **about 25 seconds**.

## Tests

The two files are the tests, each named as one sentence. Run while iterating:

```
./gradlew :tools:screenshots:test --tests 'com.pandulapeter.campfire.presentation.ui.screens.importReport.ImportFlowTest' --tests 'com.pandulapeter.campfire.presentation.ui.screens.songEditor.PicturesFlowTest'
```

and the whole `./gradlew :tools:screenshots:test` before the commit. Measure each by the `time` attribute of its
`tools/screenshots/build/test-results/test/TEST-<class>.xml`; this plan's share of the five-minute budget is about
55 seconds. No fixed waits: `waitUntil` (pass a timeout: its default is one second), `waitForLibrary`, `waitForIdle`.

**A flow that fails on a real defect** (a file written before Import, a second batch lost or doubled, a staged file
left after a restart, a picture left in the library after its line was removed and saved, or lost after an undo and
Save, a draft's picture gone after a restart) gets the defect fixed in the app first, in its own commit with a unit
test in the owning module where one can show it, then this plan's commit; read the owning package's `CLAUDE.md` first
(`ui/state/importing`, `ui/screens/importReport`, `ui/pictures`, `data/source/local/implementation` for staging). A
defect whose fix is not small stops the plan: revert, leave this file, and say why in the report. If the pruning in
step 4 is by design later than this flow expects (say, only at the next start), follow the design and assert it there
rather than calling it a defect (the code settles it after the Save, as described above). Never `@Ignore`.
