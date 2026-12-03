<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Read a chord row cut apart from a control on its baseline last, and read a margin label cut off its line with it

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all
**Files:**
`data/formats/src/commonMain/kotlin/com/pandulapeter/campfire/data/formats/document/PdfLineLayout.kt`,
`data/formats/src/commonTest/kotlin/com/pandulapeter/campfire/data/formats/document/PdfLineLayoutTest.kt`,
`data/formats/CLAUDE.md`,
`libs/chord-sheet/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/convert/ChordSheetMarginLabels.kt`,
`libs/chord-sheet/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/convert/ChordSheetConverterTest.kt`,
`libs/chord-sheet/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/convert/CLAUDE.md`
**Challenged:** amended — fix 1 now moves only a chord-row part whose ink is all monospace (a proportional margin label
that is a chord's name, `C` or `A`, beside a monospace tab line would otherwise be read after that line, both losing
the label and becoming a chord row over the next line); fix 2 now joins only two lines of different `origin`s, one all
proportional and one all monospace (`ChordSheetHeaderParts` splits header lines into parts sharing one baseline and
origin, which the join would have rejoined into "labels"), and keeps a joined pair's label only in a column that has a
margin label on an ordinary line too (else a control left of a chord row, `Change key`, could become
`{start_of_verse: Change key}`).

## Problem

### 1. A control right of a chord row stands between the row and its lyric

`PdfLineLayout.apart` (commit 962b2122e) cuts one baseline's glyphs into parts where a gap of `APART` (4) ems parts
glyphs all set in monospace from glyphs set in none, and returns them left to right:

```kotlin
val sorted = group.sortedBy { it.span.start }
val runs = mutableListOf(mutableListOf(sorted.first()))
…
return if (parts.size == 1) listOf(group) else parts
```

`rows` emits the parts in the column's reading order:

```kotlin
val lines = attachRaised(groups).flatMap { (y, group) -> apart(group).map { y to it } }.map { … }
…
// The parts [apart] cut a baseline into are read in the column's direction.
val ordered = if (column.direction == WritingDirection.RIGHT_TO_LEFT) {
    lines.groupBy { it.y }.values.flatMap { it.asReversed() }
} else {
    lines
}
```

So on a left-to-right page, a monospace chord row `Cm      G` with a "Change key" button 4 em or more to its RIGHT,
and the lyric on the next baseline, comes out as `Cm G` / `Change key` / lyric. The converter then takes `Change key`
for the row's lyric (`[Cm]Change [G]key`) or leaves the row bare, and the real lyric loses its chords. On a
right-to-left page the same happens with the button at the LEFT (the reversed order puts the rightmost part, the row,
first). The only test, `a control printed far beside a monospace row on its baseline is a line of its own`, has the
button LEFT of the row on a left-to-right page, the one arrangement that works.

Verified by reading: nothing after `rows` / `buildLines` re-sorts lines of one baseline (`PdfParagraphs` maps them
one to one into `ChordSheet.Line`s with `baseline = line.y`).

### 2. A proportional margin label cut off a monospace line loses every margin label of its column

`ChordSheetMarginLabels` (the converter, run after `:data:formats` has set the lines) finds a label only inside one
line: `label(line)` splits a line at its first gap of half an em into label and rest. The ChordPro app prints a
section's label on the first line of the section, in the text font (proportional by default), and a tab section's
lines in a monospace font (Courier by default). Where the label column is wide (a configured label width, or a long
label such as `Pre-Chorus` widening an automatic one), a short label (`Solo`, `V`) ends 4 em or more before a
monospace tab line on its baseline, and `apart` makes it a line of its own. Then:

```kotlin
/** Where the body starts: the leftmost text of the lines without a label, between the first label and the last. */
private fun edge(lines: List<ChordSheet.Line>, labels: List<Label?>): Double? {
```

