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
sheets, and the edits they write. The Backing screen's chart part shows them today (`ui/screens/backing`, which wires
them to its draft and player); they live here so that an interactive editor of a song's grids can reuse them.

- **The lane** (`BackingChordLane`), a chart of the draft's sections, each a labelled grid
  (`ChordProGridSections`, `ChordLane`), played one after another: its name over its bars, a row per written line, a
  bar per cell, wrapping, then Add bar after its last (holding the chord the section ends on; a fifth bar starts a row,
  as a chart prints). Repeat signs are drawn on a bar's edges; `%` signs and voltas stay as written. Chords drawn in the
  reader's notation, written in the standard one.
- **A section's head** (its label, else "Section 2"; the times it plays, the pass heard while it plays; under them a
  groove it plays other than the song's, and its own tempo and time signature, "90 BPM · 3/4") is no button: its
  pencil, at the same place on every card, opens its sheet (`BackingSectionSheet`, nothing to save): the section kinds as chips (`ui/sections`' `SectionKindChips`),
  the kind's name written as the label in the reader's language, since a label is the player's words, and Other, the
  shared picker (`SectionPickerSheet`) on a name of the player's own. **A grid has no kind**: its label is the name
  where one is typed, else the kind's, and a kind is read back from a label that is a kind's name, localized or
  English (`sectionKindOf`); Show in the song (a song only); its **Tempo and time signature** (`SectionTimingControls`:
  the song's `TempoStepper`, highlighted while the tempo is its own, its reset going back to the one in force before it,
  and a pill opening the shared `TimeSignaturePicker`, a pick of the one before it taking its own away; the opening
  section's are the song's, plain, with no reset), written as the `{tempo}` and `{time}` lines before its grid
  (`ChordProSectionTimings`, which keeps every other section in its own), before the Groove, since the meter decides
  the grooves offered; its Groove, a pill naming it or the song's, opening the caller's picker (the grooves of its
  meter); the times it plays, 1 to 4 (its own where more),
  written as repeat signs, or a line where its repeats are written in its bars; Duplicate, Move up, Move down, and
  Remove while another section is left (no Move and no drag on the editor's Backing pane, whose song keeps its order). The sheet
  follows a moved section. **A section is dragged** by the handle at
  its head's start or a long press on its name, while another is left, lifted as a setlist's row is but
  slower (its whole card changes tone, `DraggedSection`), felt as it lifts,
  passes a section, and drops; the move is written on the drop, one edit, the sections passed each one place back.
  Held near the page's top or bottom, the page scrolls under it (the setlists' threshold and speed, `SectionDragScroll`),
  the section staying under the finger.
  **Add section** (under the last) is a
  dropdown of the kinds' names and Other (the same picker); a new section is four bars of the chord the lane ends on.
- **A song's chart is its parts in order** (`SongChartParts`, the editor's Backing pane only): each lyric section (`chartPartsOf`, by
  `gridsBefore`; a recall left out, as it plays and is edited as its chorus) is a row (`SungPartRow`) named as the song
  view names it, numbered whatever the reader's setting (`sungPartTitlesOf`; an unnamed paragraph by its first words),
  over "Sung over Intro" or "No backing" and its own groove, its times beside the name, lit with its pass while heard
  (`litSungOf`). The whole row opens its sheet (`SungSectionSheet`): Sung over (No backing, then the grids a name finds,
  matching ones first and marked, `sungChoicesOf`), Times and Groove while sung over one, Bars of its own where it has
  chords (a hidden grid named for it, a bar per chord, sung by it and every part of its chords with no backing). Above
  the parts, a line per grid some parts with no backing match first, one press singing them over it.
- **A hidden grid's head** has an eye crossed out, "Not shown in the song", and "Nothing is sung over it" where nothing
  is; its sheet's Show in the song (a song only, `isShown`) says when off that it plays only under the parts sung over it.
- Removing a section's last bar removes the section (never the lane's last bar).
- **A bar is as wide as its names** (`laneBarLayoutOf`): at least 72 dp, wider for parts, halves, and longer names;
  only one wider than a row shrinks its text (to ¾), then wraps it. A name is never ellipsized.
- **The bar lit is the one heard**: the beat's `accompanimentBar` round the heard bars of every section, matched by
  the grid, `line`, and `bar` (`litBarOf`), so a repeat lights its written bars on every pass; its section's head is lit
  with it (`litPassOf` counting a repeated section's pass).
- **A bar's sheet** (`BackingBarSheet`, nothing to save): the bar's parts (1 to 4), the part picked, its halves
  (`C~G`), its chord (`BarChordPicker`: Previous chord, the keys as the Chords tab spells them, its qualities), Repeat
  bar, and Remove while another bar is left. Only what a grid can say: a half never holds; slash chords are kept, not
  offered. More parts hold the chords where they started, fewer keep those starting a part (`ChordLaneEdits.kt`).
- Breadcrumbs: a bar added, repeated, removed, or divided, a part halved or joined, a chord picked or held; a section
  added, renamed, duplicated, moved, dragged, removed, shown, or hidden, and the times it plays, never its name; a part
  sung over a grid (none, matching, other), its times, its groove, its bars of its own (how many parts sung over them),
  and a suggestion taken (how many parts).
