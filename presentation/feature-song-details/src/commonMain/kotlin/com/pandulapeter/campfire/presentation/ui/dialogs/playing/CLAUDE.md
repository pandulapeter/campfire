<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation — ui/dialogs/playing

- The app bar's key chip (`screens/songDetails`) opens the **Playing sheet**: the transposition and capo steppers
  and the key (`songView/firstSection`'s), and nothing else. The dock's tempo chip (`screens/songDetails/dock`) opens
  the **Tempo sheet**: the tempo stepper ending in Tap, the song's accents, and play and stop. In read only mode neither chip opens
  anything; U opens the tuner over either sheet.
- **The key is picked by what sounds, a capo counted in, even where the stepper names the shapes above it**: a singer
  asks for a pitch, and a set picking shapes would play that many semitones too high. Its twelve chips are always from
  C, so none moves as the key or the capo does.
- Both end in a status (`OverridesNote`, scrolling with them): "As in the song file" (from a setlist adding that
  changes are for it only, said before one is made), or, while the song plays
  otherwise, where the change is already kept, in Song defaults' words ("Adjusted for this setlist", "Adjusted in the
  library"), and Move to song file, an outlined tonal pill with a file's icon (`rememberSaveToSong`, `ui/playing`),
  never a filled or header action, never disabled: a state and a move, not a hint and a Save, since doing nothing keeps
  the change too. **Its room is kept whatever it says**: the sheet stands on the window's bottom, so a row coming or
  going would move the stepper being pressed. The accents are never the file's and are not named.
- Neither sheet has a row for the song's backing: it is offered at the song's head (`screens/songDetails`), and changed
  in the editor.
- **The instrument is changed where its diagrams are**: the dock's instrument card, the Tuner, Chords, and Scales tabs,
  onboarding, and the Preferences' Chords page; never the Playing sheet, and the tuner
  and scale sheets only where the dock has no card.
- The key chip, the dock, and the sheets are drawn at the interface's text size, never the song's.