counts the lone `Solo` line as a body line starting in the label column, so `edge` falls on the labels' own start,
`label.start < edge` holds for none, and `labels(...)` answers null: every margin label of that column between its
first and last label is lost, not only `Solo`. Reachable only with that font mix and a wide label column; when `Solo`
is the first or last label, only it is lost (and the converter still reads a lone `Solo` over a tab as a heading).

## Fix

### 1. In `PdfLineLayout.rows`: a baseline's chord-row part is read last

Options considered:

- (a) Monospace part last. Fixes the chord row, but breaks a lyric's baseline with a control beside it: the control
  would then stand between the chord row above and the lyric.
- (b) The part overlapping the next baseline's ink last. Needs the next baseline's glyphs, and a control printed beside
  a lyric overlaps nothing either way, so it gains nothing over (c).
- **(c) Recommended: among the parts of one baseline, a monospace part whose text is a chord row
  (`ChordSheetConverter.isChordLine`, already imported and used in `rows`; every span with ink `isMonospace`) is read
  after the others; the others keep the column's reading order.** A chord row belongs with the line under it, so
  nothing may come between them; it is right in both directions, and changes nothing for a baseline with one part
  (every ordinary line, and every line of a page set all in monospace or all in proportional type, which `apart` never
  cuts) or with no chord row. Monospace only, because `apart` cuts only monospace from proportional, and the
  proportional side is the page's chrome or a margin label: the ChordPro app's label beside a monospace tab line may be
  a chord's name (`C` for a chorus, `A`), which (c) unrestricted would read after that line, losing the label (fix 2's
  join needs it first) and setting it as a chord row over the line after.

Replace the `ordered` block with (keep it in `rows`, with a comment saying why):

```kotlin
// The parts [apart] cut a baseline into are read in the column's direction, but a monospace chord row's last: it is
// set over the line under it, so a control printed beside it must not come between them.
fun isChordRow(line: Line) = line.spans.all { it.isMonospace || it.text.isBlank() } && ChordSheetConverter.isChordLine(line.text)
val ordered = lines.groupBy { it.y }.values.flatMap { parts ->
    val read = if (column.direction == WritingDirection.RIGHT_TO_LEFT) parts.asReversed() else parts
    if (read.size == 1) read else read.sortedBy(::isChordRow)
}
```

(`sortedBy` is stable, so the other parts keep their order. `groupBy` keeps the baselines in first-seen order, which is
`lines`' order, as the right-to-left branch already relies on; two groups of `rows` never share a `y`, each starting
more than a fifth of an em below the one before. The bridging spaces `rows` adds take their glyph's `isMonospace`.)

Left as it is, and named in the KDoc of `apart` as a limit: a control printed before a lyric in reading order (left of
it on a left-to-right page) still stands between that lyric and the chord row above it; nothing in one baseline tells a
control from a lyric's margin note there.

### 2. In `ChordSheetMarginLabels.split`: read two lines on one baseline as one when looking for labels

Before `labels(...)` is computed per column, join each line with the next where both have the same non-null
`baseline`, the same `column` (null included: a line crossing the gutter), and different `origin`s, the first's ink is
all proportional and the second's all monospace (exactly the pairs `apart` cuts), and the first's ink ends left of the
second's first ink (a right-to-left column's reversed parts fail that test and stay apart, matching labels'
left-margin rule). The `origin` test matters: `ChordSheetHeaderParts.split`, which runs first, cuts a header line into
parts that share its baseline and origin, and a rejoined header (`Hallelujah` … `Leonard Cohen`) is label-shaped. A
label found in a joined pair is kept only where the column has at least one label on an ordinary (unjoined) line; else
the column's labels are today's (`labels` on the unjoined lines). Without that, a page's control printed left of a
monospace chord row on two baselines (`Change key`, `Autoscroll`) would pass every test of `labels` and open
`{start_of_verse: Change key}`. Use the joined
lines only to find the labels; then, for a joined pair whose label is exactly the first line's spans (`label.spans`
covers the first line and `label.rest` starts at the second), emit the first line as the heading
(`isHeading = true`, `isMarginLabel = true`, its own `origin`) and the second line unchanged, with the same "a label
goes above the chord row printed over its line" rule `split` applies today. A joined pair whose label boundary falls
elsewhere is treated as the two lines it was (no label from it). Lines that join nothing go through `split` exactly as
today, so a page with no such pair is unchanged.

