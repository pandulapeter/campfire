<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Decide the swung subdivision by the groove's own played tracks, never its fills, and write that rule into the spec

**Kind:** bug (file format) · **Severity:** medium · **Platforms:** all
**Files:** `presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingFeel.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/CLAUDE.md`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingFeelTest.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/backing/CLAUDE.md`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/backing/BackingStyle.kt` (KDoc),
`documentation/BACKING_FORMAT.md`
**Challenged:** amended — with fills no longer deciding, a fill finer than the subdivision swung played lumpy (0, 1,
2⅔, 3 sixteenths a beat), so swing becomes a proportional warp of each pair (identical on the subdivision's grid, so no
existing groove or test changes); the spec text now defines the groove's step (the resolution rule) and what counts as
struck, which a third-party reader needs to land on the same subdivision, and `BackingStyle`'s stale swing KDoc is fixed.

## Problem

The spec's start-line attribute table says:

> | `swing` | How far every second step of a beat is moved later, as a share of a triplet's delay: … |

What is played is different (`BackingFeel.kt`):

```kotlin
internal fun swungStepsOf(style: BackingStyle): Int {
    val steps = style.resolution()
    val struck = style.tracks.flatMap { track ->
        (track.pattern as? BackingPattern.Steps)?.bars.orEmpty().flatMap { bar ->
            bar.indices.filter { strikeOf(bar[it]) != null }.map { it.toDouble() * steps / bar.size }
        }
    }
    var swung = 1
    while (steps % (2 * swung * 2 * style.beats) == 0 && struck.none { isOffBeat(it, swung) }) swung *= 2
    return swung
}
```

The subdivision swung is the resolution's step, doubled (up to half a beat) while no track strikes an odd step of the
finer one. Every track counts, fills and tracks of an instrument the reader does not play included. Verified at HEAD
with a probe (4/4, `swing="1"`):

- `hat: x . x . x . x . x . x . x . x .` alone: `swungStepsOf` = 2 (its eighths swing).
- the same plus `{x_campfire_fill: hat: x x x x x x x x x x x x x x x x}`: `swungStepsOf` = 1, so in every bar (not only
  the fill bar) the sixteenths swing and the hat's eighth "and"s play straight.
- `hat: x x x x x x x x` plus the same sixteenth fill: the fill raises the resolution to 16 and `swungStepsOf` = 1: the
  groove's eighths, which swung without the fill, play straight.
- `hat` at sixteenths in eighths plus `sitar: x x x x x x x x x x x x x x x x` (an instrument 6.0.0 does not play):
  `swungStepsOf` = 1. A later version's track, muted here, flips this version's feel, against "a change must degrade to
  plays less".

The 76th sweep left "swing defined per beat vs resolution" open as a product choice; that is not re-opened here. This
plan makes the spec say what is played, and keeps a fill or an unplayed track from deciding it.

**Decision needed:** which tracks decide the swung subdivision: (a) the groove's own tracks that this reader plays, never
fills and never tracks of an unknown instrument; (b) every track and fill, as now, and only the spec changes. Recommended:
(a): a fill is heard in one bar of a section, and a muted later-version track is heard nowhere, so neither should change
how the groove feels in every bar; (b) freezes the flip into the format.

(a) has a consequence the plan has to fix with it: a fill (or a track whose bars do not divide into the groove's step)
may now strike finer than the subdivision swung, and today's swing moves only the positions exactly on an off-beat, so
in a swung-eighths groove a sixteenth fill would sound at 0, 1, 2⅔, 3 sixteenths of each beat (a long gap, then two notes
a third of a sixteenth apart). So swing becomes a time warp of each pair of swung subdivisions: the first lengthened by
the delay, the second shortened by it, every position inside moved in proportion. On the subdivision's own grid (on-beats
and off-beats) it moves exactly what today's swing moves, by exactly as much, so every groove whose sounds lie on that
grid (every one at HEAD whose own tracks decide it, and all the existing tests) plays as now; finer sounds keep their
order and even spacing within each half (0, 1⅓, 2⅔, 3⅓ at a full swing). Once 6.0.0 ships the spec's swing rule is frozen,
so it is decided now rather than after.

## Fix (option a)

1. `swungStepsOf`: count only `style.tracks.filter { !it.isFill && it.kind != null }`. `resolution()` is unchanged (it
   counts every track and fill of an instrument this version plays whose steps it all reads, so a sixteenth fill over
   eighths gives a 16-step resolution, and the eighths, all on even steps, swing: `swungStepsOf` = 2). KDoc: "…unless no
   track this reader plays (a fill or a track of an instrument it does not know never counts) strikes an odd step…".
2. `BackingSwing.positionOf` becomes the warp (no tolerance needed: it is continuous, so a position computed a hair off
   the grid lands a hair off its place):

   ```kotlin
   private fun positionOf(position: Double): Double {
       val place = position * steps / swungSteps
       val pair = floor(place / 2)
       val within = place - 2 * pair
       val shift = delay * steps / swungSteps
       val moved = if (within <= 1) within * (1 + shift) else 1 + shift + (within - 1) * (1 - shift)
       return (2 * pair + moved) * swungSteps / steps
   }
   ```

   (`delay` as now, a share of the bar; `shift` the same in subdivisions, a third of one at a full swing). The class KDoc
   ("every position on an off-beat … later by its share") becomes "every pair of swung subdivisions warped: the first
   lengthened by its share of a triplet's delay, the second shortened by as much, every start and end inside moved in
   proportion, so an off-beat moves by the whole delay, an on-beat not at all, and no sound passes another".
   `isOffBeat` stays for `swungStepsOf`.
