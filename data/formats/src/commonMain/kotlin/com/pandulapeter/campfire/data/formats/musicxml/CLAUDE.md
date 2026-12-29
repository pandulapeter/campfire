<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# data/formats/musicxml

A MusicXML score read into `MusicXmlScore`, and that written as one ABC tune.

- **ABC is the source from then on**: the song keeps no MusicXML, since the app draws, plays, transposes, and edits ABC
  already, and a second notation format would need all four again. No code is taken from xml2abc or music21 (their
  licenses), only from the specifications.
- **Notes keep their written pitch, chord symbols and the key are what sounds**, over a transposing part too, so the
  verses, `{key}`, and the backing agree. abc2svg's `transpose=` moves only the sound.
- **Dropped, never approximated**: dynamics, page layout, cue notes, ottava lines (their pitches are read as heard),
  slurs between voices, tablature staves repeating the staff above, nested tuplets' inner ratio, and
  microtones. A hidden note is an unseen rest.
- Tempo changes are the first part's, and all or none: ABC prints every one, so those a score only plays would cover
  the staff in numbers, and without them a shown "rit." would never end.
- A tie or slur is written only where both ends are in one voice, and an accidental wherever the key and the measure
  before it would give another pitch: ABC has no half of either, and a wrong accidental still looks like music.
- A note whose length no one shape (up to two dots, in whole 128ths) has is written as several tied; abc2svg refuses
  others and drops the rest of the line.
- Chord symbols of a part stand over its notes only where each has one under it; else all of them go to a voice of unseen
  rests, since ABC has no other place for a chord between two notes.
- Bad numbers and malformed files give no song or a poorer one, never an exception. `MusicXmlPerformanceTest`
  (`:data:source:local:implementation`) plays what is written through abc2svg against the score's own notes: a change
  here is judged by that, not by how the ABC reads.
- **Never more than the app draws** (`MusicXmlToAbc.MAX_TUNE_LENGTH`, `MAX_TUNE_VOICES`): a score with too many parts
  keeps those that fit, the sung ones first, and says how many it left out, which the import review shows. Voices are
  counted before they are built, since each costs a list per bar however little the file holds.
