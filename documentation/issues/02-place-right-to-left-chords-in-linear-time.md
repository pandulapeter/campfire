<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Set a right-to-left row's chords by lookups built once per row, so a row of N chords takes time in proportion to N

**Kind:** performance  ·  **Severity:** medium  ·  **Platforms:** all
**Files:**
`libs/chord-sheet/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/convert/ChordSheetBidiAnchors.kt`,
`libs/chord-sheet/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/convert/ChordSheetChordPlacement.kt`,
a new `libs/chord-sheet/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/convert/ChordRowEnds.kt` (or another
name; see Fix, step 3),
`libs/chord-sheet/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/convert/ChordSheetConverterTest.kt`,
`libs/chord-sheet/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/convert/ChordSheetBidiAnchorsTest.kt` (new,
only if step 1's tie tests need a home; `ChordSheetConverterTest` is fine too),
`libs/chord-sheet/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/convert/CLAUDE.md` (only if a rule's wording
changes; none is expected).
**Challenged:** amended — `atSameIndex.add(0, chord)` is not bounded: every chord left of a right-to-left row's end
answers `length` or `length + 1` and lands on index `length`, so the second test's 40,000 chords shift one list each;
step 2 now inserts into an `ArrayDeque` with `addFirst`. Step 1 now leaves NaN edges out of the sorted lists and
treats a NaN distance as no candidate (as `takeIf` does). The max-tree for `chordEnd` was kept: no simpler structure
answers "last span in list order" exactly against a hostile row of nested spans in common code (no `PriorityQueue`).

## Problem

Converting a right-to-left row (one span with `pieces`, Hebrew letters) of N letters with a chord over each takes
quadratic time: 40,000 letter / no-break-space pairs with 40,000 chords took 13.6 s, against 8.8 ms for a sixty-fourth
of it (measured by the orchestrator of the 65th sweep with the test under Tests). Glyphs are capped only at 1M per
document, so a hostile PDF (or a pasted page read into such a row) can freeze the import for hours. It predates the
reviewed range and is the same class as the hangs fixed before.

`ChordSheetChordPlacement.merge` runs once per chord of the row (`for (word in (row?.tokens.orEmpty().filter { … } +
notes).sortedBy { it.index })`), and for a bidi lyric each pass does three scans over the whole row:

1. `ChordSheetBidiAnchors.indexOf` walks every character of the row:

   ```kotlin
   for (index in 0 until minOf(length, classes.size)) {
       if (left[index].isNaN() || classes[index] == MARK) continue
       if (classes[index] != LEFT_TO_RIGHT) abs(right[index] - chordEnd).takeIf { it <= slack + rounding }?.let { consider(index, it) }
       if (classes[index] != RIGHT_TO_LEFT) abs(chordStart - left[index]).takeIf { it <= slack }?.let { consider(index, it) }
   }
   val rowStart = (0 until minOf(length, classes.size)).filterNot { left[it].isNaN() }.minOfOrNull { left[it] }
   ```

   and recomputes `rowStart` (a constant of the row) with a filtered list each time.

2. `chordEnd(chords, word)` (called as the `chordEnd =` argument of `indexOf` in `merge`) scans every span of the chord
   row:

   ```kotlin
   val span = chords.source.spans.lastOrNull { position >= it.start - 0.01 && position < it.end + 0.01 }
   ```

3. `isCharacterColumns(lyrics)` (the `isCharacterColumns =` argument) is `line.source.spans.all { it.isMonospace }`,
   recomputed per chord. It costs nothing for the test's single-span row, but is a scan of the lyric's spans per chord.

The rest of the loop body is constant or logarithmic per chord (`firstIndex` binary searches over `suffixMin` and
`drawnStarts`, map lookups). Two more per-word costs were checked:

- `word in notes` is a `List` lookup per word: quadratic only for a row of thousands of notes (`(x)` annotations) and
  thousands of chords. Cheap to fix in the same commit (`val noteSet = notes.toSet()` before the loop; `Token` is a
  data class, so equality is the same).
- `atSameIndex.add(0, chord)` shifts a list per chord set on one index. Over a letter only a handful of chords can
  share an index (each within `slack` of one edge), but **every chord left of the row's end** answers `length` or
  `length + 1` from `indexOf` and is set at `length` (`bidi.coerceAtMost(lyrics.text.length)`), where
  `isReadFromTheRight` is true (`getOrNull(length)` is null): a hostile chord row reaching far past a short lyric puts
  N chords on one index and shifts that list N times. The second test below is that input. Fixed in step 2.
- Outside `merge`'s loop, `ChordSheetChordWords.chordRow(line)`'s `isNote` lambda scans the chord row's spans for every
  word that is no chord and no bar line, only where the row mixes italic and upright spans: quadratic only for a row of
  thousands of italic notes. Not on this test's path; out of this plan (report it if the executor wants a follow-up).

`withoutBidiPadding` was made linear in this branch already ("Leave out a right-to-left row's padding without walking
its chords again for every run of it."); `withoutChordPadding` and `withoutChordGaps` return early for a bidi row.

## Fix

Keep `indexOf`'s answers exactly; only how they are found changes.

**What `indexOf` answers today, stated exactly** (the replacement must keep all of it):

- Candidates are the indices `i < minOf(length, classes.size)` with `left[i]` not NaN and `classes[i] != MARK`. A
  candidate offers its **right edge** (`abs(right[i] - chordEnd)`, accepted at most `slack + rounding`) unless it is
  `LEFT_TO_RIGHT`, and its **left edge** (`abs(chordStart - left[i])`, accepted at most `slack`) unless it is
  `RIGHT_TO_LEFT`; a `NEUTRAL` one offers both.
- Two independent bests are kept: one over `NEUTRAL` candidates (`bestSpace`), one over the others (`best`). Because
  `consider` replaces only on a strictly smaller distance and indices are walked in increasing order, each best is
  **the smallest index among those at the smallest distance** (an index offering both edges counts with the smaller of
  its two distances).
- The answer is `best ?: bestSpace` (a letter or digit wins over a space whatever their distances), except when neither
  exists, `rowStart` (the smallest `left[i]` over `i < minOf(length, classes.size)` with `left[i]` not NaN, marks
  included) exists, and `chordEnd <= rowStart + slack + rounding`: then `length` if `rowStart - chordEnd <= slack +
  rounding`, else `length + 1`.

**1. An index built once per row in `ChordSheetBidiAnchors`.** `merge` calls `indexOf` with the same `length`
(`lyrics.text.length`) for every chord, so build the lookup for one `length`. Recommended shape: a method
`fun lookup(length: Int): Lookup` (or a lazily built cache keyed by `length`) returning a small class holding four
sorted edge lists, one per (edge, bucket):

| list | entries | target | limit |
|---|---|---|---|
| right edges of letters | `right[i]` of candidates with class `RIGHT_TO_LEFT` | `chordEnd` | `slack + rounding` |
| left edges of letters | `left[i]` of candidates with class `LEFT_TO_RIGHT` | `chordStart` | `slack` |
| right edges of spaces | `right[i]` of `NEUTRAL` candidates | `chordEnd` | `slack + rounding` |
| left edges of spaces | `left[i]` of `NEUTRAL` candidates | `chordStart` | `slack` |

Each list is sorted by edge value and **collapsed to one entry per distinct value, keeping the smallest index** at that
value (two candidates at one value have one distance, and only the smaller index can win). That collapse is what makes
a hostile row of glyphs all drawn at one x cost one entry, not N. Leave out an entry whose edge is NaN (`left` not NaN
does not promise `right` is not), since NaN breaks the sort and the binary search; today its distance is NaN, which
`takeIf { it <= … }` refuses, so leaving it out changes nothing. Likewise a query whose distance comes out NaN (a NaN
target, or an infinite edge against an infinite target) counts as no candidate.

A query on one list: binary-search the target; the nearest value at or below it and the nearest at or above it are the
only ones that can hold the smallest distance (subtraction is monotonic, so a farther value is never strictly closer).
Take the smaller distance of the two; on a tie, the smaller index. Then walk outward from each of those two values only
while the computed distance still equals the best, taking the smallest index: distinct values can tie only through
rounding of `abs(a - b)` (and two values mirrored around the target), and for coordinates within a factor of two of each
other the subtraction is exact (Sterbenz), so the walk stops after one or two steps; it can never pass the limit, since
it stops as soon as the distance grows. Accept the best only within the list's limit. This keeps every query
logarithmic whatever the glyphs' layout, so no window of `slack` width needs bounding.

Combine: the letters' best is the lexicographic minimum of (distance, index) over the two letter lists (same for
spaces). That equals today's walk: within one index, both edges are the same index, and across indices the strict `<`
in index order is exactly "smallest distance, then smallest index".

`rowStart` is computed once in the lookup (same set as today: marks included, NaN excluded, `i < minOf(length,
classes.size)`), and the end-of-row rule is applied unchanged.

Keep `indexOf`'s KDoc (move it onto the lookup's method) and the `consider` semantics' explanation in a short comment;
`indexOf` itself may stay as a thin wrapper (`lookup(length).indexOf(...)`) if anything else calls it — today only
`merge` does (`grep -rn "\.indexOf(" … | grep bidi`).

