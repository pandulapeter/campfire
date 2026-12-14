<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation — ui/chart

A chord chart's controls: the chord lane (`BackingChordLane`, a chart of a draft's labelled grids), its section and bar
sheets, and the edits they write, shown by the Backing screen's chart part (`ui/screens/backing`, which wires them to
its draft and player) and the song editor's Visual pane (`ui/visual`).

- **The lane** (`BackingChordLane`), a chart of the draft's sections, each a labelled grid (`ChordProGridSections`,
  `ChordLane`), played one after another: its name over its bars, a row per written line, a bar per cell, wrapping, then
  Add bar after its last (holding the chord the section ends on; a fifth bar starts a row, as a chart prints). Repeat
  signs are drawn on a bar's edges; `%` signs and voltas stay as written. Chords drawn in the reader's notation, written
  in the standard one.
- **A section's head** (in the raised pill song details heads a section by: its label, else "Section 2"; the times it
  plays, the pass heard while it plays; under the pill a style it plays other than the song's, and its own tempo and
  time signature, "90 BPM · 3/4", starting on the bars' keyline, under the drag handle) is no button: its pencil, right after the pill in a window of any width, opens its
  sheet.
- **A section's sheet** (`BackingSectionSheet`, nothing to save): its name first, a field typed into in place
  (`SectionNameField`: written as typed, a run of typing one undo step, the reserved `none` marked and never written),
  then the section kinds as chips under it (`ui/sections`' `SectionKindChips`), quick fills writing the kind's name as
  the label in the reader's language, since a label is the player's words; every part keeps playing what it did
  (`:libs:chordpro`'s `withPlaysKept`). The shared picker (`SectionPickerSheet`) stays only where a name is asked before
  anything is written (Add section's Other, Add bars, Add backing's `NewBarsNameSheet`). **A grid has no kind**: its label is the name where one is typed, else the kind's, and a kind is read
  back from a label that is a kind's name, localized or English (`sectionKindOf`); Who it’s for (a song only:
  `ui/visual`'s `VisualPartPlayers` on its start line, at once, `Backing section players set`, and the head named for
  the instrument, `sectionTitleOf`); Show in the song (a song only); its
  **Tempo and time signature** (`SectionTimingControls`: the song's `TempoStepper`, highlighted while the tempo is its
  own, its reset going back to the one in force before it, and a pill opening the shared `TimeSignaturePicker`, a pick
  of the one before it taking its own away; the opening section's are the song's, plain, with no reset, a meter picked
  there refitting styles as the song's meter pill does), written as the `{tempo}` and `{time}` lines before its grid
  (`ChordProSectionTimings`, which keeps every other section in its own), before the Style, since the meter decides the
  styles offered; its chords Half as long and Twice as long (`SectionLengthControls`, the tempo untouched; a refusal
  disables its pill and says why under them); its Style, a pill naming it or the song's (Automatic where the song's is
  of another meter), opening the caller's picker (the styles of its meter); the times it plays, 1 to 4 (its own where more), written as repeat
  signs, or a line where its repeats are written in its bars; Duplicate, Move up, Move down, and Remove while another
  section is left (on the Visual pane a grid moves with the part of the song holding it). The sheet follows a moved
  section.
- **A section is dragged** by the handle at its head's start or a long press on its name, while another is left, lifted
  as a setlist's row is but slower (its whole card changes tone, `DraggedSection`), felt as it lifts, passes a section,
  and drops; the move is written on the drop, one edit, the sections passed each one place back. Held near the page's
  top or bottom, the page scrolls under it (the setlists' threshold and speed, `SectionDragScroll`), the section staying
  under the finger.
- **Add section** (under the last; Add bars on the Visual pane) is a dropdown of the kinds' names and Other (the same
  picker); a new section is four bars of the chord the lane ends on.
- **A song's sections** (the editor's Visual pane) are drawn and edited by `ui/visual`, which reuses the lane's section
  for a grid (`LaneSection`), its drag (`ReorderableSections`), and a lyric section's backing (`SungSectionContent`):
  Played over (No backing, writing `none` where a hidden grid's label would bind the part otherwise, then the grids a
  name finds, matching ones first and marked, then close ones saying how many chords differ, `sungChoicesOf`, then the tabs a label finds, "Tab · Riff", matching ones
  first, `sungTabChoicesOf`, picked by kind and number, `SungTarget`, a tab never folded), then the ABC tunes a name
  finds, "Tune · Theme" (`sungTuneChoicesOf`, `ChordProSungSections.tuneNamesOf`, never marked matching: only the
  tune's performance could tell), Times and Style while sung over one, Add backing where
  it has chords and plays nothing (`ui/visual`'s rules). Its parts are `SongPart`s (`songPartsOf`), named as the song
  view names its sections, numbered whatever the reader's setting (`sungPartTitlesOf`; an unnamed paragraph by its first
  words), lit with the pass heard (`litSungOf`). An edit the chart offers rather than makes is a `SuggestionRow` (a
  quiet line and its button): a grid's chords some lyric parts have (`SungSuggestionRow`), Add backing to every section.
- **Words**: here, in the Visual pane, and in their sheets a chart is made of bars, and a part is "played over the bars
  of" one, never "sung" (not every part is sung); "grid" is left to Text's Shortcuts, the reader, and the format. The
  code and the format keep "sung over" (`x_campfire_over`). No colour links a grid to its sections: text says which.
- **A grid's title** (`sectionTitleOf`) is its label, else the song section holding it as the song names it (the first
  unlabelled grid there only, `gridTitlesOf`; a draft's grids have none), else "Section N": on its head, its sheet, the
  suggestion, the "Played over" note, and the sung-over sheet's rows (`SungChoice.title`; `name` is written)
  alike.
- **A grid's head names the parts played over it**, shown or hidden ("Heard under Verse 1, Chorus", each a link to the
  part, `HeadNote`), as a part's note names the grid it is played over ("Played over Intro", `ui/visual`).
