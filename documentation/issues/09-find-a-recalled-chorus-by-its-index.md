<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Find the section group a `{chorus}` recalls by the index the parser recorded, not by comparing sections

**Challenged:** amended — the index to record is that of the chorus's first *section* (where `pieces` is started), not the first element of the recalled `pieces`, which may be an opening comment (`commentsOpening`) that no group starts with; `recalledFrom` goes last in `SongReading` so the 13 `val (song, groups) = readAsWritten(…)` destructurings stay valid; `withChorusesRecalled` has one caller (the parser), so it may simply return the richer result; the cost profile is stated as it is (mostly cheap index checks, still quadratic).

**Kind:** performance (and a latent mismatch)  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/syntax/ChordProChorusRecalls.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/syntax/SongReading.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/ChordProParser.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProSungSections.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProSungSectionsTest.kt`

## Problem

`ChordProSungSections.sectionsOf` (behind the public `sectionsOf(text)` and `problemsOf`, run again on every edit in the
editor's Visual pane and Shortcuts) finds the group a recall repeats by comparing whole sections:

```kotlin
is ChordProBlock.ChorusRecall -> {
    val pieces = block.blocks.filterIsInstance<ChordProBlock.Section>()
    val chorus = pieces.firstOrNull() ?: return@forEachIndexed
    val index = reading.groups.indexOfLast { it.blocks.first() < blockIndex && song.blocks[it.blocks.first()] == chorus }
    if (index >= 0) add(index, blockIndex, pieces, block.label ?: chorus.label, isRecall = true)
}
```

For each recall `indexOfLast` walks the groups from the song's end back to the recall's chorus: every group after the
recall fails the cheap `<` check, and each candidate before it is compared by data-class equality, which walks the
section's lines where the sections are alike. A song of many choruses, each recalled, costs groups × recalls steps
(mostly index checks, deep comparisons where like choruses stand between): quadratic. `Reading` normalizes the notation (`ChordProNotation.normalized`), so the recall's copy is not
the same instance as the group's block, and every comparison goes deep.

The parser already knows the answer. `ChordProChorusRecalls.withChorusesRecalled` picks the chorus for each recall by
index (`choruses[chorusIndex]`, "the last one that was over by the time the recall is reached") and throws the index
away.

Equality can also pick the wrong group. A recall standing inside a chorus (in a tab written there) repeats the chorus
*before* that one. If the chorus it stands in begins with a section equal to that earlier chorus's first section,
`indexOfLast` finds the one it stands in.

## Fix

1. `ChordProChorusRecalls`: alongside the blocks, return for each recall block the block index of the first section of
   the chorus it carries. It already holds `lastPieceIndex` per chorus. Record also the `index` at which a chorus's
   `pieces` list is started (`pieces = if (block.type == SectionType.Chorus) (blocks.commentsOpening(index) + block)…`):
   that `index` is the chorus's first `Section`, which is what a `SectionGroup`'s `blocks.first()` names. Do not take the
   first element of `pieces`: it may be an opening comment, which no group starts with. Leave a recall past the budget,
   or with no chorus, unmapped. `withChorusesRecalled` has one caller, `ChordProParser.readAsWritten`, so it may return a
   small result type (blocks and the map) instead of a second function.
2. `SongReading` (internal) gains `recalledFrom: Map<Int, Int>` (recall block index → first section block index) as its
   **last** property, filled by `ChordProParser.readAsWritten`; callers destructure `val (song, groups) = …` and keep
   working. Its indexes are those of `song.blocks`, which `Reading` normalizes block for block.
   Check that `normalized` keeps the block list's indexes, as it maps blocks one to one.
3. `ChordProSungSections.sectionsOf`: `val index = reading.recalledFrom[blockIndex]?.let(groupAt::get) ?: return@forEachIndexed`,
   where `groupAt` is the map from a group's first block to its index, already built above. Delete the equality scan.

## Tests

In `ChordProSungSectionsTest` (`libs/chordpro` `commonTest`):

- **Behaviour:** two choruses with identical lines, each followed by `{chorus}`. Each recall's `LyricSection.section`
  is the index of the chorus right before it. Today the second recall also passes, so add the case where equality picks
  wrongly: a recall written inside a tab within the second chorus, whose first piece equals the first chorus. It must
  resolve to the first chorus's group, as `ChordProChorusRecalls` decides. If such a text cannot be built so that the
  two first sections are equal, keep the simpler test and say so in the commit.
- **Time:** `assertTakesTimeInProportion` (the module's `TimeInProportion.kt`), following root `CLAUDE.md`'s rule: the
  whole against a sixty-fourth of it, never a fixed bound.
  - Use `inputOf(size) = "{title: S}\n" + "{start_of_chorus}\nLa la la la\nLa la la la\n{end_of_chorus}\n{chorus}\n".repeat(size)`.
    The recall budget is proportional to what the song writes, so every recall carries its chorus.
  - Use `read = { ChordProSungSections.sectionsOf(it) }`, with `wholeSize` large enough that the whole takes tens of
    milliseconds once linear (start at 6,400 and adjust).
  - Today it grows about 4,096× between the two sizes and fails. After the fix it grows about 64×.