**2. Hoist the per-row constants out of `merge`'s loop.** Before the loop:

```kotlin
val bidiLookup = lyrics.bidi?.lookup(lyrics.text.length)
val isLyricInColumns = isCharacterColumns(lyrics)
val noteSet = notes.toSet()
```

and use them in the loop (`bidiLookup?.indexOf(chordStart = x, chordEnd = chordEnd(...), tolerance = bidiTolerance,
isCharacterColumns = isLyricInColumns)`, `word in noteSet` in both places `word in notes` is read).

In the same loop, make the per-index lists `ArrayDeque`s (`insertions.getOrPut(at) { ArrayDeque() }`, still typed
`MutableList<String>` in the map, so `withoutBidiPadding` and the indent move are untouched) and replace
`atSameIndex.add(0, chord)` with `addFirst(chord)`: the order of each list is unchanged, and a row whose chords all
fall past its end (Problem) no longer shifts one list per chord.

**3. `chordEnd` by a sorted lookup.** It must keep its answer: the **last span in list order** of the chord row with
`position >= start - 0.01 && position < end + 0.01`, where `position` is the start of the word's last character; then
`position + (span width / clean(span.text).length)`, or `position` when none matches.

Recommended: a small helper class built once per `merge` from `chords.source.spans` (in its own file, e.g.
`ChordRowEnds.kt`, since `ChordSheetChordPlacement.kt` is at 415 of the 500 lines the size check allows and `merge` is
near its 120-line function limit):

