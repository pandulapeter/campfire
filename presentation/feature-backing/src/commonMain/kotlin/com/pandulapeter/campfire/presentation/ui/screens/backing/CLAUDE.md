<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation — ui/screens/backing

- **A main screen among the tools**, beside the Metronome (`CampfireDestination.Backing`, route `backing`, Ctrl / Cmd +
  its number), gone with the Backing tracks switch in Settings → Features. Nothing on it writes into the library: its
  state is the draft (`ui/backing`'s "The draft"), kept on the device.
- **Pinned**: the tempo (the song's tempo pill, Tap and a typed number included), the click, and play and stop on the
  New button's spot, as the Metronome tab's; then one row of the style pill, the time signature pill, and the key
  (`BackingSettingsRow`), the style pill giving up its width first. The step grid scrolls under them, within the
  360 × 640 dp budget.
- **The time signature** pill opens the shared `TimeSignaturePicker` in a sheet; a pick rewrites `{time}` and refits the
  style by beats (`ui/backing`'s "The draft"), so the style pill then offers that meter's built-ins.
- **The key** is the editor's text transposition stepper (`TextTranspositionControls`): it moves the draft's grid and
  `{key}` a semitone at a time, as the editor moves a file, never relabels; `?` where the draft names no key.
- **Every edit is written into the draft's text and handed to the player** (`BackingPlayer.update`), which takes it from
  the next beat, the loop keeping its place. A tempo writes `{tempo}`.
- **The click** under a backing is the backing's own (`BackingPlayer.toggleClick`), offered only while one plays: a click
  started alone here would count the Metronome tab's tempo, not the draft's. Its mark swings and pulses with the clicks
  heard (`rememberMetronomeIconBeat`, the visual beat switch followed), still while they are silent.
- **The style picker** is a dropdown of the built-ins of the grid's meter, each named by its file's English
  `name`; picking one loads a copy, never a link.

## The step grid

- **All of a pattern's bars in one sideways row** (`rowOf`), a bar line between each two, no bar chosen anywhere: a
  two-bar pattern is simply wider. A row per track, its head pinned, a cell per step; a cell is at least 36 dp, so a bar
  of eight fits at 360 dp, and the rest of the row scrolls sideways, every row together, a plain scroll never paged by
  the bar. The cells show the style line's own tokens (`x`, `R`, `-`, `~`), an accent as `X`, a rest as a dot.
- **One resolution for the whole style** (`gridResolutionOf`): eighths, triplets, or sixteenths of the beat, the coarsest
  the most tracks divide into. A coarser track is spread over it (`spreadBars`: holds after a melodic step, rests after
  a hit) and written back as it was until it is edited; an edit writes that track at the grid's resolution, every other
  line as it was.
- **A track the grid cannot edit says so** ("not editable here") and plays as written: one on the strum row, one of an
  instrument Campfire does not play, or one whose steps do not divide into the resolution.
- **A tap cycles a cell** (`cycled`): a drum through a hit, an accent, and a rest; another instrument through a rest,
  `R 3 5 7 8`, the whole chord, the held chord, and a hold.
- **The playhead** is worked out per frame from the last beat heard and the tempo (`litStepOf`), never past the beat's
  last step; nothing per step comes from the audio thread, and only a new lit cell recomposes. None in the count-in.
  The bar lit is the loop's bar round the longest pattern, so tracks of bars that divide it light right. The row does not
  scroll after the playhead: it would pull the row away from a bar being edited while another plays.

## The tracks

- **A head is the instrument alone** and opens the track's sheet (`BackingTrackSheet`, local to the screen, nothing to
  save): mute, solo, and volume, then the instrument as chips, Remove in the header while another track is left.
- **Mute, solo, and volume are the session's** (`BackingPlayer.trackMix`), never written: the format has no per-track
  level, and the mix kept is the per-device one by kind. Heard from the next beat; a head the mix silences is faded.
  Picking a style clears the mix; removing a track drops its place, the rest keeping theirs.
- **The instrument, Add track, and Remove are written** into the style (`StepGridTrackEdits.kt`, tested): a track added
  is a silent row at the grid's resolution; a melodic track moved onto a drum strikes where it struck and rests where
  it held, a drum moved onto a melodic instrument keeps its hits as chords struck.
- **A pattern is one bar or two** (the choice beside Add track, under the rows, only while the longest pattern is one of
  those): two plays the first bar twice until the second is edited; one keeps the first.
- Breadcrumbs: a style picked (by its kind), a cell edited, the time signature, a key move, a track added (its
  instrument), removed, re-instrumented, muted, or soloed, and the pattern's length, never what a cell holds. A volume
  is not logged, as the mixer's is not.
