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

What the scale and chord sheets play: their notes once (`:libs:metronome`'s phrases), at the tuner's reference pitch,
the tuner switched on or not, in the voice of the player's instrument.

- **The instrument's voice** (`PhraseVoice.kt`, tested): the guitars the guitar's, the basses the bass, ukulele,
  mandolin, and banjo their own, the violin pizzicato, the keyboard an electric piano, Other the tuner's held tone. A
  held tone is never struck again: its chord is the arpeggio held to the end, with no strike (`ChordPhrase.kt`).
- **Courses** (`PhraseCourses.kt`, tested): where the tuner's `StringCourses` pair the strings (twelve-string,
  mandolin), every note is struck with its course's second string, fretted with it; the engine's voice detunes and
  delays it. A scale note takes the course of the highest string not above it, as in the first position.
- **A scale is played an octave down on the basses** (`scaleOctaveShift`), their own register. Not on the
  twelve-string: an octave down sounds like a guitar played low, its octave strings heard as one note; a twelve-string's
  scale over middle C is on its unison courses, as on the instrument, and its chords are where it is told apart.
- **One player for both** (`PhrasePlayer`): starting one fades out the other, ringing included, and every stop is a
  fade, never a cut. A playing click goes on under it, on the same clock and output.
- **The button shows Stop only while notes remain to be struck**: it turns back to Play as the last is heard, which
  rings on; Play then starts again over the ringing, fading it. The scale's circle ends with the last note.
- **Nothing outlives its sheet**: it stops as its sheet closes or is covered (`SoundLifetime`) and on ON_STOP, a
  ringing last note included.
- The highlight follows what is heard: the engine cues a hit by the output's playback position, a lead early for a
  highlight that travels (the scale's circle), never by a timer started at the tap.
- A refusal (focus taken by a call) or the output going puts the button back to Play; each start (with its voice),
  stop, and ending is a breadcrumb.
- iOS plays it as a preview: the playback category mixed with others, so the silent switch never mutes a tap's notes
  and the user's music keeps playing under them.