- When the spans' starts never go back (check once, as `merge` does for the lyric with `spansSorted`), the matching
  spans all lie among the prefix `0..p` where `p` is the last index with `start - 0.01 <= position` (binary search). The
  answer is the largest `i <= p` with `end_i + 0.01 > position`: find it with an array max-tree over `end` (size `2n`,
  built once) descending from the right — O(log n). A plain walk back from `p` is not enough: a hostile row nests many
  short spans after one long one, and each walk would cross them all.
- When the starts go back, keep today's linear `lastOrNull` (the same fallback `merge` keeps for lyrics whose spans are
  unsorted); a chord row is rendered left to right, so this is the rare path.

`withoutChordPadding` also calls `chordEnd`, once per chord for the whole row; it may use the helper too, but need not.

**4. Run the test.** If the test below still fails after steps 1–3, sample the stack during the whole-size run (e.g.
`jcmd <pid> Thread.print` a few times, or a profiler) and fix what it shows in the same commit when it is another
per-chord scan of the row; if it is something larger, stop and report what the samples show.

Keep the code-style skill's rules (KDoc for declarations, `//` for statements, "why, not what"). No behaviour changes,
so the import corpus need not be run; run `./gradlew :libs:chord-sheet:desktopTest` (every existing right-to-left test
in `ChordSheetConverterTest` must still pass unchanged).

