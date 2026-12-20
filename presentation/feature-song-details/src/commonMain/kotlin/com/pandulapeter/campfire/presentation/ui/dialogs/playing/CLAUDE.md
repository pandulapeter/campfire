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
- Both end in a quiet line (`OverridesNote`, scrolling with them) saying where what they change is kept, the setlist's
  entry or else the app, the accents always the app (`UserPreferences.beatLevels`), and that the song file stays as it
  is; the Playing sheet's leaves with its steppers. Save to song ends the line while there is something to write
  (`rememberSaveToSong`, `ui/playing`), sliding in and out, never disabled.
- The Tempo sheet then offers a song with chords and no chart a backing made from them (`isBackingOfferedFor`, tested:
  the Backing tracks and the chords on), a `SuggestionRow` whose Add backing closes it and opens the editor on Visual
  adding backing to every section (`SongEditor.addsBacking`), one undo step; the editor's Save is the only write.
- **The instrument is changed where its diagrams are**: the dock's instrument card, the Tuner, Chords, and Scales tabs,
  onboarding, and the Preferences' Chords page; neither the Playing sheet nor the tuner sheet has it.
- The key chip, the dock, and the sheets are drawn at the interface's text size, never the song's.
