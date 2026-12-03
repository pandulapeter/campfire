<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Read a grid's strum strokes aloud as "down", "up", and "muted" rather than as arrow characters

**Kind:** accessibility  ·  **Severity:** low  ·  **Platforms:** all
**Files:**
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/model/ChordProLine.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/syntax/GridStrums.kt`,
`gradle/compose-stability.conf`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/syntax/GridStrumsTest.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/songLayout/GridBars.kt`,
`presentation/song-view/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/songLayout/GridBarsTest.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/songView/GridLineDescription.kt`,
`presentation/song-view/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/songView/GridLineDescriptionTest.kt`,
`presentation/resources/src/commonMain/composeResources/values/strings.xml` and the 13
`values-{hu,ro,de,es,fr,it,he,pt,pl,cs,sk,uk,nl}/strings.xml`,
`libs/chordpro/CLAUDE.md` (the strum-row bullet, line 69; plan 01 edits lines 19–20 of the same file earlier in the lane)
**Challenged:** amended — `GridToken.Strum` carries the strokes *instead of* the drawn arrows (one list, the model
saying what a stroke is), the arrows drawn by `GridBars`; `GridBarsTest` and `GridStrumsTest` named (both compare the
tokens and segments by equality and break); no other constructor call exists. Lane P touches none of these files.

## Problem

A strum row (`|S dn~up |`, `GridStrums`) is parsed into `GridToken.Strum(text, arrows)`. `arrows` holds drawn
characters taken from the private `MarkupSymbols` (`GridStrums.arrowOf`: `u…` → `↑`, `d…` → `↓`, `x` → `×`, an empty
stroke `.` inside a `~` cell → `""`). `GridBars.segments` puts them into the same segment as chord names:

```kotlin
is GridToken.Strum -> add(GridSegment.Chord(names = cell.arrows, beats = 1))
```

and `gridLineDescription` (`songView/GridLineDescription.kt`) reads every `GridSegment.Chord` as names:

```kotlin
is GridSegment.Chord -> "${segment.names.joinToString(" ")}, ${words.beats(segment.beats)}"
```

So `|S dn up x . |` is read as "↓, 1 beat, ↑, 1 beat, ×, 2 beats". Screen readers say this as "downwards arrow, 1 beat,
upwards arrow, 1 beat, multiplication sign, 2 beats", and a `dn~.` cell leaves a stray space. Verified: the stroke
grammar (`strokeRegex = (up?|dn?)x?[as]?\+?|x`) admits accents (`+`), arpeggio (`a`), and staccato (`s`) variants, but
the drawing keeps only the direction or the mute (`arrowOf` reads the first character). The description should say
what is drawn: down, up, or muted.

## Fix

1. **Model** (`ChordProLine.kt`): a strum cell says what each stroke *is*, not how it is drawn (the module's rule,
   `libs/chordpro/CLAUDE.md`: "It says what a thing is, never how it looks"). Add
   `public enum class GridStroke { DOWN, UP, MUTED }` (in `model/`, beside `GridToken`, with a KDoc) and **replace**
   `Strum.arrows: List<String>` by `val strokes: List<GridStroke?>`, one per stroke of the cell, null for an empty one
   (`.` inside a `~` cell). `arrows` is read only by `GridBars` and `GridStrumsTest`, so nothing else changes; the
   `GridToken.Strum` usages elsewhere (`PrintGridRows`, `LayoutBudget`, `CorpusScore`, `AbcGridTest`,
   `ChordProSerializer`) read `text` only. `GridStrums.arrowOf` becomes `strokeOf` (`'u'` → `UP`, `'d'` → `DOWN`, `'x'` →
   `MUTED`, else null) and `GridStrums` no longer needs `MarkupSymbols`. List
   `com.pandulapeter.campfire.chordpro.model.GridStroke` in `gradle/compose-stability.conf` (`ComposeStabilityListTest`
   fails until it is).

   Why an enum rather than something smaller: whatever names the stroke must cross from `:libs:chordpro` to the
   description in `:presentation:song-view`; making the arrow characters public instead would have the description
   compare drawn glyphs, which is how-it-looks leaking into meaning. Replacing `arrows` (rather than adding a second
   list beside it) keeps it one list that cannot disagree with itself.
