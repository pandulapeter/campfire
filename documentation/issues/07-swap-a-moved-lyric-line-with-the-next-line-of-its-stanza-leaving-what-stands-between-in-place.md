<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Swap a moved lyric line with the next line of its stanza, leaving what stands between them in place

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProBlockLines.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProBlockLinesTest.kt`
(lane C; `grid/ChordProSungSections.kt` belongs to another lane and is not touched)
**Challenged:** sound

## Problem

`ChordProBlockLines.withLineMoved` (called by the Visual pane's line Up and Down, `VisualSectionEdits.kt`) promises in
its KDoc that a line moves "past the line beside it in its stanza" and that "Comments, tabs, and everything else the
blocks hold stay where they stand". Within a stanza it instead lifts the line out and inserts it on the far side of its
neighbour:

```kotlin
val insertAt = when {
    neighbour?.lyrics != null -> if (isUp) neighbour.line else neighbour.lastLine + 1
```

so whatever stands between the two lines (a note, a colour change, a tune) ends up on the other side of the pair.
Proven at `review-80`'s HEAD with

```
{start_of_verse}
[A]Faster
{chordcolour: blue}
[A]Blue
{chordcolour}
{end_of_verse}
```

Down on `[A]Faster` gives `{chordcolour: blue}`, `[A]Blue`, `[A]Faster`, and Up on it again gives
`{chordcolour: blue}`, `[A]Faster`, `[A]Blue`: Faster's chords are now blue and the text is not the original. The same
with `{comment: Gently here}` between the lines (the note moves from after Faster to before both), and the tester saw it
past an ABC tune inside a verse. No test pins the current result: every in-stanza move in `ChordProBlockLinesTest` has
nothing between the two lines.

## Fix

Within a stanza (the neighbour in `source.lines` is a lyric line), swap the two lines' written ranges, the lines between
them staying where they are. Down then Up is then the identity, which the rule in the KDoc implies. In
`withLineMoved`, right after `val step = …`:

```kotlin
val beside = source.lines.getOrNull(line + step)
if (beside?.lyrics != null) {
    // The lines swap places and whatever stands between them stays, so that a note or a change keeps its place in the stanza.
    val (upper, lower) = if (isUp) beside to moved else moved to beside
    val swapped = written.subList(0, upper.line) + written.subList(lower.line, lower.lastLine + 1) +
        written.subList(upper.lastLine + 1, lower.line) + written.subList(upper.line, upper.lastLine + 1) +
        written.subList(lower.lastLine + 1, written.size)
    val first = if (isUp) upper.line else lower.lastLine + 1 - (upper.lastLine - upper.line + 1)
    return SongBlockEdit(ChordProLines.joinLines(swapped, text), lines = listOf(first))
}
```

and drop the now unreachable `neighbour?.lyrics != null ->` branch of the `when` (keep `neighbour` for the gap and
block-crossing branches). Every written line of a continued line moves with it, as now. A prototype of exactly this
passed every `:libs:chordpro:desktopTest` and made both probe songs round-trip.

Out of scope, by design: a move across a stanza gap or into another part keeps its rule (to the near edge of the stanza
or part beyond), so a note standing between the moved line and the gap may end on the other side after a round trip;
making that reversible needs the move to remember where the line came from. Update the KDoc's first clause to "past the
line beside it in its stanza, the two swapping places and what stands between them staying".

## Tests

In `ChordProBlockLinesTest.kt`, new: `a line moved within its stanza swaps with its neighbour and leaves what stands
between them`: for the song above, Down on line 0 of block 0 gives `[A]Blue`, `{chordcolour: blue}`, `[A]Faster` with
`edit.lines` naming `[A]Faster`'s line, and Up on that line gives the original text back; the same with
`{comment: Gently here}` in place of `{chordcolour: blue}`, and with a line written over two lines (`\` continuation) as
the moved one, its `edit.lines` naming its first written line.
