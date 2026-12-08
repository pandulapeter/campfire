# Say what a repeat taken off a section leaves of a final or double bar line, and pin it

**Kind:** bug (lossy round trip)  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/GridSectionPasses.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/CLAUDE.md` ("Writing: sections"),
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProGridSectionsTest.kt`
**Challenged:** sound — `git log cfc99bd0f..HEAD -- '*GridSectionPasses*'` is empty, so the final-bar-line fix did not land and the plan stands (not dropped); both quoted `withPasses` lines exist as quoted.

**Drop this plan if** `git log --oneline cfc99bd0f..HEAD -- libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/GridSectionPasses.kt`
shows the review's own fix of the final bar line landed (the review's fixer was told to fix it only where a lossless
local fix exists); then only check that its test pins both cases below.

## Problem

`GridSectionPasses.withPasses` writes the passes by overwriting the section's outer bar lines, whatever kind they were:

```kotlin
edit.write(lastLine, withEnd(lastText, closing = if (isRepeated) REPEAT_END else BAR_LINE, count = passes.takeIf { it > 2 }))
…
edit.write(firstLine, withStart(firstText, opening = if (isRepeated) REPEAT_START else BAR_LINE))
```

`passesOf` reads `| G | C |.` as one pass (a `FINAL` closing neither opens nor closes a repeat), so the section sheet
offers passes. Going to 2 writes `|: G | C :|`; going back to 1 writes `| G | C |`: the final bar line the user (or
another app) wrote is gone. A `||` opening the first bar goes the same way (`|| G |` → `|: G |` → `| G |`). It costs a
drawn final or double bar line, never a heard bar, and an Undo brings it back; it breaks `grid/CLAUDE.md`'s "every
other character of an edited line is kept" only in this sense, since the bar line is the one edited.

No local fix is lossless: once `|.` is overwritten by `:|`, the text holds nothing saying what was there.

## Fix

Options:

- **(a, recommended)** Keep the behaviour and say it: in `grid/CLAUDE.md`, "Writing: sections", after "Passes are the
  grid's own signs…", add "Repeat signs replace the section's outer bar lines, so a final (`|.`) or double (`||`) one
  given a repeat is a plain bar line once the repeat is taken off." and the same sentence in `withPasses`' KDoc. Cheap,
  honest, and the Undo restores it.
- **(b)** Write `|.` back as the closing for one pass where the grid is the text's last section, since a chart's last
  bar conventionally ends so. Not lossless either: a grid that ended in a plain `|` gains a `|.` the user never wrote,
  so a 1→2→1 round trip changes a byte; reject.
- **(c)** Refuse passes on a section whose outer bar lines are `|.` or `||` (`passesOf` returns null, the sheet hides
  passes). Lossless, but hides a control for a cosmetic bar line, and any chart typed in the usual style (`|.` at the
  end) loses the passes control; reject.

## Tests

In `ChordProGridSectionsTest`, one test pinning (a): `chart("Verse" to "| G | C |.")` through `withPasses(…, 0, 2)`
gives `"|: G | C :|"` and back through `withPasses(…, 0, 1)` gives `"| G | C |"`; `"|| G | C |"` likewise gives
`"|: G | C :|"` and then `"| G | C |"`; `heard(…)` plays G C once at the end of both.
