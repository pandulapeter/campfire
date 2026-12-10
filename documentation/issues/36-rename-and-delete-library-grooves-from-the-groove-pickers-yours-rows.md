<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Rename and delete library grooves from a three-dot menu on the groove picker's Yours rows

**Kind:** ux (product gap, dead end)  ·  **Severity:** high  ·  **Platforms:** all
**Files:**
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/groovePicker/GroovePickerSheet.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/groovePicker/LibraryGrooveRowMenu.kt` (new),
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/groovePicker/GrooveStartSheet.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/groovePicker/CLAUDE.md`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingSettingsRow.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingStyleControls.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/SectionGroovePicker.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/SungGroovePicker.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/GrooveNameSheet.kt` (KDoc only),
`presentation/design-system/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/components/RadioListItem.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingGrooves.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/CLAUDE.md`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingGroovesTest.kt` (new: no unit test of `BackingGrooves` exists),
`presentation/state/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/state/LibraryUseCases.kt`,
`presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/CLAUDE.md`,
all 15 `presentation/resources/src/commonMain/composeResources/values*/strings.xml`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingGroovesTest.kt`
**Challenged:** amended — the draft now follows a rename through the existing `BackingSession.rename` / `withGrooveRenamed` (for the song's and every section's groove from that file, never merging two grooves), the rename sheet refuses plan 15's reserved `none`, the sheets are hosted outside the lazy rows, the delete question follows the app's song/setlist wording, and the unit test is a new file (none existed); `RadioListItem.kt` added to Files.

## Problem

A groove saved into the library (the Backing screen's Save as new…, a song editor's Save as new…) can never be renamed
or deleted from the app. The picker's Yours tab lists it as a `RadioListItem` whose only action is the pick
(`GroovePickerSheet.kt`):

```kotlin
items(items = found, key = { "${tab.name}-${it.index}" }) { (_, choice) ->
    RadioListItem(
        …
        isSelected = choice.isPlayed(style, origin),
        onSelected = {
            onPicked(choice, tab)
            close()
        },
    )
}
```

A long press picks it too (`/private/tmp/claude-501/s/645932374384/scratchpad/ux/l-05-picker-yours-longpress.png`), and
Settings → Library only counts them ("Grooves: 1",
`/private/tmp/claude-501/s/645932374384/scratchpad/ux/l3-01-counts.png`). `DeleteGrooveUseCase` and `RenameGrooveUseCase`
exist in `domain/api/.../grooves/` with implementations and tests, and nothing in `presentation/` calls either
(`LibraryUseCases` holds `getGrooves`, `getGroove`, and `saveGroove` only). A groove saved under a typo, or a test
groove, stays in every picker, every sync, and every backup for good; the only way out is Settings' Delete library or a
file manager.

**Decision needed:** where should a library groove be renamed and deleted?

## Options

- **A. A three-dot menu on each Yours row of the groove picker** (recommended): Rename groove and Delete groove, in the
  picker every groove is chosen in (the Backing screen's style pill and sections, the song editor's Starting point, song
  details' New groove). Found where the groove is seen; reuses `OverflowMenu`, `GrooveNameSheet`, and
  `ConfirmationDialog`; no new screen. Cost: one row slot, two `BackingGrooves` actions, three strings.
- **B. A Grooves list in Settings → Library** under the "Grooves: N" count, each row with the same menu. Findable by a
  player tidying the library, but a list screen of its own (search, empty state, a page of Settings), far from where
  grooves are used, and Settings' Library page today holds no per-item lists.
- **C. Both.** Not before the release: A alone closes the dead end.

Duplicate and Share are left out (the smallest that closes the gap): Duplicate is Save as new… after a pick, and a
groove travels by sync and the library's zip export already.

## Fix (option A)

1. **Use cases**: add `val renameGroove: RenameGrooveUseCase` and `val deleteGroove: DeleteGrooveUseCase` to
   `LibraryUseCases` (a `@Factory` with constructor injection: nothing else to register).
2. **`BackingGrooves`** gains, each through `messageSink.launchLibraryChange(...)` as the saves are:
   - `rename(fileName: String, name: String)`: `useCases.renameGroove(fileName, name.trim())`. A null result (the
     file went meanwhile) leaves `Backing library groove rename: not found` and nothing else. Otherwise, back on the
     main thread, every groove of the session's draft whose origin is `GrooveOrigin.Library` with that `fileName` (the
     song's, `draft.originOf(null)`, and each section's, `draft.originOf(name)` for each of
     `draft.readingOf(current).grooves`) follows it, as `writeNamed` makes the draft follow a save, but without ever
     touching the draft's tracks (its unsaved edits stay, and its `*` with them): where the draft's groove still has the
     library groove's old name and `isGrooveNameFree(reading, from = old, name = renamed.name, builtIns)` holds,
     `session.rename(from = old, to = renamed.name) { withGrooveRenamed(it, old, renamed.name, builtIns) }` (the
     existing pure rename `SongGrooveEditing.rename` uses: one undo step, the origin and the session's mix moving with
     it), then `draft.saved(GrooveOrigin.Library(renamed.fileName, renamed.text), groove = renamed.name)`, so Save still
     writes over the renamed file. Where the draft named that groove otherwise, or already plays another groove of the
     new name (two grooves are never made one), the draft is left as it is: its origin then names a file that is gone,
     which Save already treats as Save as new… (`saveTargetOf`). Breadcrumb `Backing library groove renamed` (no name),
     and `Backing library groove renamed: draft followed` where it did.
   - `delete(fileName: String)`: `useCases.deleteGroove(fileName)`; breadcrumb `Backing library groove deleted`. The
     draft that came from it keeps playing; its origin then names a file that is gone, which Save already treats as Save
     as new… (`ui/screens/backing/CLAUDE.md`: "one whose file sync deleted or renamed is Save as new… instead"). Songs
     are untouched: a song holds its grooves in full (`DeleteGrooveUseCase`'s KDoc: "A song using it keeps its own copy").
   - `isLibraryNameFree(name: String, exceptFileName: String)`: false for a blank or reserved name
     (`ChordProBacking.isReservedName`, which plan 15 of lane F adds and which `withStyleRenamed` then refuses, so a
     rename to `none` would otherwise write nothing and still report success); else true where no other library groove
     has it: `grooveNamed(name, grooves.value)` (`GrooveChoices.kt`, `LibraryFiles.isSameLibraryName`) is null or is the
     groove renamed itself (compared by `fileName`, since two files can share a style name after a sync), so a change
     of case only is allowed. A name that differs only in what the file name drops (`Rock!` beside `Rock`) is free: the
     repository numbers the file (`uniqueName`), nothing is overwritten.
   Sync needs nothing: a deleted file syncs as a deletion, a rename as delete + create (root `CLAUDE.md`).
3. **The row** (`GroovePickerSheet.kt`): `GroovePickerSheet` gains `libraryGrooves: BackingGrooves?` (null in no host
   today; every host passes the `grooves` it already has: `BackingSettingsRow` via `BackingStyleControls`,
   `SectionGroovePicker`, `SungGroovePicker`, `GrooveStartSheet`). On the Yours tab, a row whose
   `choice.origin is GrooveOrigin.Library` gets a trailing three-dot button, the app's `OverflowMenu`
   (`presentation/design-system/.../components/menu/OverflowMenu.kt`; a popup, never a sheet, per the owner's ruling),
   labelled with the existing `backing_actions` ("Groove actions"). `RadioListItem` has no trailing slot: give it an
   optional `trailingContent: (@Composable () -> Unit)? = null` passed to `CampfireListItem`'s own `trailingContent`
   (`presentation/design-system/.../components/RadioListItem.kt`; its other callers pass nothing and are unchanged).
   The button is a child clickable of its own (its own 48 dp target and semantics node), so the row's press still picks
   and a screen reader reaches the button after the row. The button and its two entries are `LibraryGrooveRowMenu.kt`
   (one Composable): **Rename groove** (`rename_groove`, the `ic_rename` icon) and **Delete groove** (new
   `delete_groove`, `ic_delete`, always in the menu as every Delete is). An entry only says which groove is being
   renamed or deleted (`renaming` / `deleting`, a `GrooveChoice?` each, held by `GroovePickerList` outside the
   `LazyColumn`): the sheet and the dialog of steps 4 and 5 are drawn there, not inside the row, since a row is keyed
   by its place in the tab and is disposed when the list changes under it (a rename moving it, a sync adding a groove
   before it). Built-in and From songs rows get no button. Every host passes the same `BackingGrooves` (the view
   model's one), so a rename from song details' or the editor's Starting point picker acts on the Backing screen's
   draft as one from its own picker does; the song in whose context it was opened is not touched (a song holds its own
   copy). A long press still picks, as today.
4. **Rename groove** opens `GrooveNameSheet` (title `rename_groove`, label `backing_groove_name`, the groove's name
   offered selected, confirm `done`, `isNameFree = { grooves.isLibraryNameFree(it, exceptFileName = origin.fileName) }`,
   whose refusal already reads "“%1$s” already exists", and plan 15's `isNameReserved = ChordProBacking::isReservedName`,
   which lane F's plan 15 makes a parameter of `GrooveNameSheet` before this lane starts) over the picker; `onNamed`
   calls `grooves.rename(...)`, nothing where the name is unchanged. The picker stays open; its list follows
   `grooves.choices`, the row moving to its new place in the name order.
5. **Delete groove** opens the app's `ConfirmationDialog` (`presentation/state/.../dialogs/ConfirmationDialog.kt`, as
   `DeleteSetlistConfirmation` uses it): title `delete_groove` ("Delete groove"), text the new
   `delete_groove_confirmation`, worded as the song's and the setlist's questions are (`songs_delete_song_confirmation`,
   `setlists_delete_setlist_confirmation`): "Delete \"%1$s\"? It is removed from your library; songs that play it keep
   their own copy.", confirm `delete`, destructive (the default). Confirm calls `grooves.delete(fileName)`; Cancel leaves
   `Backing library groove delete cancelled`. One groove at a time (nothing deletes in bulk). No undo, as no library
   deletion has one (songs and setlists neither). A row that was marked as played stays in the draft; the tab then says
   it holds none of the meter where it was the last. Sync: the deletion guard needs at least five files of a collection deleted, so one deletion never trips it.
6. **Read only mode**: the song-context pickers are not reachable there (no groove chip, no editor). The Backing screen
   does not read the mode today, and its saves write library grooves too; leave the menu as its saves are and note it
   for the owner in the report rather than gating one write of the screen and not the others. (Plan 50, later in this
   lane, gates them all, this menu included, in `GroovePickerSheet` itself.)
7. **Strings**, English, added to all 15 `strings.xml` (translated, each language following its own
   `songs_delete_song_confirmation`'s wording and quotes): `delete_groove` "Delete groove", `delete_groove_confirmation`
   "Delete \"%1$s\"? It is removed from your library; songs that play it keep their own copy.". Add them next to
   `rename_groove`.
8. **Docs**: `groovePicker/CLAUDE.md` (the Yours rows' menu, in every host), `ui/backing/CLAUDE.md` (`BackingGrooves`'
   rename and delete, the draft following a rename), `ui/screens/backing/CLAUDE.md`'s style picker paragraph.

Checked: 360 × 640 dp with the keyboard up (the rename sheet is its own `TextFieldBottomSheet`, pinning one field), 200 %
font (the button is a 48 dp icon at the row's end, the title wrapping beside it), Hebrew (the row mirrors with the
app), wide window (the picker sheet's width). Order: after the review fix F10 (which changes the same file's search
focus) and the F14 key renames; before plan 39 and plan 41, which edit `BackingSettingsRow.kt` too.

## Tests

- `BackingGroovesTest` (music, commonTest, new: the session built as `BackingSessionTest.fieldSession` builds one,
  `LibraryUseCases` from anonymous fakes of its eight use cases, a `MessageSink` on the test scope): a rename of the
  draft's own groove (from a library origin) renames it in the draft and moves its origin to the renamed file, one undo
  step, a pending edit of its tracks kept; a section's groove from that file follows too; a rename where the draft
  already plays another groove of the new name leaves the draft's text alone; a rename of another groove leaves the
  draft alone; a delete calls the use case with the file name and leaves the draft playing; `isLibraryNameFree` refuses
  another groove's name in any case and `none`, and accepts the groove's own name in another case.
- UI (`tools/screenshots/.../screens/backing/BackingGroovesTest.kt`): save a groove as new, open the picker on Yours,
  open the row's menu (found with `hasAnyAncestor(isDialog())`: the screen's own menu button behind the sheet is also
  "Groove actions"), Rename groove to a new name and see the row renamed and the Groove part's heading follow; then
  Delete groove, confirm, and see the tab's empty line (`backing_groove_yours_empty`) and the groove's file gone from
  the library folder.
