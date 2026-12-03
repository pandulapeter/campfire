<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Keep a section whole around a `{chord}` diagram that draws nothing, and keep later folds' keys around one that draws

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all
**Files:**
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/songLayout/SectionGroups.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/songView/model/SongRenderSections.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/print/PrintLayout.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/print/PrintRows.kt` (one argument,
the recall),
`presentation/song-view/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/songLayout/SectionGroupsTest.kt`,
`presentation/song-view/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/songView/model/RenderSectionsTest.kt`,
`presentation/song-view/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/print/PrintLayoutTest.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/songView/model/CLAUDE.md`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/print/CLAUDE.md` (only if it
describes diagram groups)
**Challenged:** amended — a continuation after a timing or a diagram is numbered by its place among the section's
continuations that follow either, so its `~n` no longer depends on which of the two cut in this mode (the diagrams
switch); a recalled chorus joins over its diagrams, which it never draws, on screen and in the PDF; existing tests
checked (none breaks).

## Problem

Since 4987a6726 the parser turns a `{chord: Am}` into a `ChordProBlock.ChordDiagram` added with `section.addBlock`
(`ChordProParser`, `ChordProSectionBuilder.addBlock`), which cuts the running section in two (`isCut = type != null &&
hasContentLine`) and makes the rest a continuation. Before that commit a `{chord}` added no block, so the section was
one.

`joinCutSections` (`songLayout/SectionGroups.kt`) joins a section over comments, breaks, transpositions, and (where not
shown) timings, never over a diagram:

```kotlin
private fun ChordProBlock.isSectionCut() = this is ChordProBlock.Comment || this is ChordProBlock.Break || this is ChordProBlock.Transpose
```

and `toRenderSections` (`songView/model/SongRenderSections.kt`) draws the diagram group only where some place resolves:

```kotlin
is ChordProBlock.ChordDiagram -> placedChords.drop(diagramCount).take(pieces.size).filter { it >= 0 }.let { places ->
    diagramCount += pieces.size
    if (places.isNotEmpty()) sections += RenderSection.Chords(cells = emptyList(), places = places)
}
```

`placedChords` (`placedChordsOf`, `ChordCells.kt`) is all `-1` whenever `prepareSongLyrics` collects no chords: lyrics-only
mode, no `chordTuning` (diagrams off in Preferences, the Chords feature off), and a name no chord of the song matches.
Then nothing is drawn, but the cut stays. Verified for

```
{soc}
[Am]Line one
{chord: Am}
[G]Line two
{eoc}
```

in lyrics-only mode: two `RenderSection.Lines`, both `isOnCard` (two chorus cards), the second headed by
`UNNAMED_SECTION_HEADER` (a chevron-only fold pill) with a fold of its own. A tab or grid run with a `{chord}` inside is
split into two `SectionPart.Lines`, so its columns are not measured together.

Fold keys: the continuation is keyed by `foldNameCounts.nextFoldKey(block.foldName())`, so it takes `chorus#2` and every
later chorus moves up one (`chorus#2` → `chorus#3`). For a file that already had a `{chord}` mid-section before
4987a6726, whose whole chorus was `chorus#1` and the next `chorus#2`, the folds saved in the preferences now land on
other sections. This happens whether or not the diagram is drawn.

