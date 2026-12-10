<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Leave a section's own sung-over and groove lines out of what it holds, so the Visual pane stops showing them as "Other lines"

**Kind:** bug (ux)  ·  **Severity:** medium  ·  **Platforms:** all
**Files:**
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProSongBlocks.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProSongBlockContents.kt` (KDoc),
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProBlockContentsTest.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/visual/CLAUDE.md`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/EditorVisualContentsTest.kt`

## Problem

After Chart from chords (Show the chart off) on Home on the Range, every verse the hidden grid is sung over shows, right
under its head ("Verse 1", "Sung over Verse 1"), a read-only row **"Other lines" · Edit on Text** before its words
(`/private/tmp/claude-501/s/645932374384/scratchpad/ux/p3-light-01-visual-after-chart.png`). The row is the section's
own `{x_campfire_over: …}` line (and a groove line after it, where the section plays a groove of its own), which
`ChordProSungSections.withSungOver` writes right after the section's start line (`group.insertAt`). The head already says
what that line says ("Sung over …", the groove chip) and the part's sheet edits it, so the row only reads as something
the pane cannot show.

The cause is in `:libs:chordpro`: `SongBlock.contents` (`eebb8c17a`, 2026-12-10) skips only the section's start, end,
or heading line, and names any other directive that is not a comment `Kind.OTHER`
(`ChordProSongBlockContents.contentsOf`):

```kotlin
val kind = kindOf(line) ?: SongBlockContent.Kind.OTHER.takeIf { directive != null && style == null }
```

with the skipped lines from `ChordProSongBlocks.ownLinesOf`:

```kotlin
private fun ownLinesOf(group: SectionGroup, lines: List<String>): Set<Int> = when {
    group.isExplicit -> setOfNotNull(group.startLine, group.endLine.takeIf { isEndLine(lines[it]) })
    group.isParagraph -> emptySet()
    else -> setOf(group.startLine)
}
```

The range read starts at `group.firstLine`, which counts the `{x_campfire_over}` and groove lines heading the section
too, so those show as "Other lines" above the head's words as well.

## Fix

In `ChordProSongBlocks.ownLinesOf`, add the group's own backing lines, which `SectionGroup` already records:
`group.directiveLines` (every `{x_campfire_over}` read in it or heading it, unreadable ones included) and
`group.grooveLines` (every `{x_campfire_groove}` of it), for all three cases (explicit, paragraph, heading). They are
then neither a line nor other content of the section, as its start line is not. Update the KDoc of `contentsOf` and of
`ownLinesOf` ("its start, end, or heading, and its sung-over and groove lines"). An unreadable `{x_campfire_over}` is
also left out: the editor's problem marks (`ChordProProblems`) already name it on Text.

Nothing else reads `SongBlock.contents` for these lines: check with `git grep -n "\.contents" -- presentation libs` at
execution that no caller (the Visual pane's `partContentsOf`, `onlyContentKindOf`, Edit on Text's line numbers) counted
on the row. A section whose only content was such a line now has empty contents, which `partContentsOf` already handles
(`block.contents.ifEmpty { … }`).

Add to `ui/visual/CLAUDE.md`'s "a head over what it holds" sentence: a section's own sung-over and groove lines are its
head's, never shown as other content.

## Tests

- `ChordProBlockContentsTest`: a verse holding `{x_campfire_over: Verse 1}` and `{x_campfire_groove: Folk}` after its
  start line, and one with them heading it, give contents of its lyric lines only; a verse holding another unknown
  directive (`{x_foo: bar}`) still gives an `Other` run.
- `EditorVisualContentsTest`: a song with a hidden grid and a verse sung over it draws no `visual_content_other` row in
  that verse (the existing tests' file of other contents keeps its row).
