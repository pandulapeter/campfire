<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation — ui/phrase

What the scale and chord sheets play: their notes once, plucked (`:libs:metronome`'s phrases), at the tuner's
reference pitch, the tuner switched on or not.

- **One player for both** (`PhrasePlayer`): starting one stops the other, a second press stops it, and every stop is
  a fade, never a cut. A playing click goes on under it, on the same clock and output.
- **Nothing outlives its sheet**: it stops as its sheet closes or is covered (`SoundLifetime`) and on ON_STOP.
- The highlight follows what is heard: the engine cues a hit by the output's playback position, a lead early for a
  highlight that travels (the scale's circle), never by a timer started at the tap.
- A refusal (focus taken by a call) or the output going puts the button back to Play; each start, stop, and ending is a
  breadcrumb.
- iOS plays it as a preview: the playback category mixed with others, so the silent switch never mutes a tap's notes
  and the user's music keeps playing under them.