3. `ui/backing/CLAUDE.md`, the Swing bullet: "The subdivision is the finest the style strikes (`swungStepsOf`, tested)"
   becomes "The subdivision is the finest the groove's own played tracks strike (`swungStepsOf`, tested: fills and tracks
   of an unknown instrument do not count), each pair of it warped (`BackingSwing`), so a finer note moves in proportion".
4. `libs/chordpro/.../backing/CLAUDE.md`, in the start-line bullet: "`swing` is how far the off-beat steps are moved
   later" stays; "Which steps are the off-beats is the arranger's (`ui/backing`'s `swungStepsOf`)" becomes "Which steps
   are the off-beats is the spec's rule, played by the arranger (`ui/backing`'s `swungStepsOf` and `BackingSwing`)".
   `BackingStyle.kt`'s `@param swing` (which says "every second step of the style's resolution … or every second eighth
   where sixteenths strike none of theirs") becomes "…the off-beats of the subdivision the spec's **Swing** rule picks
   (`ui/backing`'s `swungStepsOf`)".
5. Spec (`documentation/BACKING_FORMAT.md`), the attribute table row:

   > | `swing` | How far every second step of a beat is moved later, as a share of a triplet's delay: a decimal from 0 to 1, read to hundredths (`swing="0.35"`); written only where it is not 0. | `0` |

   becomes

   > | `swing` | How far the off-beats are moved later (see **Swing** below), as a share of a triplet's delay: a decimal from 0 to 1, read to hundredths (`swing="0.35"`); written only where it is not 0. | `0` |

   and after the paragraph "A value is quoted (either quote) or bare…" add:

   > **The groove's step** is the finest cell its tracks are drawn on. A beat here is one of the notes the `time`
   > counts (a quarter in 4/4, an eighth in 6/8). The candidates are the bars cut into quarter notes (only where the
   > `time`'s note is a quarter or longer, and only where some counted track has a bar of exactly that many steps), eighth
   > notes, eighth-note triplets, and sixteenth notes, each only where it gives a bar a whole number of steps (in 6/8:
   > 6, 9, and 12), else the beats alone. The counted tracks are the `{x_campfire_track}` and `{x_campfire_fill}` lines of
   > an instrument the reader plays whose every step it reads (no modifier, group, or unknown token; never the strum row).
   > The step is the candidate the bars of the most counted tracks divide into (every bar of a track dividing it), the
   > coarser where several tie.
   >
   > **Swing** moves the off-beats of the subdivision swung later: counted from the bar's start, the first of every two
   > such subdivisions is lengthened by `swing` of a third of one and the second shortened by as much, every sound's start
   > and end inside them moving in proportion (`swing="1"` puts the off-beat where a triplet's last note falls; an
   > on-beat never moves). Where a beat holds an odd number of the groove's steps (triplets) nothing swings. Otherwise the
   > subdivision swung starts as the groove's step and is doubled while a beat still holds an even number of the doubled
   > one and no step struck (any step that sounds: a hit, a note, a chord, a stroke, a held chord's start) by the
   > groove's own tracks of an instrument the reader plays falls exactly on an off-beat of the current one; so it is never
   > longer than half a beat, and sixteenths with every note on an eighth swing their eighths. Fills, and tracks of an
   > instrument the reader does not play, never decide it, and are swung by it as every other track.

## Tests

In `BackingFeelTest` (its `style(vararg tracks, swing)` helper writes `fill …` as a fill line):

- `swungStepsOf(style("hat: x . x . x . x . x . x . x . x .", "fill hat: x x x x x x x x x x x x x x x x", swing = " swing=\"1\""))`
  is 2 (at HEAD: 1).
- `swungStepsOf(style("hat: x x x x x x x x", "fill hat: x x x x x x x x x x x x x x x x", swing = " swing=\"1\""))` is 2,
  and arranged over `| C |` the hat's hits are placed as in `swing moves only the off-beat eighths…` (the odd eighths at
  `it / 2 * beat + 2 * beat / 3`).
- `swungStepsOf(style("hat: x . x . x . x . x . x . x . x .", "sitar: x x x x x x x x x x x x x x x x", swing = " swing=\"1\""))`
  is 2 (at HEAD: 1).
- A fill finer than the subdivision swung moves in proportion: arranged over `| C . . . | G . . . |` (two bars, so the
  second plays the fill) with the first case's style, the fill's sixteen hits in the second bar are placed at
  `bar + it / 4 * beat + listOf(0, beat / 3, 2 * beat / 3, beat * 5 / 6)[it % 4]` (0, 1⅓, 2⅔, 3⅓ sixteenths into each
  beat; at HEAD with this plan's step 1 alone: 0, 1, 2⅔, 3). Use the test's `placedNear` and its own bar length.
- The existing swing tests stay as they are (every sound they place lies on the subdivision swung).