The PDF does the same. `PrintLayout.song` groups with `joinCutSections(joinsTimings = !options.showTempo)` and prints the
diagram group's rows via `diagramRows.placedRows` (empty where `showChordDiagrams` is off or the chord is not among
`entry.chords`). The continuation's label is suppressed (`PrintRows.sectionSegments`: `sectionLabel?.takeUnless {
first.isContinuation }`), but the halves are two units: placed and kept whole apart, a gap between them, and the
chorus bar broken.

## Fix

Recommended: **(a)**. Join over a diagram that draws nothing, and key a continuation after one that draws from its
section's own fold key, as timing continuations are keyed.

1. `SectionGroups.kt`: give `joinCutSections` a second parameter, `joinsDiagram: (Int) -> Boolean = { false }`, where
   the `Int` is the diagram's ordinal among the `ChordProBlock.ChordDiagram`s of the list (the order `placedChordsOf`
   numbers them in). Work the ordinals out once before the loop (an `IntArray` of the running count, or a map from
   block index). A diagram it holds for counts as a section cut in both inner loops (the continuation search and the
   trailing-comment search), next to `isSectionCut()` and the joined timings. The "consecutive diagrams are one group"
   step is untouched for diagrams that are not joined. Update the KDoc.
2. `SongRenderSections.kt`:
   - Call `joinCutSections(joinsTimings = !showsTiming, joinsDiagram = { placedChords.getOrNull(it)?.let { place -> place < 0 } ?: true })`.
     `sectionPartsOf` already skips a `ChordDiagram` piece (`else -> Unit`), and its `SectionPart.Lines` merging joins
     the two halves into one run, so a tab or grid is measured whole again.
   - `diagramCount` must count the diagrams joined into section groups too, or the next drawn group reads the wrong
     places: advance it by `pieces.count { it is ChordProBlock.ChordDiagram }` for every group (after the `when`),
     and read places in the `ChordDiagram` branch from the value before that.
   - Key the continuation after a drawn diagram from the section's key, as after a shown timing, and number it so the
     number does not depend on which cuts this mode shows. Today `++timingContinuations` counts only the continuations
     that start a group; with diagrams also cutting, a section holding a `{chord}` and then a `{tempo}` would give the
     part after the tempo `~2` with diagrams drawn and `~1` with them off, so a fold saved one way lands on another part
     of the same section the other way. Instead count, from the section that took the key, every
     `ChordProBlock.Section` with `isContinuation` that follows a `Timing` or a `ChordDiagram` (since the section before
     it), whether it starts a group or was joined inside one: walk each group's pieces in order with an
     `isAfterCut` flag (set by a `Timing` or `ChordDiagram`, cleared by a `Section`), increment the counter at each such
     continuation, and give a group that starts with one `"$lastFoldKey$TIMING_CONTINUATION_SEPARATOR$counter"`. Reset
     the counter where a section takes a new key. For a song without diagrams this numbers exactly as today (a
     continuation after a comment alone is not counted, and every continuation after a shown timing starts a group), so
     the existing `~n` keys hold; the sections after it keep the numbers they had before 4987a6726 either way. Images
     keep their current keys: they have cut sections that way for a long time, and changing them would move folds saved
     since then. Rename the constant and counter (`CUT_CONTINUATION_SEPARATOR`) only if it stays clear; the `~n` form is
     unchanged.
   - A recalled chorus never draws its diagrams (the recall branch ignores a `ChordDiagram` group), so it joins over
     every one: `block.blocks.joinCutSections(joinsDiagram = { true })` at the recall (`SongRenderSections.kt`, the
     `ChorusRecall` branch). Otherwise a recall of a chorus with a `{chord}` is two cards, the second keyed
     `"$recallFoldKey/2"`. Its ordinals do not matter there, since `placedChordsOf` counts only the song's own blocks.
   - Update the KDoc paragraph on diagrams: "A diagram that draws nothing is joined over like a comment; the rest of
     a section one that draws cut is folded under the section's key plus `~n`, as after a timing change."
3. `PrintLayout.kt` (`song`): pass `joinsDiagram = { place -> !options.showChordDiagrams || entry.chords.none { place in it.places } }`
   (the same test `PrintDiagramRows.placedRows` makes). `diagramStarts` already counts the diagrams of every group, so
   the drawn groups keep their places, and `PrintRows.sectionSegments` ignores a joined `ChordDiagram` (`-> Unit`).
   The file is 398 lines; this adds about two. `PrintRows.recallRows` calls `recall.blocks.joinCutSections(joinsDiagram = { true })`
   for the same reason as the screen's recall ("in a recalled chorus they are not repeated").
4. `songView/model/CLAUDE.md`: add to the picture bullet, or a bullet of its own: "A `{chord}` diagram cuts its section
   only where it draws; one that draws nothing (lyrics-only, no tuning, a chord the song lacks) is joined over, and the
   rest of a section a drawn one cut folds under the section's key plus `~n`."

Option (b), drawing the diagram as a part inside its section (`SectionPart`), would also keep chorus cards and tab
columns whole where it does draw. But it touches the renderer, the item model, staged motion, and the PDF's section
rows, so it is a feature change, not this fix.

Residual, acceptable: in song details a place can resolve and still get no cell from `withPlacedDiagrams` (dropped
there when `cells` is empty). The section stays cut then, as it does today, and its keys are still kept by step 2.

## Tests

Existing tests that must keep passing unchanged: `RenderSectionsTest`'s `the diagrams a chord directive asks for stand
where it does…` (its diagrams draw, so it still has three sections) and both timing fold-key tests (`chorus#1~1`,
`verse#1~1`), and `PrintLayoutTest`'s `a diagram a chord directive asks for is printed where it stands`.

`SectionGroupsTest` (`.../songLayout/`): `a diagram the caller joins over is joined like a comment` (a section, a
`ChordDiagram`, a continuation: one group with `joinsDiagram = { true }`, three with the default).

`RenderSectionsTest` (`presentation/song-view/src/commonTest/.../songView/model/`):

- `a chorus with a chord diagram in it is one card where the diagram draws nothing`: the song above,
  `prepareSongLyrics(song, shouldShowChords = false, labels = labels)`, one `RenderSection.Lines` with both lines;
  and again with `shouldShowChords = true` and no `chordTuning`.
- `a section a drawn diagram cuts keeps the fold keys of the sections after it`: `{soc}…{chord: Am}…{eoc}` followed by a
  second `{soc}…{eoc}`, with a guitar `chordTuning`; the `RenderSection.Lines` fold keys are `chorus#1`, `chorus#1~1`,
  `chorus#2`.
- `a part after a tempo change keeps its key whether a diagram before it draws or not`:
  `{soc}\n[G]One\n{chord: Am}\n[G]Two\n{tempo: 90}\n[G]Three\n{eoc}` with `showsTiming = true`; with a guitar
  `chordTuning` the keys are `chorus#1`, `chorus#1~1`, `chorus#1~2`, and without one `chorus#1`, `chorus#1~2`.
- `a recalled chorus with a diagram in it is one card`: the chorus above followed by `{chorus}`; the recall is one
  `RenderSection.Lines`.
- `a diagram joined over leaves the places of the next diagram`: a lyrics-only-unresolvable `{chord: what}` inside a
  section, then a resolvable `{chord: C}` group later; `withPlacedDiagrams(...)` shows `C`.

`PrintLayoutTest` (`.../ui/print/`): `a section is printed whole over a diagram the options leave out`. Lay out
`{soc}\n[G]One\n{chord: Am}\nTwo\n{eoc}` with `PrintSettings(showChordDiagrams = false)`. The rows of "One" and "Two"
follow at line spacing, with no gap the height of a section gap between them (compare with the same song without the
`{chord}` line: equal `y` of "Two").
