<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Take a colour's end out with the colour it closes when Remove takes the colour out on the Visual pane

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProBlockChanges.kt`,
new `libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProBlockChangeRemovalTest.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/VisualSectionEdits.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/VisualChangeSheetHost.kt`.
Lane V, after lane P (no file shared with P; `ChordProBlockChanges.kt` is outside lane C's files, and the tests go in a
file of their own because lane C's plan 05 adds to `ChordProBlockChangesTest.kt`).
**Challenged:** amended — tests moved to a new file (plan 05, another lane, edits `ChordProBlockChangesTest.kt`); a
directive of the setting with a selector between the start and its end is skipped, not taken for the end; a test of the
end the review's `withLinesColored` now writes inside a coloured stretch (the outer colour) added.

## Problem

Text color and Chord color on a line's More write the colour around the lines and, after them, a directive giving back
the colour in force before (`ChordProBlockChanges.withLinesColored`: a bare `{textcolour}` where the song set none).
Each shows on the pane as a chip. Remove in the colour's sheet takes out only the colour's own line
(`VisualChangeSheetHost`: `edits.itemRemoved(change.line..change.lastLine)`), so the end is left behind as a "Text
color ends" chip that now closes nothing. Seen on Android:

```
{textcolour: green}      →   {chordcolour: red}
{chordcolour: red}           And the …
And the …                    {chordcolour}
{chordcolour}                {textcolour}
{textcolour}
```

The bare end is harmless to the reading (the reader's colour, already in force) but is litter the player must find and
remove by hand, and it would swallow a colour later written above it.

## Fix

The end that only closes the colour removed is the next directive of the same setting **when it gives back exactly the
colour in force before the start** (bare where none was): taking both out leaves every line after them as it was drawn.
Any other next directive (another colour, or a bare end after a start inside a larger coloured stretch, which now ends
the outer colour) stays, so the rule never changes a colour the player did not remove.

1. `ChordProBlockChanges.withChangeRemoved(text: String, change: SongBlockContent.Change): String?` (public, KDoc in the
   file's voice): null where `change.line..change.lastLine` is no directive of `change.setting`. For a `TEXT_COLOR` or
   `CHORD_COLOR` change with a non-empty value and no selector (`change.selector == null`; one for an instrument is left
   alone, as `valueInForce` reads none), find the first line after `change.lastLine` that is a directive of that setting
   with no selector (scan with `ChordProLineScanner.read`, skipping source comments, delegated lines, and directives of
   the setting for an instrument, as `valueInForce` does by looking up the name as written); if its value (trimmed, unreadable counting as empty, as in `valueInForce`) equals
   `valueInForce(text, before = change.line, setting).orEmpty()`, take out that line first, then the change's lines, each
   with `ChordProBlockItems.withItemRemoved` (the later one first, so the earlier indices hold). Otherwise take out the
   change's lines alone. Every other setting: the change's lines alone, as today.
2. `VisualSectionEdits.kt`: `LaneEdits.changeRemoved(change: SongBlockContent.Change)` writing it in one `changeText`
   (one undo step), logging `Visual <setting> change removed`; `VisualChangeSheetHost`'s `onRemove` calls it instead of
   `itemRemoved` (move its `println` there).

No `CLAUDE.md` change: `ui/visual`'s "A change is a chip where it takes effect" covers it, and the rule is pinned by the
tests below.

## Tests

`ChordProBlockChangeRemovalTest`:

- `a colour removed takes the end that gives back the colour before it`: the text above, removing the `{textcolour:
  green}` change gives `{chordcolour: red}` / `And the …` / `{chordcolour}`; and a start whose end is
  `{textcolour: blue}` after `{textcolour: blue}` earlier in the song takes that end too.
- `a colour written inside another and removed takes the end giving the outer one back`: colour the line `b` of
  `{textcolour: green}` / `a` / `b` / `c` / `{textcolour}` red with `withLinesColored` (which writes `{textcolour: red}` /
  `b` / `{textcolour: green}`), then remove the red change: the text is the one before the colouring. Removing the outer
  green start instead keeps the inner lines and their `{textcolour: green}` end, so `c` stays green.
- `a colour removed inside another keeps the end, which now ends the outer one`: `{textcolour: green}` / `a` /
  `{textcolour: red}` / `b` / `{textcolour}`, removing red leaves `{textcolour: green}` / `a` / `b` / `{textcolour}`.
- `a colour's end removed, or a tempo, takes its own line alone`, a selector on the start (`{textcolour-guitar:
  green}`) takes its line alone, and a `{textcolour-guitar: blue}` between a start and its bare end is skipped, the end
  still taken.

Run `./gradlew :libs:chordpro:desktopTest --tests '*ChordProBlockChanges*'`; the wiring is two lines and needs no UI test.
