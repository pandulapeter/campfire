<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Say "bars" for what a part is sung over, name hidden bars as such, and cut each explanation of them to one short line

**Kind:** ux (wording)  ·  **Severity:** medium  ·  **Platforms:** all
**Files:**
all 15 `presentation/resources/src/commonMain/composeResources/values*/strings.xml`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/chart/LaneSection.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/chart/SungSectionContent.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/SungGroovePicker.kt`,
`presentation/feature-song-details/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/SongGroovesHost.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/chart/CLAUDE.md`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/visual/CLAUDE.md`,
`presentation/feature-song-details/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/CLAUDE.md`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/EditorBackingSungTest.kt`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/EditorVisualWithoutBackingTest.kt`
**Challenged:** amended — `backing_grids_groove` is also two Text view Shortcuts labels (`BackingMenuInsertion.kt`, `CaretContextInsertions.kt`), where "Groove of its bars" has no referent and the plan's own rule keeps "grid", so it keeps its text there and a new `backing_bars_groove` serves the sheets and song details; `backing_sung_over` is translated as each locale's identical `chart_from_chords_shared`; the strings comment is updated directly (F14 has landed).

## Problem

After Chart from chords on Home on the Range (Show the chart off), the Visual pane shows two parts both titled "Verse 1":
the hidden bars, under "Not shown in the song", and the verse, under "Sung over Verse 1"
(`/private/tmp/claude-501/s/645932374384/scratchpad/ux/p3-light-01-visual-after-chart.png`,
`/private/tmp/claude-501/s/645932374384/scratchpad/ux/e-plain-08-chart-created.png`). Nothing says the first is a set of
bars and the second a part with words, and the sheets explain them in long sentences that switch nouns: the Chart part
and its "Add bars" / "Bars of its own" / "Sung over the bars of %1$s" say chart and bars, while the sheets say "grid"
(`/private/tmp/claude-501/s/645932374384/scratchpad/ux/p3-light-06-sung-sheet-2.png`: "Grid’s groove", "A grid of this
part’s chords, not shown in the song, which this part and every other part with the same chords and no backing are sung
over."; `/private/tmp/claude-501/s/645932374384/scratchpad/ux/e-plain-06-chart-from-chords.png`: "Off, the parts with
the same chords share one grid of bars, not shown in the song, which they are sung over.";
`/private/tmp/claude-501/s/645932374384/scratchpad/ux/p3-light-03-hidden-grid-sheet.png`: "Neither drawn nor played by
itself: it plays only under the parts sung over it.").

The strings already favour **chart** for the whole (the "Chart" part, Chart from chords, Chart from a song) and **bars**
for what it is made of (`visual_add_bars`, `backing_own_bars`, `chart_from_chords_shared`, `backing_add_bar`). "Grid"
is the file format's word: it stays on the Text view's Shortcuts and problem marks (`song_editor_section_grid`,
`field_problem_*`), in song details' reader (`song_details_grid_*`), the print (`print_chords`), and the docs.

## Fix

The rule: in the Backing screen, the song editor's Visual pane, and their sheets, a chart is made of **bars**, and the
bars a part is sung over are named so; "grid" is left to Text, the reader, and the format. Change these English strings
in `values/strings.xml`, and retranslate the other 14 locales in the same commit (the `code-style` skill: read each
locale's file as the skill says, keep each language's own word for "bars" as its `backing_add_bar` / `visual_add_bars`
already use it):

| Key | Now | New |
| --- | --- | --- |
| `backing_sung_over` | Sung over %1$s | Sung over the bars of %1$s |
| `backing_hidden_note` (new; see below) | (was `backing_hidden`'s text on the head) | Hidden bars, played only under the parts sung over them |
| `backing_hidden_unsung` | Nothing is sung over it | No part is sung over them yet |
| `backing_show_in_song_off` | Neither drawn nor played by itself: it plays only under the parts sung over it. | Off, these bars are hidden and play only under the parts sung over them. |
| `backing_own_bars_description` | A grid of this part’s chords, not shown in the song, which this part and every other part with the same chords and no backing are sung over. | Hidden bars of this part’s chords, shared by every part with the same chords and no backing. |
| `chart_from_chords_hidden` | Off, the parts with the same chords share one grid of bars, not shown in the song, which they are sung over. | Off, the bars stay hidden, and parts with the same chords share them. |
| `backing_bars_groove` (new; see below) | (was `backing_grids_groove`'s text in the sheets) | Groove of its bars |
| `chart_from_chords_suggestion` | A chart of bars for the backing can be made from this song’s chords. | Make a backing chart from this song’s chords. |

- **`backing_hidden` keeps its text** ("Not shown in the song"): besides the hidden bars' head it is a Shortcuts
  action on Text (`BackingMenuInsertion.kt`, `CaretContextInsertions.kt`), which hides the grid at the caret, and the
  new note would not read as an action. Add `backing_hidden_note` beside it (all 15 locales) and use it in
  `LaneSection.kt`'s `hiddenNotesOf`:

  ```kotlin
  private fun hiddenNotesOf(isUnsung: Boolean) = listOfNotNull(
      stringResource(Res.string.backing_hidden),
      stringResource(Res.string.backing_hidden_unsung).takeIf { isUnsung },
  )
  ```

  becomes `backing_hidden_note` in the first line.
- **`backing_grids_groove` keeps its text** ("Grid’s groove") for the Text view, where "grid" stays: it is the Backing
  Shortcuts menu's action (`BackingMenuInsertion.kt`, beside "Sung over" and "Not shown in the song", where "its bars"
  would name nothing) and the groove name caret's fallback (`CaretContextInsertions.kt`, beside "Song’s groove"). Add
  `backing_bars_groove` "Groove of its bars" beside it (all 15 locales) and use it in the three places that name the
  default of a lyric part's groove next to that part: the sung sheet's groove pill (`SungSectionContent.kt`), the
  sung-part groove picker's first row (`SungGroovePicker.kt`, `defaultGrooveTitle`), and song details' row in a lyric
  section's grooves sheet (`SongGroovesHost.kt`).
- `backing_sung_over` becomes word for word the existing `chart_from_chords_shared` ("Sung over the bars of %1$s"):
  in each locale copy that locale's `chart_from_chords_shared` text, so the two read alike everywhere (Hungarian, for
  one, already words it "%1$s ütemei kísérik", the name first). The two keys stay apart (one is a pane's note, the
  other Chart from chords' row).
- Update the comment above `backing_sung_over` in `values/strings.xml`: its example "Sung over Intro" becomes "Sung over
  the bars of Intro" (the review fix F14 has already landed there).
- Docs: `ui/chart/CLAUDE.md` (its hidden grid's head bullet quotes "Not shown in the song" and "Nothing is sung over
  it"), `ui/visual/CLAUDE.md`, and `ui/screens/songDetails/CLAUDE.md` (its grooves sheet bullet quotes "Grid's groove"
  for a lyric section), where they quote a changed text (grep each old English text). `ui/chordProToolbar/CLAUDE.md`
  keeps "Grid's groove" and "Not shown in the song": Text's labels do not change.

Not changed: "Times played" with "Auto (1)" (the automatic count, as the Backing screen's section sheet has it), and the
parts' own names (plan 40 names unlabelled grids).

Checked: each new text is no longer than the old one except `backing_sung_over` (+12 characters), a head's note line
under the pill that wraps (`SectionHead`'s notes) at 360 dp, 200 %, and in Hebrew. No text is built from fragments
(each is one sentence with at most one name in it), none is a count (no plural), and none lists three things. Shared with plan 35 (adds a string
beside `chart_from_chords_suggestion`), plan 36 (adds strings), plan 43 (counts on the shorter
`chart_from_chords_suggestion`), and plan 39 (no string change): only distinct lines of `strings.xml`.

## Tests

UI tests read strings by key, so a changed text breaks none. Change the head-note assertions from `backing_hidden` to
`backing_hidden_note`: `EditorBackingSungTest` ("The hidden grid is not marked on the chart.", "The bars of its own are
not on the chart.", and the wait for it to go) and `EditorVisualWithoutBackingTest` ("A hidden grid's note was
shown."), and `EditorBackingSungTest`'s sung sheet groove pill lookup (`hasText(string(Res.string.backing_grids_groove))
and hasClickAction() and inSheet`) to `backing_bars_groove`. `EditorVisualWithoutBackingTest`'s `backing_groove` checks
are another key, untouched. No new test: wording.
