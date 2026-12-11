<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation — ui/screens/metronome

The Metronome tab. The click's lifecycle is in `ui/metronome/CLAUDE.md`.

- **The tab's `MetronomePanel` is never hidden**, so the click plays as on a song and can be stopped however far the
  page is scrolled. Its play button sits where the list screens' New button does (as the Tuner's play circle), at the
  window's end whatever the page width cap. Its beats are as wide as the page under them, both centered on the window
  (`MetronomePanelRow`), as the Tuner's display and page are.
- A beat tap cycles accent, plain, and muted, stored per signature here (the dock's and the Tempo sheet's store them
  for that song).
- Tempo: never highlighted and no reset, since it overrides nothing; the Italian marking is notation, not translated,
  and read from the felt beat (a third of the clicks in a compound meter, `TimeSignature.isCompound`).
- `MetronomePlaybackSection` (`ui/metronome`, the Click section, also the Preferences' Metronome page, drawn the same)
  applies to a song's click too (Subdivision included: clicks per beat, 1 to 4, not note names, which depend on the bar
  and do not fit a phone), Tempo change (next bar or next beat for a new song or stretch) only to it. Volume zero is the
  mute (no mute switch); Vibrate shows only where there is a vibrator.
- The screen is kept on while a click plays. Every way onto the tab clears the back stack, so no song is behind it.