- **A hidden grid's head** has an eye crossed out, "Hidden in the song" (`backing_hidden_note`; `backing_hidden`
  stays Text's action), and "Not heard under any part yet" where nothing is; its sheet's Show in the song (a
  song only, `isShown`) says when off that it is heard only under the parts played over it. Its play chip plays the song
  from the first bar it is heard under a part played over it; one heard nowhere has none. While a part played over it is
  heard, it shows the part played through its bars as at a place of its own: the bar lit, the head filling and showing
  stop, and dimmed once played for the last time (`ChordLane`'s heard bars); a shown grid shows nothing then, the part
  showing it.
- Removing a section's last bar removes the section (never the lane's last bar).
- **A bar is as wide as its names** (`laneBarLayoutOf`): at least 72 dp, wider for parts, halves, and longer names; only
  one wider than a row shrinks its text (to ¾), then wraps it. A name is never ellipsized.
- **The bar lit is the one heard**: the beat's `accompanimentBar` round the heard bars of every section, matched by the
  grid, `line`, and `bar` (`litBarOf`), so a repeat lights its written bars on every pass; its section's head is lit
  with it (`litPassOf` counting a repeated section's pass). As on song details, the bar fills like a progress bar
  through its parts by the beat (`songView`'s `GridBarProgress`, `laneBarFillEndOf`), the head's name as evenly through
  the section's passes by that fill (`progressOf`, `sectionPlayProgress`), and what the loop has played is dimmed
  (`dimmedOncePlayed`): a bar after its last pass while its section has bars ahead, else the whole section; stopping
  fades it all back.
- **A bar's sheet** (`BackingBarSheet`, nothing to save): the bar's parts (1 to 4), the part picked, its halves (`C~G`),
  its chord (`ChordPicker`), Repeat bar, and Remove while another bar is left. Only what a grid can say: a half held is
  written out (the second joins the part into the first's chord, the first takes the chord before's name). More parts
  hold the chords where they started, fewer keep those starting a part (`ChordLaneEdits.kt`).
- **The chord picker** (`ChordPicker`, the bar sheet's and the Visual pane's lyric chord sheet's): Suggestions
  (`:libs:chordpro`'s `ChordSuggestions`, in the song's `{key}` else the one inferred), a tap writing the chord and
  closing the sheet: a place, a chord, done; then under "Build a chord" Previous chord (a bar's part where a chord
  sounds before it) and the roots, a tap writing and staying; the qualities, the eight a chart plays most, then More
  (unfolded where the chord's is among the rest) and Bass ending that row, Bass unfolding No bass and the roots (a grid cell holds a slash chord as a lyric does; a new root drops the bass, a new
  quality keeps it); last a chord typed in the reader's notation, read as the Chords tab's search reads one, the field's
  check button or Enter writing it and closing the sheet, an unreadable name marked. The caret starts in it, and comes back to it after a chip
  picked, only with a hardware keyboard (`LocalShowsShortcutHints`), never raising a touch keyboard. A chord name drawn
  alone (a chip, a sheet's title) is in a left-to-right isolate (`chordLabelOf`), so `E♭` never reads `♭E` in a Hebrew
  interface.
- Breadcrumbs: a bar added, repeated, removed, or divided, a part halved or joined, a chord picked (`: suggested`,
  `: typed`) or held, a typed name refused; a section added, renamed, duplicated, moved, dragged, removed, shown, or
  hidden, and the times it plays, never its name; a part sung over a grid (none, matching, other), its times, its
  style, and a suggestion taken (how many parts).
