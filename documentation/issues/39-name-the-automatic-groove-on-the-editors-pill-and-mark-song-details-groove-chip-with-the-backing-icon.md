<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Name a song's automatic groove "Automatic" on the editor's pills, and mark song details' groove chip with the Backing icon

**Kind:** ux  ·  **Severity:** medium  ·  **Platforms:** all
**Files:**
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingSettingsRow.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/GrooveFoldRow.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/CLAUDE.md`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/songView/GridBackingControls.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/songView/CLAUDE.md`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/EditorGrooveFoldTest.kt`
**Challenged:** amended — the claim that the heading's chips "travel to a new row" was wrong (`SectionTitle` lays the name and the chips in one `Row`, the name wrapping first), so the check now names what can move a page and asks for the icon outside the name's `AnimatedContent`; the fold row's fallback is changed in `GrooveFoldRow` itself (it is drawn only on a song), so `BackingWorkbench.kt` leaves the Files.

## Problem

1. **The song editor's Groove pill reads "Starting point" where the song plays the automatic groove**
   (`/private/tmp/claude-501/s/645932374384/scratchpad/ux/e3-01-groove-pill.png`, House of the Rising Sun, which names no
   groove): the pill is the groove the song plays, and its text falls back to the picker's title
   (`BackingSettingsRow.kt`):

   ```kotlin
   val title = stringResource(if (isSongs) Res.string.groove_starting_point else Res.string.backing_groove)
   PickerChip(
       modifier = Modifier.weight(1f, fill = false),
       text = style?.name ?: title,
       onClickLabel = title,
       onClick = { isPickerOpen = true },
   )
   ```

   Folded, the same song's first pill reads "Groove" (`GrooveFoldRow`'s `grooveName ?: stringResource(Res.string.backing_groove)`,
   `/private/tmp/claude-501/s/645932374384/scratchpad/ux/e2-06-visual.png`), while song details names the same groove
   "Automatic" (`backing_groove_automatic`). Three names for one thing, one of them the name of a sheet.
2. **Song details' groove chip reads only "Automatic"** beside a section's play chip
   (`/private/tmp/claude-501/s/645932374384/scratchpad/ux/s-light-07-rising-play-in-view.png`, "Intro ▶ Automatic"):
   "Groove:" is only in its content description (`GrooveChip` in `GridBackingControls.kt`,
   `textResource(Res.string.song_details_backing_groove, name)`). Next to a play chip, a guitarist reads "Automatic" as
   automatic scrolling, which song details also has. The owner's dock rulings: icons name controls, and no chevrons.

## Fix

1. **A song's automatic groove is "Automatic"** wherever the editor names the groove a song plays (`isSongs`):
   - `BackingSettingsRow`: `text = style?.name ?: if (isSongs) stringResource(Res.string.backing_groove_automatic) else title`;
     the press's label stays the picker it opens (`onClickLabel = title`, "Starting point").
   - `GrooveFoldRow`: its fallback for no groove name becomes `backing_groove_automatic`. It is drawn only where
     `grooveFold` is given, which is the song editor alone (the Backing screen passes none), so no caller passes
     anything new and `BackingWorkbench.kt` is unchanged.
   No new string. Song details' groove sheet title already says "Song's groove" on the automatic style (unchanged: it
   is the sheet of the song's groove, not a pill naming it).
2. **The groove chip carries the Backing icon** (`Res.drawable.ic_backing`, the Backing screen's and the Preferences'
   Backing page's icon) before its name, the way the tempo chip carries the metronome mark: in `GrooveChip`, a `Row`
   inside the `Surface` with an `Icon(painterResource(Res.drawable.ic_backing), contentDescription = null)` sized
   `lineHeightOf(style) * 0.8f` (no taller than the text line, so `backingChipHeight` and the song's measure are
   unchanged), 4 dp before the name, tinted the chip's content colour; the content description stays "Groove: …". The
   icon stands outside the name's `AnimatedContent` (only the name crossfades when the groove changes), and the chip's
   padding stays `GROOVE_HORIZONTAL_PADDING` on both sides (symmetric, per the dock rulings). The icon is drawn on own
   and song grooves alike, and the chip keeps its `maxLines = 1` with an ellipsis on the name only. `ic_backing` is a
   still drawing (the main menu's Backing icon does not swing; only the Metronome's does), so it carries no state of
   the player. Read only mode has no groove chip (its play chip stays), so nothing changes there.
3. Docs: `ui/workbench/CLAUDE.md` ("naming the groove edited (else "Groove")" becomes "(a song's automatic one
   "Automatic")"; the Starting point pill sentence) and `ui/songView/CLAUDE.md`'s "a groove chip after it" (with the
   Backing icon).

Checked: the chip's height is the heading's (unchanged); its width grows by the icon and its gap (about 20 dp at the
default text size). The chips do not move to a row of their own: `SectionTitle` draws the name and `afterHeader` (these
chips) in one `Row`, the name weighted to wrap first where the chevron is at the end, so a long heading beside them on a
360 dp page wraps 20 dp sooner, and a wrapped heading is a taller section. Run `PageCountTest` and the song details
backing UI tests (`SongBackingTest`, `SongChartBackingTest`): they must keep their page counts; where one loses a page,
say so in the report with the song and the window (the owner has accepted a page for a clearer control before, in the
dock rulings), rather than shrinking the icon below the line. 200 % font:
the icon scales with the line height.
Hebrew: the `Row` mirrors, the icon before the name in reading order. Wide window: no change. Order: after plan 36 and
before plan 41 (all three edit `BackingSettingsRow.kt`; this one changes only the pill's `text`).

## Tests

- `EditorGrooveFoldTest`: on a song with no groove of its own, the folded row's first pill reads
  `backing_groove_automatic`, and unfolded the Groove part's pill does too, its press still opening the Starting point
  picker.
- The groove chip's icon is decoration: no test asserts it; `SongBackingTest` and `SongChartBackingTest` keep finding the
  chip by its "Groove: Automatic" description.
