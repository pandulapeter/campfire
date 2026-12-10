<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Run the Backing screen's Text Shortcuts on the whole draft, so that each write lands in the field it belongs to

**Kind:** bug · **Severity:** medium · **Platforms:** all
**Files:** `presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingWholeDraft.kt` (new),
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingTextPane.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingTextEditing.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/chordProField/TypingRequest.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/CLAUDE.md`,
`presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/CLAUDE.md`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingDraftAreas.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/CLAUDE.md`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingDraftAreasTest.kt`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingTextTest.kt`

Plan 05 (Find over both fields) builds on the mirror this plan adds and edits `BackingTextPane.kt`,
`BackingTextEditing.kt`, and `BackingWholeDraft.kt` after it; this plan lands first.

## Problem

The Backing screen's Text view shows the draft in two fields, Groove over Chart (`BackingDraftAreas.split`: the groove
blocks' lines in one, every other line, the header among them, in the other). The editor's Shortcuts rows over them act
on one field only, the one that last held the caret (`BackingTextPane.kt`):

```kotlin
EditorToolbar(
    modifier = Modifier.padding(top = SHORTCUTS_TOP_GAP),
    textFieldState = active.textFieldState,
    …
    typingRequest = active.typingRequest,
)
```

and `rememberBackingTextEditing` starts with `mutableStateOf(BackingDraftAreas.Area.GROOVE)`. Everything the rows do
reads or writes that half of the draft as if it were the whole song:

- **Header buttons in Groove** (Title, Artist, Key, Tempo, Time signature, More details), including pressed right after
  opening Text with no field touched: `TextFieldState.insert` → `insertIntoHeader` finds no header in the groove's text
  and writes a second `{tempo: }` (etc.) there; joined, the draft holds two. The UI test `Text has the song editor’s
  Shortcuts rows and its search and a Shortcuts button writes into the draft` presses Title in exactly that state and
  only asserts `{title:` appears somewhere.
- **Backing → New groove in Groove**: `BuiltInBackingStyles.firstForSong(groove text)` finds no `{time}` (it is in
  Chart) → a 4/4 copy for a 3/4 draft; `newGrooveWritten` sees no song groove line (`styleNameOf` of the groove text) and
  writes a second `{x_campfire_groove: …}`. **Backing → Groove** (`selectSongGroove`) likewise adds a second naming line.
  **In Chart**, Add track (`moveToGrooveForTrack`) finds no groove block and makes a new groove although the draft has
  one, and New groove's free name (`taken = ChordProBacking.stylesIn(text)`) ignores the Groove field's names.
