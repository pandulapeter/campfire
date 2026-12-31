<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->


# :presentation — ui/songView/firstSection

What sets the values of how a song is played, which song details' app bar, dock, and sheets use. No page draws them as a
section of the song (the editor's are its About the song sheet's, from its title): song details' app bar's key chip
(`screens/songDetails`) names the key and capo, its Playing sheet (`dialogs/playing`) holding the transposition and capo
steppers (`TranspositionControls`, `instrument/CapoControls`) and the keys to pick by name (`SongKeyPicker`), and its
dock (`screens/songDetails/dock`) the tempo on its tempo chip, whose Tempo sheet holds the tempo stepper
(`metronome/TempoStepper`); the values and what steps them are `rememberSongPlayingControls`'s (`SongPlayingControls`).

- The transposition reads the key of the page's chords where the song names one (semitones only said aloud), else the
  reader's semitones; where that key names the shapes above a capo, the sheet says so.
- `SongMetronomeTool` is what the dock's tempo chip says and opens; the tuner is the song's menu's and the Playing
  sheet's, never the dock's.
