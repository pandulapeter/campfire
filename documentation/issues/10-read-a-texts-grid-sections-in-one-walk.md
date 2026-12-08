# Read a text's grid sections in one walk

**Kind:** performance, structure  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProGridSections.kt`,
`grid/GridEnvironmentSpan.kt`, `grid/GridTextLines.kt`, `grid/GridEdit.kt`, `grid/ChordProGridWriter.kt`,
`grid/GridSectionPasses.kt` (only if it builds its own `GridEdit`), a new `grid/GridEnvironments.kt` if the shared walk
gets a file of its own, `libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProGridSectionsTest.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/CLAUDE.md` (only if a rule there names
the two walks)

(`grid/…` is `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/…`.)

**Challenged:** amended — the one-permutation rewrite of `withSectionMoved` is cut (it serves no caller and rewrites
the move the review just fixed for a grid left open, `72eddd65f`); what is left is the one walk and one `GridEdit` per
section. Runs last in its lane.

Same lane as plans 11, 12, 13, and 14 (all edit `ChordProGridSectionsTest.kt`; 13 and 14 edit files of this package),
in the order 12, 13, 14, 11, 10: this plan is a refactor that must change no behaviour, so it runs after the tests of
12 and the fixes of 13 and 14 pin what it must keep. Plan 02 edits `ChordProGridPlayback.kt` and `ChordProGrids.kt`,
which this plan leaves alone; plan 03 touches no file of `:libs:chordpro`.

## Problem

`ChordProGridSections.sectionsOf` builds two `GridEdit`s per section:

```kotlin
public fun sectionsOf(text: String): List<GridSection> = GridEnvironmentSpan.spansOf(text).map { span ->
    GridSection(
        environment = span.environment,
        label = GridShapes.labelOf(span.directiveValue),
        bars = ChordProGridWriter.barsOf(text, span.environment),
        passes = GridSectionPasses.passesOf(GridEdit(text, span.environment).written),
    )
}
```

`ChordProGridWriter.barsOf(text, environment)` is `GridEdit(text, environment).written…`, and each `GridEdit` runs
`GridTextLines.linesOf(text, environment)`: `ChordProLineScanner.read(text)` (which splits the whole text first) walked
from line 0 up to that grid, then `ChordProGridBars.linesOf` over its lines. So one call costs one `spansOf` walk plus
2·S splits and walks for S sections, each grid's lines tokenized and read into bars twice: O(S × L) for a text of L
lines, quadratic as a chart grows.

(`withSectionMoved` repeats `withNeighbourSwapped` once per place moved, each a full walk, so a move over k places
costs k walks. Left as it is: a move is one call per drop over at most the chart's few sections, the neighbour swap is
what closes a grid left open as it passes other lines (`blockOf`, `72eddd65f`), and a rewrite into one permutation
would have to reproduce that swap by swap for no caller that needs it.)

`GridEnvironmentSpan.spansOf` and `GridTextLines.linesOf` are two copies of the same environment walk (the
`#` line skip, the selector skip, a start of any environment closing an open grid, an end of any closing it, an
environment numbered only once it holds a non-blank line); a rule changed in one and not the other would make a section's
number disagree with its lines, which is how the song view's lit bar is matched.

Who pays: the Backing screen's `chordLaneOf` (`presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/ChordLane.kt`)
calls `sectionsOf` plus a full `ChordProParser.parse` inside `remember(draft)` in `BackingChordLaneHost.kt`, and again
inside every edit (`onDraftChanged { current -> chordLaneOf(current)?.edit(current) ?: current }`). Today's drafts are
a few sections and the cost is small; the planned Text mode (step 8 of `documentation/plans/backing-track.md`) runs it
once per keystroke, and Edit backing on a song (steps 8 and 9) runs it over a whole song file with its lyrics.

## Fix

1. **One walk.** Fold `GridEnvironmentSpan.spansOf` and `GridTextLines.linesOf` into one internal walk, e.g.
   `GridEnvironments.read(text): List<GridEnvironment>`, each holding what both give today: `environment`, `start`,
   `end`, `startLineCount`, `isClosed`, `directiveName`, `directiveValue`, and its `lines: List<GridTextLine>` (each read with the margins of its
   start line's shape). Keep `GridEnvironmentSpan` as the element type if that is smaller (add `lines` to it). Then
   `spansOf(text)` is that list and `linesOf(text, environment)` is `read(text).getOrNull(environment)?.lines.orEmpty()`
   (or callers move to the list directly). Keep exactly the semantics both walks share today, and whatever the
   review's own fixes established (`GridEnvironmentSpan.isClosed` and `startLineCount`, `72eddd65f` and `32596e9a3`):
   re-read both files before starting and keep those fixes' tests green. The semantics, as both walks have them today
   and as the parser numbers environments (`ChordProLine.Grid.environment`, which the lit bar is matched by): a `#` line is
   skipped before anything else; a directive with a selector suffix is neither a start nor an end; a start of **any**
   environment closes an open grid, and only a grid's start opens one; an end of **any** environment closes it; a
   directive is never a line of the grid; an environment is numbered only once it holds a non-blank line (an empty
   grid takes no number, and a grid left open runs to the line before the next start, or the text's end). A span's
   `end` and a line's `index` count written lines, a line continued by a backslash being several.
2. **One `GridEdit` per section.** Give `GridEdit` an internal constructor taking the lines already read
   (`GridEdit(text, lines)`), the existing `GridEdit(text, environment)` delegating to it. Add an internal
   `ChordProGridWriter.barsOf(edit: GridEdit)` the public `barsOf(text, environment)` delegates to. `sectionsOf` then
   walks once and, per environment, builds one `GridEdit` and takes `bars` from it and `passes` from
   `GridSectionPasses.passesOf(edit.written)`.
3. The public API (`sectionsOf`, `withSectionMoved`, the other `ChordProGridSections` and `ChordProGridWriter`
   functions, under `explicitApi()`) stays as it is: every change is internal. No change in `:presentation`.

The other edits (`withLabel`, `withSectionDuplicated`, `withSectionMoved`, `withSectionRemoved`, `withSectionAdded`,
`withBarAppended`) keep calling `spansOf` and `GridEdit(text, environment)` as they do; do not restructure them.

## Tests

In `ChordProGridSectionsTest`, using `assertTakesTimeInProportion` from
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/TimeInProportion.kt` (as `AbcGridTest` does:
`assertTakesTimeInProportion(wholeSize = …, inputOf = ::build) { input -> … }`; it compares the whole input against a
sixty-fourth of it, so a quadratic step fails and linear work passes on any machine):

- `sectionsOf` over a chart of N labelled grids of two rows each, separated by a lyrics line (e.g. N = 4,096): run once
  without the fix and seen failing, then passing; assert the section count of the whole input as well.
- One equivalence test, since the two walks become one: over a text mixing a labelled grid, an empty grid, a grid
  holding only a `#` line and a directive, a `{start_of_grid-guitar}` line, a grid left open before a
  `{start_of_verse}`, and one left open at the text's end, `sectionsOf(text).map { it.environment }` equals the
  `environment` of the grids `ChordProParser.parse(text)` gives (their `ChordProLine.Grid` lines), in order.

Every existing test of `ChordProGridSectionsTest`, `ChordProGridWriterTest`, and `ChordProGridsTest` stays green
unchanged; they pin the numbering and the move semantics the refactor must keep.
