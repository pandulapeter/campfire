<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Search both fields of the Backing screen's Text view as one draft in Find and Find and replace

**Kind:** bug · **Severity:** medium · **Platforms:** all
**Files:** `presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingWholeDraft.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingTextEditing.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingTextArea.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingTextPane.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/CLAUDE.md`,
`presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/CLAUDE.md`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingTextTest.kt`

Follows plan 04, which adds `BackingWholeDraft` (the whole draft as an unshown `TextFieldState`, kept in step with the
two fields both ways, a write into it split back into the fields with the caret following) and edits the same three
workbench files. Drop this plan if plan 04 is not landed.

## Problem

The Text view's Find and Find and replace (the menu's entries, Ctrl / Cmd + F and R) search one field: each
`BackingTextArea` has a search of its own (`rememberEditorSearch(textFieldState = textFieldState, text = fieldText)` in
`BackingTextArea.kt`), and `BackingTextEditing` opens the active one's:

```kotlin
private fun open(mode: EditorSearchMode) {
    println("Backing text search opened: ${mode.name.lowercase()}")
    active.search.open(mode)
}
```

`activeArea` starts on Groove, so Find for "Am" right after opening Text finds nothing though the chart is full of it;
Replace all misses every occurrence in the other field (a groove renamed by hand: its `label="…"` is in Groove, the
`{x_campfire_groove: …}` lines naming it in Chart); and the sheet does not say which field it searches. (Plan 04 starts
`activeArea` on Chart, which only moves the blind spot to Groove.)

## Fix

One search over the whole draft, its matches drawn in whichever field holds each:

1. `BackingWholeDraft.kt`: hold `val search: EditorSearch = rememberEditorSearch(textFieldState = state, text = <the
   state's text as a derived State<String>>)`, and add `fun highlightsIn(area: BackingDraftAreas.Area):
   SearchHighlights?`: the search's `highlights` with each match kept only where `areas.rangeIn(area, start until start +
   length)` maps it (areas = `BackingDraftAreas.split(state.text)`, remembered per text), its start moved to the area's
   offset, and `currentIndex` the current match's place among those kept, `-1` where it is in the other field
   (`ChordProTextField` reads it with `getOrNull`, so that field neither marks nor scrolls to one). A selection the search
   makes (`EditorSearch.select`, Find next, Replace) is a change of `state`'s selection, which plan 04's effect already
   carries into the field holding it, revealing it there; Replace and Replace all are writes into `state`, split back the
   same way.
2. `BackingTextArea.kt`: drop the per-field `search` (and its `rememberEditorSearch`).
3. `BackingTextEditing.kt`: `open(mode)` opens the whole draft's search (`whole.search.open(mode)`); the KDoc's "their
   searches" → one search over both.
4. `BackingTextPane.kt`: each `ChordProTextField` gets `searchHighlights = { whole.highlightsIn(area.area) }` and
   `searchSheetTop = { whole.search.sheetTop }`; one `EditorSearchSheet(search = whole.search, onDismiss = { close; focus
   the field holding state's selection })` in place of the per-field one. The KDoc: the search over the whole draft.
5. Docs: `ui/workbench/CLAUDE.md` (the Text view: one search over both fields) and `ui/screens/backing/CLAUDE.md` (Find
   and Find and replace search the whole draft; "The rows, the search, and the formatting keys act on …" → only the
   formatting keys act on the field that last held the caret).

Breadcrumbs: `Backing text search opened: …` stays as it is.

## Tests

`BackingTextTest`:
- `Find searches the chart from the groove’s field`: open Text, tap into the Groove field, open Find from the menu, type
  a stretch only the starting grid holds (`| C .`, from `BackingDraftText.STARTING_GRID`; a bare `C` also matches the
  groove's directive names, the search ignoring case), and wait until the Chart field's
  `SemanticsProperties.TextSelectionRange` is a non-collapsed range over it.
- `Replace all reaches both fields`: on a draft whose groove is named in both fields (the starting draft's groove: its
  `label="…"` in Groove, its `{x_campfire_groove: …}` in Chart), Find and replace its name with `Renamed`, Replace all;
  `waitForLibrary` until the stored draft holds `Renamed` in both lines and the old name nowhere.

Run `./gradlew :tools:screenshots:test --tests '*BackingTextTest*'` and `:presentation:song-view:desktopTest`; compile
`:app:desktop:compileKotlin`.