2. **Segment** (`GridBars.kt`, 169 lines): give `GridSegment.Chord` `val strokes: List<GridStroke?>? = null`. A
   `GridToken.Strum` becomes `GridSegment.Chord(names = cell.strokes.map { it.arrow }, strokes = cell.strokes, beats = 1)`,
   with a private `GridStroke?.arrow` in `GridBars.kt`: `DOWN` → `"↓"`, `UP` → `"↑"`, `MUTED` → `"×"`, null → `""` (the
   characters `MarkupSymbols` maps `arrow-down`, `arrow-up`, and `arrow-mute` to, which the bundled fonts draw). The
   drawing (`gridSegmentLabel`, `GridLinePainting`, `PrintGridRows`) keeps using `names`. Update the KDoc ("…or a strum
   row's arrows, [strokes] saying what each is").
3. **Description** (`GridLineDescription.kt`): `GridLineWords` gains `down`, `up`, and `muted`, read in
   `rememberGridLineWords` like the others (added to its `remember` keys). A segment with `strokes` is read as its
   strokes in words, the empty ones left out, joined by a space, then the beats: `"down up, 1 beat"`. One whose strokes
   are all empty reads as `words.held` (cannot come from the parser, which refuses an all-empty cell, but keeps the
   function total).
4. **Strings**, after `song_details_grid_repeat_two_bars` in `values/strings.xml`:

   ```xml
   <string name="song_details_grid_stroke_down">down</string>
   <string name="song_details_grid_stroke_up">up</string>
   <string name="song_details_grid_stroke_muted">muted</string>
   ```

   Translate each properly into all 13 other languages in the same commit (`hu`, `ro`, `de`, `es`, `fr`, `it`, `he`,
   `pt`, `pl`, `cs`, `sk`, `uk`, `nl`), as a guitarist would name a down-stroke, up-stroke, and muted (chucked) strum in
   that language, lowercase as the neighbouring grid strings are (e.g. German "ab", "auf", "gedämpft"; Hungarian "le",
   "fel", "tompított"; check each against its neighbours' style: `song_details_grid_held` is "gehalten", "kitartva").
   None names an input device. Read the `code-style` skill's string rules first.
5. `libs/chordpro/CLAUDE.md`: extend the strum-row bullet with "each stroke is a `GridStroke` (down, up, muted), what
   it is rather than how it is drawn; the song view draws the arrows and reads the words".

## Tests

- `GridStrumsTest` (`libs/chordpro/src/commonTest/.../syntax/`): rewrite the expected tokens of
  `a strum row is arrows and the chords among them` (rename it `… is strokes …`) with strokes:
  `Strum("dn~up", listOf(DOWN, UP))`, `Strum("~u+", listOf(null, UP))`, `Strum("x", listOf(MUTED))`,
  `Strum("dxs+", listOf(DOWN))`, `Strum("u", listOf(UP))`. Add `a strum row's strokes are down, up, and muted`: parse
  `|S dn+ ux~. x |` and check the strokes are `[DOWN]`, `[UP, null]`, `[MUTED]`.
- `GridBarsTest` (`.../songLayout/`), `a strum row lines up with the chords over it…`: the expected segments now carry
  their strokes (`GridSegment.Chord(listOf("↓"), 1, strokes = listOf(DOWN))`, and `listOf("↑", "")` with
  `listOf(UP, null)`); the `chord(...)` helper stays for chord cells.
- `GridLineDescriptionTest`: build `words` with `down = "down", up = "up", muted = "muted"` and add
  `a strum row is read as strokes in words`: `described("|S dn up~dn x . |")` equals
  `"down, 1 beat, up down, 1 beat, muted, 2 beats"`. Add `an empty stroke in a cell is not read`:
  `described("|S dn~. |")` equals `"down, 1 beat"`.
