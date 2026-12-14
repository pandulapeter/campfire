<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Take out a section's "plays nothing" directive when a rename leaves the name that needed it

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProSungSections.kt`
(`withPlaysKept`), `libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProSungSectionsTest.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/CLAUDE.md` (one sentence in the bullet
"Sections are found by the parser's own `SectionGroup`s"; lane C's plans 04, 05, and 07 edit no `CLAUDE.md` there, so
no merge can meet it; were one to, the later lane rebases its sentence over this one). Lane: after plan 02 in the `presentation/song-view`
lane; touches no other `libs/chordpro` file (another lane owns `ChordProBlockTimings.kt`, `ChordProBlockChanges.kt`,
`ChordProSongBlocks.kt`'s block ends, `ChordProBlockItems.kt`, and the lyric line move).
**Challenged:** amended — the condition reads both texts with the directive taken out (as written, "plays none in the
renamed text" was always true, since the `none` is still in it), and the `grid/CLAUDE.md` overlap is settled.

## Problem

A part's name typed on the Visual pane is written on every keystroke
(`presentation/song-view/.../ui/workbench/VisualSectionSheetHost.kt`):

```kotlin
if (!isGone) edits.changeTextMerged(PartNameEdit(part.block)) { ChordProSongBlocks.withBlockRenamed(it, part.block, environment, label) }
```

`withBlockRenamed` ends in `ChordProSungSections.withPlaysKept(text, renamed)`, which, for a section that played nothing
and whose new label would bind a hidden grid, writes `{x_campfire_over: none}`:

```kotlin
was == null -> if (sungOver?.isImplicit == true) withSungOver(written, index, SungOverDirectives.NONE, styleName = null, times = null) else written
```

Typed letter by letter, a name passing through a grid's label leaves that directive behind. Proved with a probe over
the library: with `{start_of_grid: Bridge}` + `{x_campfire_hidden}` and a verse (or a paragraph) holding `[G]One [C]two`,
renaming it to `verse` / `Bridge 2` one prefix at a time (`B`, `Br`, …, `Bridge`, `Bridge `, `Bridge 2`) gives

```
{start_of_verse: Bridge 2}
{x_campfire_over: none}
[G]One [C]two
{end_of_verse}
```

while renaming it to `Bridge 2` in one call writes no directive. The same with a grid labelled `Verse` and "Verse 2".
At `Bridge` the label binds, `none` is written; at `Bridge 2` the directive blocks the label (it binds nothing now
anyway), so the section plays nothing before and after and `withPlaysKept` leaves the text alone. Harmless to playback;
clutter in the user's file that a one-go rename would not have written. Relabelling a hidden grid letter by letter
(`ChordProGridSections.withLabel`, also through `withPlaysKept`) leaves the same stray directive in the sections the
passing label bound (by the same reasoning; not probed, so its test below confirms it first).

## Fix

Options:

- **A (recommended, smaller): make `withPlaysKept` symmetric.** It writes `none` where a new name would bind a section
  that played nothing; let it take out a `none` that only the old name needed. In the fold, where `was ==
  after.played(index)` and `was == null`: if the section's directive in [text] is exactly `none` with no style and no
  times (what `withPlaysKept` itself writes: `before.groups[index]` has a directive line naming
  `SungOverDirectives.NONE` and no style line), and, with that directive taken out of each, the section would
  play a grid in [text] (its old name bound one) but none in [renamed] (its new name binds none), write `withSungOver(written, index, name = null, styleName = null, times =
  null)`. "Without the directive" is a `Reading` of the text with it taken out (`withSungOver(..., null, ...)`), so two
  more readings per such section only, and only for sections holding a bare `none` directive, which are rare. Stateless,
  inside `ChordProSungSections.kt`, and also cleans the grid relabel. A `none` the user wrote for a section whose name
  binds nothing either way is kept: the condition asks that the old name needed it. One the user wrote on purpose
  where the old name needed it is taken out too, a one-go rename included (today it stays): what the section plays is
  unchanged, a rename back writes it again, and `grid/CLAUDE.md` already has No backing write `none` only where the
  section would otherwise be bound, so the text ends in the form the app's own writers give it.
- B: run `withPlaysKept` against the text as it was when the typing run started. The merge key (`PartNameEdit`) lives
  in `LaneEdits.changeTextMerged` and the editor's undo history, which keep no base text a callback can read; it means
  new state in `presentation/song-view` and still leaves the grid relabel's form. Not recommended.

With A, also update `withPlaysKept`'s KDoc ("one a new label would bind that played nothing says
([SungOverDirectives.NONE])" gains "and one whose `none` only its old name needed has it taken out again") and
`grid/CLAUDE.md`'s bullet "A rename keeps what every section plays (`withPlaysKept`): one a new label would bind that
played nothing says `none`" with ", and says it no longer once the label binds nothing".

Check `withSungOver(name = null)` takes out the section's style lines too (it does: `group.styleLines` are removed): the
"no style line" condition above keeps a styled section's lines.

## Tests

In `ChordProSungSectionsTest` (pure functions):

- Renaming a verse beside a hidden grid labelled `Bridge` to `Bridge 2` one prefix at a time through
  `ChordProSongBlocks.withBlockRenamed` gives the same text as renaming it in one call (the probe above, as a test), and
  the same for a paragraph part.
- Renaming to `Bridge` still writes `{x_campfire_over: none}` (existing behaviour, `RenamesKeepPlaysTest`), and renaming
  that result back to `Bridge 2` takes it out; what every section plays (`ChordProSungSections.sectionsOf(...).map {
  it.grid }`) is unchanged at each step.
- A `none` written by hand in a section whose label binds nothing before or after is kept by a rename.
- A hidden grid relabelled letter by letter through `ChordProGridSections.withLabel` passing a section's kind leaves the
  same text as in one go.

Run `./gradlew :libs:chordpro:desktopTest`; the existing `RenamesKeepPlaysTest` and `SungOverNoneTest` must stay green.
