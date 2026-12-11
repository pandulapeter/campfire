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

- Song details' app bar (`screens/songDetails`) holds the key chip: the key of the page's chords and, wherever it is not
  zero, the capo. It opens the **Playing sheet** (`dialogs/playing`: the transposition and capo steppers,
  `songView/firstSection`'s, and nothing else, U opening the tuner over it), read only mode's opening nothing; the dock's
  instrument card, or the song's menu, holds the tuner. The dock under the song
  (`screens/songDetails/dock`) starts its chords with the instrument card (instrument, tuning, and tuner) and ends in
  the **tempo chip**: the page's tempo, the bar lit while the click plays, and play and stop; the chip opens the **Tempo sheet** (`dialogs/playing`: the tempo stepper ending in Tap, the song's
  accents, and play and stop, U opening the tuner over it), read only mode's opening nothing. Both end in a quiet line (`OverridesNote`, scrolling
  with them) saying where what they change is kept, the setlist's entry or else the app, the accents always the app
  (`UserPreferences.beatLevels`), and that the song file stays as it is; the Playing sheet's leaves with its steppers.
  The Tempo sheet then offers a song with chords and no chart a backing made from them (`isBackingOfferedFor`, tested:
  the Backing tracks and the chords on), a `SuggestionRow` whose Add backing closes it and opens the editor on
  Visual adding backing to every section (`SongEditor.addsBacking`), one undo step; the editor's Save is the only write.
  **The instrument is changed where its diagrams are**: the dock's instrument card, the Tuner, Chords, and Scales tabs,
  onboarding, and the Preferences' Chords page; neither the Playing sheet nor the tuner sheet has it. Without diagrams and scale suggestions the dock is the metronome panel itself. The
  key chip, the dock, and the sheets are drawn at the interface's text size, never the song's; the editor's preview
  shows the four values in its About the song tiles.
