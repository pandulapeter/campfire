<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Show and step the song's own tempo and time signature on the visual editor's shortcuts, not the first bars part's

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/SongValuesRow.kt`,
`.../ui/workbench/PartTimingControls.kt`, `.../ui/workbench/VisualSectionEdits.kt` (`changeWrittenBy`),
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingDraftReading.kt`, its
test in `presentation/music/src/commonTest/.../ui/backing/`, and a UI test in `tools/screenshots` beside the Visual
pane's (`.../presentation/ui/screens/songEditor/EditorVisual*Test.kt`).
**Challenged:** amended — two more readers of the first grid's values stand for the song's on the Visual pane and move
too (`PartTimingControls`' fallback and `songTempo`/`songTime`, and `changeWrittenBy`'s `songValue`); the time
signature sheet's refit set is named (styles of `songTimeSignature`); the step's `readingOf(current)` is kept, at one
parse per step, which the draft's own reading already pays.

## Problem

Reviewed at `5c7fcc1c71` (`78205eb903`); seen in a live run of the web build. The row of shortcuts over the Visual
pane shows and steps `reading.tempo` and `reading.timeSignature`, which are the **first grid's** once the song has one:

```kotlin
val tempo: Int by lazy {
    val written = if (firstGrid == null) song.metadata.tempo else firstGrid?.tempo
    MetronomePattern.coerceBpm(written?.let(ChordProTempo::parse) ?: MetronomePattern.DEFAULT_BPM)
}
val timeSignature: TimeSignature by lazy {
    timeSignatureOf(if (firstGrid == null) song.metadata.time else firstGrid?.time) ?: TimeSignature.COMMON_TIME
}
```

while its edits write the **header** (`BackingDraftText.withTempo` and `withTimeSignature` both go through
`ChordProMetadataFields.set`):

```kotlin
SongTempoSheet(
    bpm = reading.tempo,
    onSet = { bpm -> … edits.change(merge = opening) { current -> BackingDraftText.withTempo(current, bpm) } },
…
text = if (metadata.tempo.isNullOrBlank()) tempo else stringResource(Res.string.song_details_tempo, reading.tempo.toString()),
…
onChange = { picked -> edits.changeTimeSignature(reading.timeSignature, picked, opening) },
```

The two are the same number until a tempo or time change stands before the first grid, which the pane's own "+"
between parts now adds (`2cb63a64b0`). House of the Rising Sun (`{tempo: 236}`): add a Tempo change between the two tabs
and step it to 238; the shortcut then reads "238 BPM", its sheet opens at 238, and one "−" writes `{tempo: 237}` into
the header, raising the song's tempo by one. The time signature shortcut reads the same way (not run), and its
`picked == current` guard then compares the pick with the grid's meter rather than the song's.

The sheet also steps from the value last drawn:

```kotlin
onStep = { delta -> onSet(MetronomePattern.coerceBpm(bpm + delta)) },
```

against `ui/backing/CLAUDE.md`'s "An edit is a function of the current text, never of what a screen last drew": a held
stepper repeats every 30 ms, and steps landing before the next composition start from the same `bpm`.

## Fix

- `BackingDraftReading`: add `songTempo` (the header's `{tempo}`, `song.metadata.tempo` through `ChordProTempo.parse`,
  coerced, 120 where it names none) and `songTimeSignature` (`timeSignatureOf(song.metadata.time)`, 4/4 where none),
  with KDoc saying they are what the header says whatever a grid plays at. Leave `tempo` and `timeSignature` as they
  are: the Backing screen, `backingLoopOf`, and `BackingDraftText.tempoOf` read them.
- `SongValuesRow`: show `songTempo` and `songTimeSignature` on the chips, open the sheets with them, pass
  `songTimeSignature` as `changeTimeSignature`'s `current`, and open `TimeSignatureSheetOpening` with
  `reading.styles.filter { it.fits(reading.songTimeSignature) }`: the styles `BackingDraftText.withTimeSignature`
  refits are those of the song's meter, never those of a first grid in a meter of its own.
- The tempo sheet's step is computed inside the edit: `SongTempoSheet` takes `onStep: (Int) -> Unit` beside `onSet`,
  and the row passes
  `{ delta -> edits.change(merge = opening) { current -> BackingDraftText.withTempo(current, MetronomePattern.coerceBpm(session.draft.readingOf(current).songTempo + delta)) } }`.
  `readingOf` keeps the last text's reading, so a step parses its text once (the draft parses each new text for the
  screen anyway); no cheaper header reader is needed.
- The same first-grid values stand for the song's in two more places of the Visual pane, read where the header names
  no value and the first grid has its own (`{tempo: 140}` before it), and move with them:
  - `PartTimingControls`: the fallback shown where nothing is in force for a part (`?: reading.tempo`,
    `?: reading.timeSignature`) becomes `reading.songTempo` / `reading.songTimeSignature`, and the `songTempo =` and
    `songTime =` handed to `ChordProBlockTimings.withTempo` / `withTime` (which `withSongValue` writes into a header
    naming none, so that the parts before the edited one keep playing what they did) become the song's: today they
    write the first grid's 140 into the header, speeding up every part before that grid from 120.
  - `VisualSectionEdits.changeWrittenBy`: `songValue` (what an added change starts at where nothing is in force
    before it) becomes `reading.songTimeSignature` / `reading.songTempo`.

`BackingTimeSignatureSheet`'s refit stays as it is. Do not change what the Backing screen shows.

## Tests

`BackingDraftReading` unit test: a text with `{tempo: 100}` and `{time: 3/4}` in its header, a `{tempo: 140}` and
`{time: 4/4}` before its first grid: `tempo` is 140 and `songTempo` 100, `timeSignature` 4/4 and `songTimeSignature`
3/4; with no header value, `songTempo` is 120 and `songTimeSignature` 4/4. A UI test in `tools/screenshots` (its
`CLAUDE.md`; the `EditorVisual*Test` classes show how the pane is opened): a song with `{tempo: 100}` and a
`{tempo: 140}` before its first grid shows "100 BPM" on the shortcut, and one step down writes `{tempo: 99}` into the
header. See both fail once without the fix. `./gradlew :presentation:music:desktopTest`,
`:presentation:song-view:desktopTest`, and `:tools:screenshots:test --tests '<the class>'`.
