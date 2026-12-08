# Pin the section edits over line endings, lyrics between grids, wide and counted rows, and strum rows

**Kind:** tests  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProGridSectionsTest.kt`;
only where a new test fails on a real defect, the file holding it among
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProGridSections.kt`,
`grid/GridSectionPasses.kt`, `grid/GridEnvironmentSpan.kt`, `grid/ChordProGridWriter.kt`
**Challenged:** amended — the closing paragraph of Problem listed "the final bar line" among the review's own post-`cfc99bd0f` tests; no such fix landed (`GridSectionPasses.kt` is untouched since, see plan 13), so that is now plan 13's alone. The tests that did land (a multi-line start directive, a label with a line break, a grid left open moved) are named.

## Problem

`ChordProGridSectionsTest` (at `cfc99bd0f`) builds every text with `text(…)`, which joins with `"\n"` and ends in a
line break, and its charts hold nothing but grids. So these are unpinned, though `libs/chordpro/CLAUDE.md` promises
"`ChordProLines.joinLines` keeps the file's line separator and trailing line break" and `grid/CLAUDE.md` promises
"every edit keeps every line it does not touch" and that a section moved, duplicated, or removed leaves a song's
lyrics in place:

1. A CRLF text, and a text with no trailing line break, through `withSectionAdded`, `withSectionDuplicated`,
   `withSectionMoved`, and `withSectionRemoved` (and `withBarAppended` on a new row, which inserts a line).
2. Lyrics and a comment between grids surviving `withSectionDuplicated` and `withSectionRemoved` (only `withSectionMoved`
   has a lyrics line: `"Some words"` in `a section duplicated follows itself and one moved swaps …`).
3. `withBarAppended` when the first row holds more than `ROW_BARS` bars: `rowBars = maxOf(ROW_BARS, edit.written[chordLines.first()].bars.size)`.
4. `withBarAppended` starting a new row in a multi-row grid counted `:| x3` (the count must survive the
   unrepeat-then-repeat it does: `GridSectionPasses.withPasses(text, environment, 1)` then `… passes)`); only a
   two-pass single row is pinned.
5. `withBarAppended` starting a new row where the last chord row has a `|S` strum row under it: the new row must go
   after the strum row (`GridEdit(unrepeated, environment).lines.last()` is the strum row), leaving it under its own
   chord row.

The review's own fixes after `cfc99bd0f` add tests for a multi-line start directive, a label with a line break, a grid
left open moved (all three are in the test file now; the final bar line is plan 13's and had not landed); before writing, read the test file at `HEAD` and leave out any case above that
is pinned by then.

## Fix

Tests only. Add to `ChordProGridSectionsTest`, each asserting the exact text where it is short, and `heard(…)` (the
song view's playing, already a helper there) where order matters:

1. **Line endings**: one test taking a two-section chart written with `"\r\n"` and one with no trailing break (build
   them from `chart(…)` with `.replace("\n", "\r\n")` and `.removeSuffix("\n")`), run through add, duplicate, move,
   remove, and a new-row append; each result keeps the separator (no bare `\n` in a CRLF result) and the presence or
   absence of the final break, and equals the LF result with the same transformation.
2. **Lyrics between grids**: a text `grid A`, `"Some words"`, `"{comment: Softly}"`, blank, `grid B`, `grid C`;
   duplicate A (the copy right after A, the lyrics after the copy), remove B (the lyrics and comment untouched, one
   blank line gone), remove A (the same).
3. **A wide first row**: `"| G | C | D | G | Em | C |"` then `"| D |"`: appends land on the second row until it holds
   six bars, the seventh starts a third row.
4. **A counted multi-row grid**: `"|: G | C | D | G |"`, `"| Em | C | D | G :| x3"`; an append starts
   `"| A :| x3"` as the third row, the second row closed by a plain `|`, `sectionsOf(…).single().passes == 3`, and
   `heard` plays the three rows three times.
5. **A strum row under the last row**: `"| G | C | D | G |"`, `"|S d u d u | d u d u | d u d u | d u d u |"`; an
   append adds `"| A |"` after the strum row, which is unchanged and still plays under the first row.

No test is ever `@Ignore`d. A test that fails on a real defect means this plan fixes that defect too, in its own commit
before the test's, in the file named above that holds it; a defect whose fix is not local stops the plan and goes to the
owner.

## Tests

The plan is its tests: `./gradlew :libs:chordpro:desktopTest`.
