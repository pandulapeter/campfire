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
  (`songView/firstSection`'s) and nothing else. The dock's tempo chip (`screens/songDetails/dock`) opens the **Tempo
  sheet**: the tempo stepper ending in Tap, the song's accents, and play and stop. In read only mode neither chip opens
  anything; U opens the tuner over either sheet.
- Both end in a status (`OverridesNote`, scrolling with them): "As in the song file", or, while the song plays
  otherwise, where the change is already kept, in Song defaults' words ("Adjusted for this setlist", "Adjusted in the
  library"), and Move to song file, an outlined tonal pill with a file's icon (`rememberSaveToSong`, `ui/playing`),
  never a filled or header action, never disabled: a state and a move, not a hint and a Save, since doing nothing keeps
  the change too. **Its room is kept whatever it says**: the sheet stands on the window's bottom, so a row coming or
  going would move the stepper being pressed. The accents are never the file's and are not named.
- The Tempo sheet then offers a song with chords and no chart a backing made from them (`isBackingOfferedFor`, tested:
  the Backing tracks and the chords on), a `SuggestionRow` whose Add backing closes it and opens the editor on Visual
  adding backing to every section (`SongEditor.addsBacking`), one undo step; the editor's Save is the only write. A
  song with a chart gets a row in its place saying where its backing is changed (`isBackingEditedFor`, tested), whose
  Edit backing opens the editor on Visual: song details only plays it.
- **The instrument is changed where its diagrams are**: the dock's instrument card, the Tuner, Chords, and Scales tabs,
  onboarding, and the Preferences' Chords page; neither the Playing sheet nor the tuner sheet has it.
- The key chip, the dock, and the sheets are drawn at the interface's text size, never the song's.