## Tests

In `ChordSheetConverterTest`, next to `no-break spaces padding a right-to-left word for the wide chord before the next
one in it are left out`, restore the orchestrator's test (it fails today, ~1,500 times slower at the whole size):

```kotlin
    @Test
    fun `a right-to-left row with a chord and a no-break space at every letter takes time in proportion to them`() {
        assertTakesTimeInProportion(
            wholeSize = 40_000,
            inputOf = { size ->
                val right = size * 20.0
                val glyphs = (0 until size).flatMap { listOf(span("ש", right - it * 20.0 - 8.0, right - it * 20.0), span(" ", right - it * 20.0 - 20.0, right - it * 20.0 - 8.0)) }
                val row = ChordSheet.Line(listOf(span(glyphs.joinToString("") { it.text }, 0.0, right).copy(pieces = glyphs)))
                val chords = ChordSheet.Line((size - 1 downTo 0).map { span("A", right - it * 20.0 - 8.0, right - it * 20.0, bold = true) })
                ChordSheet(listOf(ChordSheet.Page(listOf(ChordSheet.Line(listOf(span("שיר", right - 30.0, right, size = 19.0, bold = true))), chords, row))))
            },
        ) { sheet ->
            ChordSheetConverter.convert(sheet)
        }
    }
```

(The no-break space is the character ` `; write it as the escape in the source so it survives editors.)

And a second one for the collapse of equal edges, a row of letters all drawn at one place under chords spread as
usual (each chord's query would otherwise meet every glyph within the window):

```kotlin
    @Test
    fun `a right-to-left row of letters all drawn at one place takes time in proportion to its chords`() {
        assertTakesTimeInProportion(
            wholeSize = 40_000,
            inputOf = { size ->
                val right = size * 20.0
                val glyphs = (0 until size).map { span("ש", right - 8.0, right) }
                val row = ChordSheet.Line(listOf(span(glyphs.joinToString("") { it.text }, right - 8.0, right).copy(pieces = glyphs)))
                val chords = ChordSheet.Line((size - 1 downTo 0).map { span("A", right - it * 20.0 - 8.0, right - it * 20.0, bold = true) })
                ChordSheet(listOf(ChordSheet.Page(listOf(ChordSheet.Line(listOf(span("שיר", right - 30.0, right, size = 19.0, bold = true))), chords, row))))
            },
        ) { sheet ->
            ChordSheetConverter.convert(sheet)
        }
    }
```

Traced by the challenger: with the glyphs at `right - 8 .. right`, every chord but the rightmost misses every edge by
more than `slack + rounding` and ends left of `rowStart`, so `indexOf` answers `length + 1` for it and the chord is set
at `length`: this input exercises both the collapse (each query meets the one collapsed value) and the `addFirst` of
step 2. If it turns out to take a path that never reaches `indexOf` for most chords (check with a breakpoint or
a print once, not in the commit), adjust it so the chords fall within an em of the glyphs (e.g. chords overlapping
within `right - 10.0 .. right`, still separate tokens a space apart on the chord row) rather than dropping it.

Tie rules, pinned directly on the anchors (in a new `ChordSheetBidiAnchorsTest`, built through
`ChordSheetBidiAnchors.Builder` with `span(...)` pieces), each passing before and after the change:

- `of two letters at the same distance from a chord the first in the row takes it`
- `a letter within reach wins over a nearer space`
- `a chord ending just left of every letter is at the row's end and one further left past its padding` (the `length`
  / `length + 1` rule: a right-to-left row ends at its left).
