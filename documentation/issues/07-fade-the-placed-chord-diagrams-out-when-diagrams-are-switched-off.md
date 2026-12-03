<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Fade a song's placed chord diagrams out when diagrams are switched off with the tuner in the dock's card

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** all
**Files:**
`presentation/feature-song-details/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/StagedSongFrame.kt`,
`presentation/feature-song-details/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/StagedSongFrameTest.kt`
**Challenged:** sound

## Problem

`rememberChordDiagrams` (`songDetails/RememberChordDiagrams.kt`) returns a non-null `ChordDiagrams` with no tuning
when the diagrams are off but the tuner is in the dock's card:

```kotlin
if (!areDiagramsShown && !isTunerInCard) return null
val chordTuning = preferences.chordTuning()?.takeIf { areDiagramsShown }
```

`isTunerInCard` is `isTunerEnabled && userPreferences?.isDockTunerEnabled != false` (`SongDetailsTools.kt`), so it is
true whenever the Tuner feature is on, which is the usual case. An instrument without shapes gives the same
`ChordDiagrams(tuning = null)`.

`rememberStagedSongFrame` (`songDetails/StagedSongFrame.kt`) decides whether diagrams are on from nullness alone:

```kotlin
hasChordDiagrams = frame.chordDiagrams != null,
```

so switching Preferences' diagrams off with the tuner in the card leaves the `SongLook` equal. No change is staged,
`leavingPartsOf(...).chordsSection` is never true, and the frame is drawn at once. `SongDetailsPage` builds the model
with `chordTuning = chordDiagrams?.tuning`, now null, so `prepareSongLyrics` collects no chords, `placedChordsOf` places
nothing, and the `RenderSection.Chords` a `{chord}` placed among the lines
(`SongChange.leavesWith`: `is RenderSection.Chords -> parts.chordsSection`) disappears in one frame as the new model
lands, with the lines below jumping up. This goes against "every user-caused change is animated". Switching
diagrams back on is equally unstaged.

Scope checked:

- Song details draws no Chords section at the song's end and no instrument pill in the song: it passes
  `showsPlayingSections = false` (`SongDetailsPage` → `SongLyrics` → `rememberShownSections`, which returns the song's
  own sections only), and the dock draws those. So only the placed diagrams are affected. The dock stages its own
  rows (`rememberDockStage`) from `chordDiagrams?.tuning` (`SongDockState`: `hasChordRow = chordDiagrams?.tuning != null`),
  which is already right.
- `LeavingParts.instrumentPill` is read only by `SongMetadataSection` (`leavingWith(change, change.leaving?.instrumentPill == true)`),
  which song details never draws. Its value here does not matter.
- `rememberStagedSongFrame` is used only by `SongDetailsPage`.

## Fix

In `StagedSongFrame.kt`, say whether the frame draws diagrams by its tuning, as the dock does:

```kotlin
hasChordDiagrams = frame.chordDiagrams?.tuning != null,
```

and update `SongLook`'s meaning in a KDoc line on the property: "Whether diagrams are drawn: a tuning to draw them in,
which the diagrams switched off, or an instrument without shapes, take away even where the dock keeps an instrument
card." Picking an instrument without shapes then also fades the placed diagrams out, which is right. Leave
`instrumentPill = shown.hasChordDiagrams && !target.hasChordDiagrams` as it is. Song details never draws the pill, and
on a screen that did, the pill would go with the diagrams.

For testability, move the `SongLook(...)` construction out of the composable into
`internal fun songLookOf(frame: SongFrame, shouldShowChords: Boolean, showsDegrees: Boolean, chordSpelling: UserPreferences.ChordSpelling, shouldNumberSections: Boolean)`.
If building a `SongFrame` in a test is awkward (it needs a `SongLyricsModel`; `prepareSongLyrics` on a parsed song
gives one), take `chordDiagrams: ChordDiagrams?` and the other frame fields as parameters instead. The file is 142 lines.

## Tests

`StagedSongFrameTest` (`presentation/feature-song-details/src/commonTest/.../songDetails/`):

- `switching the diagrams off with the tuner in the dock's card takes the placed diagrams away`. The look of a frame
  with `ChordDiagrams(tuning = ChordTuning.standard(ChordInstrument.GUITAR))` and the look of one with
  `ChordDiagrams(tuning = null)` differ, and `leavingPartsOf(before, after).chordsSection` is true.
- `an instrument card without diagrams is no diagrams`: `songLookOf` with `ChordDiagrams(tuning = null)` has
  `hasChordDiagrams == false`.
