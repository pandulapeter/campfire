<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# data/model/preferences

- Enum `id`s are persisted; never change them. `areChordsEnabled` is stored as the inverse `isLyricsOnlyModeEnabled`.
- **Per-song maps keyed by file name** (`transpositions`, `tempos`, `capos`, `beatLevels`, `foldedSections`) are listed
  in `withSongRenamed` and `withoutSongOverrides` and nowhere else (`UserPreferencesSongMapsTest`).
- Synced through `preferences.json`, never exported: `chordVoicings`, `tagColors` (never pruned when a tag's last song
  goes), and the per-song transpositions, tempos, capos, and `beatLevels`. Local only: `instrument`/`tunings`,
  `toolCapo` (a neck's, like the instrument), `areScaleNoteNamesShown`, `foldedSections` (one reader's choice),
  `tunerSettings`, `backingMixer` (one room's mix, never in a song's file), `backingCountInBars` (0 to 2),
  `isBackingTextShown` (the Backing screen's Visual or Text; its draft is a file of its own, `data/CLAUDE.md`),
  `randomPicksSeed`, `seenWhatsNewVersions`, `isOnboardingPending` (default false so old installations skip
  onboarding), `demoLibraryContentHashes` (sync prefers the cloud's copy of an untouched demo file), `songOpens` /
  `isSpreadTheWordShown` (asked once per device), `isChristmasCardDismissed`, `isMetronomePlayed` / `isBackingPlayed`
  (the halo around a play button, until its screen first plays) / `isSongBackingPlayed` (until song details' backing button is first pressed), and `updateCheck` (the day the update check last had an answer, once
  per installation and UTC day, the version it named, and the version dismissed and when). Song filters are never
  stored.
- `instrument` ids are the tuner's standard tuning ids and, for the five with shapes, `:libs:chordpro`'s; `ofTuningId`
  matches by longest prefix; the twelve-string's id names no tuning. `tunings` has no entry for standard; unknown ids
  (here and in `chordVoicings`) are kept as they are.
- `MetronomeSettings` stores the metronome's own ids, so this module depends on nothing; volume zero is the mute.
- `MIN_FONT_SCALE` bounds the whole song details screen, not only the lyrics.
