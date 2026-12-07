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
  New button's spot, as the Metronome tab's; then the style pill. The step grid scrolls under them, within the
  360 × 640 dp budget.
- **Every edit is written into the draft's text and handed to the player** (`BackingPlayer.update`), which takes it from
  the next beat, the loop keeping its place. A tempo writes `{tempo}`.
- **The click** under a backing is the backing's own (`BackingPlayer.toggleClick`), offered only while one plays: a click
  started alone here would count the Metronome tab's tempo, not the draft's. Its mark swings and pulses with the clicks
  heard (`rememberMetronomeIconBeat`, the visual beat switch followed), still while they are silent.
- **The style picker** is a dropdown of the built-ins of the grid's meter (4/4 for now), each named by its file's English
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
- Breadcrumbs: a style picked (by its kind) and a cell edited, never what it holds.