- **The second row in Chart** on a section's `{x_campfire_groove: }` line: `EditorCaretContext.GrooveName(grooves =
  ChordProBacking.stylesIn(text)…)` reads the Chart text, which holds no block, so the draft's own grooves are not
  offered; chord suggestions read no key where the caret is in Groove.
- **A line left in the wrong field**: while typing, the fields are the truth and are never re-split
  (`SyncAreasWithDraft`), so a header line written into Groove, or a groove block into Chart, stays there; then
  `split(settled)` no longer equals the fields and `TextPlayhead.highlightsIn` (`areas.textOf(area).contentEquals(shown)`)
  lights nothing until an undo, a redo, or a pick re-splits.

## Fix

Give the rows a third, unshown `TextFieldState` holding the whole draft (the fields joined) with the caret of the field
that last held it, and split back whatever the rows write into it. Nothing in `EditorToolbar`, its actions, or its caret
context changes: they see a whole song, as in the song editor.

1. `BackingDraftAreas.kt`: add the inverse of `rangeIn`, `fun offsetInDraft(area: Area, offset: Int): Int` (the
   draft's offset of [offset] in [area]'s text: the area line holding it by its line starts, the draft line that area
   line came from, plus the column), keeping a per-area array of draft line indices built in `split`. KDoc in the class's
   voice.

2. New `BackingWholeDraft.kt` in `ui/workbench`: `@Stable internal class BackingWholeDraft(val state: TextFieldState,
   val typingRequest: TypingRequest, …)` and `@Composable internal fun rememberBackingWholeDraft(editing:
   BackingTextEditing): BackingWholeDraft`, plus one effect that keeps it in step (call it from `BackingTextPane`, or
   run it inside `rememberBackingWholeDraft`):
   - `var mirrored: Pair<String, TextRange>?` (what the effect last wrote into `state`, or last took from it).
   - One `LaunchedEffect(editing)` collecting `snapshotFlow { fields + editing.activeArea + the active field's
     selection + state.text + state.selection }`, deciding in this order, so that a write of the rows is never
     overwritten by a focus change that lands in the same frame:
     1. **The rows wrote** (`state`'s text and selection differ from `mirrored`): `areas = BackingDraftAreas.split(text)`;
        in one `Snapshot.withMutableSnapshot`, write each field whose text differs (`writeKeepingSelection`), find the area
        holding the selection's end (`areas.rangeIn(area, selection.end until selection.end)` non-null), set that field's
        selection to the mapped range (collapsed to the end where start and end fall in different areas), and set
        `editing.activeArea` to it; then that field's `typingRequest.reveal()`. `mirrored` = the text and selection as
        taken.
     2. **Else the fields or the caret moved** (typing, a tap, an undo's re-split): `joined = BackingDraftAreas.join(groove,
        chart)`, `selection` = the active field's selection mapped through `split(joined).offsetInDraft(activeArea, …)`;
        where they differ from `state`, `state.edit { replace(0, length, joined); selection = mapped }`, clear
        `state.undoState`'s history (the draft is the one history), and set `mirrored`.
   - `typingRequest`: the rows call `typingRequest.request()` synchronously right after their write, before the effect
     has split it, so it must focus the field that *will* hold the caret. Change `TypingRequest`'s constructor to take
     `fieldFocusRequester: () -> FocusRequester` (`rememberTypingRequest(fieldFocusRequester)` passes
     `{ fieldFocusRequester }`, so the editor and `BackingTextArea` keep their calls); the whole draft's passes
     `{ areaOf(holding state.selection.end, read by split(state.text)).fieldFocus }`. Its own `reveals` has no collector
     (the effect reveals in the field instead, after the selection is there).

3. `BackingTextPane.kt`: `EditorToolbar(textFieldState = whole.state, typingRequest = whole.typingRequest, …)`.
   The formatting keys (`editorFormattingShortcuts`) and the search stay on `editing.active` (the search moves in plan
   05). Update the KDoc ("The rows, the search, and the formatting keys act on the field that last held the caret" → the
   rows act on the whole draft, every write split back into the field it belongs to, the caret following it).

4. `BackingTextEditing.kt`: hold the `BackingWholeDraft` (built in `rememberBackingTextEditing`) if plan 05's menu Find
   needs it there; start `activeArea` on `BackingDraftAreas.Area.CHART` (the song's header and its sections: what the
   rows' first buttons write), and say so in its KDoc ("the groove's at first" → "the chart's at first").

5. Docs: `ui/workbench/CLAUDE.md` (the Text view paragraph: the rows over the whole draft, `BackingWholeDraft`);
   `ui/screens/backing/CLAUDE.md` ("The rows, the search, and the formatting keys act on the field that last held the
   caret (Groove at first, …)" → the rows act on the whole draft, each write landing in its field; the search and the
   formatting keys on the field that last held the caret, Chart at first); `ui/backing/CLAUDE.md`'s "The Text view's two
   areas" (add `offsetInDraft`).

Breadcrumbs: none new (the rows' own actions log as in the editor).

## Tests

- `BackingDraftAreasTest`: `offsetInDraft` inverts `rangeIn` for every offset of both areas of a draft with a header, two
  groove blocks, and a grid, and of a draft whose groove a hand put after the grid.
- `BackingTextTest` (A8's gap): rewrite the Shortcuts test's middle so it asserts where the line lands: right after
  opening Text, with no field touched, press Title and then Tempo (`song_editor_insert_tempo`); `waitForLibrary` on the
  stored draft, then assert it holds exactly one `{title:` and one `{tempo:`, both in the Chart field's text (the node
  `hasSetTextAction() and hasText("{start_of_grid", substring = true)`) and neither in the Groove field's (the field
  holding `{x_campfire_start_of_groove:`).
- `BackingTextTest` (A8's gap): `a section’s groove line in Chart offers the draft’s own grooves`: replace the Chart
  field's grid start with one carrying `{x_campfire_groove: }` on the next line, put the caret inside its value
  (`performTextInputSelection(TextRange(offset))`), and wait for a second-row button named after the draft's groove
  (`BackingDraftReading(storedBackingDraft()!!).style!!.name`).
- `BackingTextTest`: `Backing → New groove from Chart writes the new groove into the Groove field`: tap into the Chart field, then the rows' Backing
  menu (labelled `Res.string.backing`, `BackingMenuInsertion.kt`) → New groove (`backing_new_groove`); the
  Groove field then holds two `{x_campfire_start_of_groove:` lines and the Chart field none, and the stored draft one
  `{x_campfire_groove:` naming line.

Run `./gradlew :presentation:music:desktopTest :presentation:song-view:desktopTest` and
`:tools:screenshots:test --tests '*BackingTextTest*' --tests '*Editor*'` (the editor's typing requests go through the
changed `TypingRequest`); compile `:app:desktop:compileKotlin` and `:app:web:compileKotlinWasmJs`.
