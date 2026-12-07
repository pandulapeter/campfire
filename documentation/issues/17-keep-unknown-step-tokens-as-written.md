<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Keep a step token this version cannot read, playing it as a rest and writing it back as it was

**Kind:** bug (forward compatibility)  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/backing/BackingStep.kt`,
`.../chordpro/backing/BackingTrackLines.kt`, `.../chordpro/backing/BackingNormalization.kt`,
`.../chordpro/backing/CLAUDE.md`, `libs/chordpro/src/commonTest/.../chordpro/backing/ChordProBackingTest.kt`,
`presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/`:
`StepGrid.kt`, `StepGridLabels.kt`, `StepGridTrackEdits.kt`, `StepTrackCells.kt`,
`CLAUDE.md` there, `presentation/feature-backing/src/commonTest/.../screens/backing/StepGridTest.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingSounds.kt`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingArrangerTest.kt`,
`presentation/feature-backing/src/commonTest/.../screens/backing/StepGridTrackEditsTest.kt` (or wherever
`withPatternBars` is tested)
**Challenged:** amended — normalization no longer turns `{` / `}` tokens into rests (the reader reads them, so an
unchanged style read back would be rewritten); `r` added to the tokens normalized; `withPatternBars` leaves a track the
grid cannot edit alone, which otherwise cut a locked track's later bars, tokens and all, on the Pattern bars choice.

## Problem

`BackingTrackLines.barsOf` reads any token outside its table as a rest:

```kotlin
if (tokens.isNotEmpty()) bars += tokens.map { stepTokens[if (it == "r") "R" else it] ?: BackingStep.Rest }
```

A line is kept as written only while it still reads as its track, so the token survives an edit of another track, but
not a rewrite of its own. Probe at `2aed926c9`: `{x_campfire_track: kick: x f . o}` refitted to 3/4 (the groovebox's
time signature) is written back `kick: x . .`. A later version's token (a flam, a ghost note) is destroyed by this
version's Save, and the groovebox shows the track as editable rests, inviting the edit that destroys it.

## Fix

1. `BackingStep.kt`: add `public data class Unknown(val token: String) : BackingStep`, KDoc: a token this version
   cannot read, heard as a rest, written back as it was. Update `Rest`'s KDoc (no longer "every token that cannot be
   read"). `BackingStep` is not in `gradle/compose-stability.conf` (only `model/` and `scales/` are), so nothing to
   list.
2. `BackingTrackLines.barsOf`: `stepTokens[...] ?: BackingStep.Unknown(it)`; `stepsText` writes `step.token` for an
   `Unknown` (`tokensOfSteps.getValue` would throw).
3. `BackingNormalization.track`: an `Unknown` the reader could not read back as itself becomes what it would read
   back: a token that is empty or holds whitespace or `|` becomes `Rest` (dropping it would change the bar's step count,
   its subdivision), and one that is a known token (`x`, `X`, `.`, `R`, `r`, `3`,
   `5`, `7`, `8`, `-`, `~`) becomes that step. Every other token is kept, `{`, `}`, `[`, and `#` included: the reader
   reads them as `Unknown` from a written line (`matchDirective` takes the value up to the line's last `}`, so
   `{x_campfire_track: kick: x } .}` reads `x`, `Unknown("}")`, `.`), and normalizing one the reader produced would make
   a style read back differ from its normalized self, so `withStyle` of an unchanged style would rewrite the line,
   breaking "an unchanged style is the text itself, byte for byte". Only code constructs the tokens normalized away; the
   reader never does.
4. `BackingRefit` needs no change: it moves steps as they are, so the token travels with its beat (a meter change
   cuts a bar's later beats, tokens among them, as it does every track's).
   `withPatternBars` (`StepGridTrackEdits.kt`) does need one: it cuts every pattern to the bars picked, while
   `StepGrid.bars` counts only editable tracks (`it.bars?.size ?: 1`), so a locked track of four bars under one-bar
   editable tracks is offered the choice and cut to two, its later bars lost. Take the `StepGrid` (or the set of
   locked track indices) and keep every track it cannot edit as written, an unknown instrument's included, so that the
   lock means "written back as it was".
5. Every exhaustive `when` over `BackingStep` (the compiler lists them):
   - `BackingSounds.kt` `strikeOf`: `is BackingStep.Unknown -> null`, and the hold loop's
     `step is BackingStep.Sustain && steps[end] is BackingStep.Rest` also accepts an `Unknown`, so it is exactly a rest
     (a `~` lasts over it, a `-` after it is silent).
   - `StepGrid.kt` `stepGridOf`: a track holding any `Unknown` gets `bars = null`, so it is locked ("not editable
     here") and played as written, as a track of an unknown instrument is. Its KDoc's list gains it.
   - `StepGridLabels.kt` `stepMarkOf` → `step.token`; `stepDescriptionOf` → `step.token`; `stepChoiceNameOf` is
     never given one (not in `stepChoicesOf`): map it to `backing_step_rest` with its token.
   - `StepGridTrackEdits.kt` `onDrum`: `is BackingStep.Unknown -> this`, so a re-instrumented track keeps it.
   - `StepTrackCells.kt` `isSounding`: unaffected (locked rows draw no cells), check it compiles.
6. Docs: `backing/CLAUDE.md` "Reading is total: any other token is a rest" becomes "any other token is kept
   (`BackingStep.Unknown`): heard as a rest, written back as it was; the groovebox locks its track". The
   `ui/screens/backing/CLAUDE.md` line "A track the grid cannot edit says so" gains "or one holding a step this version
   cannot read". No new strings.

## Tests

- `ChordProBackingTest`: replace `a token that cannot be read is a rest` with
  `a token that cannot be read is kept as written` (`snare: ? x 9` reads `Unknown("?"), Hit, Unknown("9")`), and add
  `a track holding an unknown token keeps it through a meter change and an edit of its own`
  (`kick: x f . o` refitted to 3/4 writes `kick: x f .`; its `x` changed to `X` writes `kick: X f . o`).
- `ChordProBackingTest`: `a closing brace among a track's steps is kept as written`
  (`{x_campfire_track: kick: x } .}` read and written back unchanged by `withStyle` of the style read).
- `StepGridTest`: `a track holding a step this version cannot read is not editable`.
- `withPatternBars` (its existing test file): `a track the grid cannot edit keeps its bars when the pattern length is
  picked` (an unknown token's track and an unknown instrument's, four bars each, under a one-bar kick made two).
- `BackingArrangerTest` (or wherever `stepSoundsOf` is covered): `an unknown step is heard as a rest`
  (`~ ? x .` sounds as `~ . x .`; `R ? - .` as `R . - .`).
