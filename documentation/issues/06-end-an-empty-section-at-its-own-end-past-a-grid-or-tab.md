<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# End an empty lyric environment at its own end line when it holds an empty grid or tab

**Kind:** bug (editing)  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/EmptyLyricEnvironments.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProEmptyBlocksTest.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/CLAUDE.md` (the `EmptyLyricEnvironments` sentence, if it needs the nesting)

## Problem

`EmptyLyricEnvironments.spansOf` finds the lyric environments the parser reads no section of, which the Visual pane
then draws, moves, duplicates, and removes as blocks. Any environment start closes the open span at its last line so far:

```kotlin
val started = ChordProEnvironments.startOfEnvironment(directive.name)?.lowercase()
if (started != null) {
    close(last)
    if (line.index !in sectionStarts && started !in lineModes && started !in ChordProEnvironments.delegateEnvironments) {
        open = line
        ...
    }
    continue
}
if (ChordProEnvironments.endOfEnvironment(directive.name) != null) {
    close(lastWritten)
    continue
}
```

`lineModes` is `setOf(ChordProVocabulary.TAB, ChordProVocabulary.GRID)`. Those environments switch the kind of line
*inside* a section (root `libs/chordpro/CLAUDE.md`: "`SectionType` has no `Tab` or `Grid`"), but here a grid's or tab's
start closes the verse around it. For

```
{start_of_verse}
{start_of_grid}
{end_of_grid}
{end_of_verse}
```

the span is `{start_of_verse}` alone (`close(last)` with `last` still the start line). The grid's `{end_of_grid}` then
finds nothing open, and so does `{end_of_verse}`. The Visual pane's Remove on that block takes only `{start_of_verse}`,
and Move carries one line, leaving `{start_of_grid}`, `{end_of_grid}`, and `{end_of_verse}` behind as stray lines.

## Fix

Track a nested line-mode environment instead of letting it close the span:

- While a span is open, a `{start_of_grid}` or `{start_of_tab}` (any selector, `lineModes`) opens a nested run: keep
  `open`, set a `nested` flag, and move `last` to that line's `lastWritten`.
- Its `{end_of_…}` (an end whose environment is in `lineModes` while `nested`) clears the flag and moves `last` to its
  `lastWritten`, without closing the span.
- A non-blank, non-directive line inside the nested run is a grid's or tab's content. Whether that makes the
  environment no empty one depends on the parser: a verse holding a non-empty grid or tab is read as a section, its
  start then in `sectionStarts`, so it is never opened here. Keep today's `if (line.trimmed.isNotEmpty()) open = null`
  for such a line, so nothing reads it twice.
- Any other environment start still closes the span at `last` as today. That keeps *an empty environment left open ends
  at its last line that is not blank* (`{start_of_verse}` then `{start_of_chorus}`) unchanged.
- A span left open with a nested run open closes at `last`, as today.

`ChordProSongBlocks` builds the empty block's `firstLine`/`lastLine` from the span, so Remove, Move, and Duplicate take
the whole environment with no further change. The block's `contents` stay empty. Drawing the empty grid's quiet row
there is not part of this fix.

## Tests

In `ChordProEmptyBlocksTest` (`libs/chordpro` `commonTest`):

- *an empty section holding an empty grid ends at its own end line*: for the text above (after a `{title}` line, as
  `newSong` does), the one block's `firstLine to lastLine` is the verse's start and its `{end_of_verse}`.
- The same with `{start_of_tab-guitar}` / `{end_of_tab}` inside.
- `ChordProSongBlocks.withBlockRemoved` (or the remover the *an empty section is renamed duplicated moved and removed as
  any other* test uses) on that block leaves none of the four lines.
- `withBlockMoved` past a neighbouring section moves all four lines together.
- The existing tests, the open-ended one included, still pass.