Keep the KDoc of `split` / `ChordSheetMarginLabels` saying that a label may arrive as a line of its own on its line's
baseline, and why (a proportional label beside a monospace line, cut apart by the PDF reader).

### Docs

- `data/formats/CLAUDE.md`, the bullet "On one baseline, glyphs all set in monospace and glyphs set in none, four ems
  apart or more, are two lines …, each read in the column's direction": add "a monospace chord row last, so
  nothing stands between it and its lyric".
- `chordpro/convert/CLAUDE.md`, the margin labels bullet: add that a label on a line of its own on its line's
  baseline is read as on that line.

Both changes can shift what ordinary documents produce (the first only where a baseline is cut, the second only where
a label sits alone on a baseline), so run the import corpus before and after
(`./gradlew :data:source:local:implementation:desktopTest --tests '*ImportCorpusTest' -Pcampfire.importCorpus=<path>`
from a worktree, reading `report.txt`) and revert if any document's score falls. `PageCorpusTest` reads web pages,
not PDFs, and need not be run.

## Tests

In `PdfLineLayoutTest`, next to `a control printed far beside a monospace row on its baseline is a line of its own`
(which must still pass unchanged):

```kotlin
    @Test
    fun `a control printed right of a monospace chord row leaves the row over its lyric`() {
        val button = glyphs("Change key", 300.0, 100.3, isMonospace = false)
        val row = glyphs("Cm      G", 50.0, 100.0, isMonospace = true)
        val lyric = glyphs("Hello there world", 50.0, 112.0, isMonospace = true)

        assertEquals(listOf("Change key", "Cm      G", "Hello there world"), texts(PdfLineLayout.rows(row + button + lyric) {}))
    }

    @Test
    fun `a control printed left of a monospace chord row on a right-to-left page leaves the row over its lyric`() {
        val button = glyphs("Change key", 50.0, 100.3, isMonospace = false)
        val row = glyphs("Am", 300.0, 100.0, isMonospace = true)
        val lyric = glyphs("שלום עולם אחד שתיים שלוש", 230.0, 112.0, isMonospace = true)

        val lines = texts(PdfLineLayout.rows(button + row + lyric) {})
        assertEquals(listOf("Change key", "Am"), lines.take(2))
        assertEquals(3, lines.size)
    }
```

(The Hebrew lyric is longer than `Change key` so that the column reads from the right; its own text comes out in
reading order, which the test does not pin. If `writingDirectionOf` still reads the column left to right, lengthen it.)

In `ChordSheetConverterTest`, next to `section labels printed in a margin column open the sections they label`, a page
of positioned lines (`ChordSheet.Line(spans, baseline = …)`, `span(...)` taking `isMonospace` via `.copy(isMonospace =
true)`): a `V1` label and a lyric on one line at baselines 100/112, a lone `Solo` line at x 0 and a monospace tab
string `e|---0---2---|` at x 60 as two lines sharing baseline 124, a `B|---1---3---|` line at 136, and a `Ch1` label
with `Oh happy day` at 148, the body at x 60 throughout:

- `a margin label cut off its monospace line still opens its section and keeps the others` — asserts
  `{start_of_verse: V1}` and `{start_of_chorus: Ch1}` are in the result (both fail today) and `Solo` comes before the
  tab's first string.
- `a control printed left of a monospace chord row is no margin label` — two lines on baselines 100 and 124, each a
  proportional `Change key` at x 0 and, as a line of its own sharing its baseline, a monospace `Cm      G` at x 60,
  each over a monospace lyric at x 60: no `{start_of_` in the result (the column has no label on an ordinary line).
