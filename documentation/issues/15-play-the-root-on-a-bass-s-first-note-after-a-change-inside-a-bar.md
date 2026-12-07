<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Play the new chord's root on a bass's first note after a chord change, inside a bar or at its bar line

**Kind:** product (musical rule)  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingSounds.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingArranger.kt`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingArrangerTest.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/CLAUDE.md`,
`documentation/plans/backing-track.md`
**Challenged:** amended — widened to a change at the bar line too, which takes over plan 13's finding for the bass
(the waltz's `R . . | 5 . .` entering C on G), since plan 13's fix is dropped (it would leave a melodic track's
second pattern bar unheard over the groovebox's own starting grid, a chord a bar, and light a bar on the step grid
other than the one heard). Without plan 13 a bar-line change is no longer "restarted by plan 13", so the rule names it.

**Decided (owner, 2026-12-07):** adopted for the bass alone, as the recommended option.

## Problem

`stepSoundsOf` (`BackingSounds.kt`) gives a struck step the chord at its start and keeps its role, so a pattern written
for a bar of one chord lands its later roles on a chord that changed. A probe of `arrangeBacking` at `2aed926c9`:

| Style, bar | Bass today | Bass after the fix |
|---|---|---|
| boom-chuck (`R . 5 .`), `\| D~G \|` | D2 D2 (38 38): beat 3 is G's fifth, so the bass never leaves D while the guitar's chuck moves to G | D2 G1 (38 31) |
| boom-chuck, `\| C G \|` | C2 D2 (36 38): G arrives on its fifth | C2 G1 (36 31) |
| waltz (`R . . \| 5 . .`, 3/4), `\| G \| C \| D \| G \|` | G1 G2 D2 D2 (31 43 38 38): C enters on G, the last G on D | G1 C2 D2 G1 (31 36 38 31) |

A bass player moving to a new chord plays its root there; a fifth is the alternation within a held chord.

## Fix

**Decision** (the owner's musical rule):

1. **Recommended: on a bass track, the first sound starting at or after a chord change plays `R`, whatever role its
   step names** (a held note cut and struck again on the change included); every later step plays its own role. A
   change is one inside the bar (a `chordSpans` start past 0) or at its bar line: the bar's opening chord differs from
   the chord sounding at the end of the bar before it in the loop (the loop's last bar before its first, so every pass
   plays the same; a bar naming no chord continues the one before). In `stepSoundsOf`, add `isRootOnChange: Boolean`
   and `previousChord: String?`; keep the changes not yet answered (0 among them where `bar.chordAt(0) !=
   previousChord`), and where a `Strike.Role` sound's `start` is at or past the earliest unanswered one, emit it as
   `Strike.Role(BackingRole.ROOT)` and mark that change answered. `arrangeBacking` passes `track.kind ==
   BackingInstrument.BASS` and the last chord name of `bars[(loopBar - 1).mod(loopBars) % bars.size]`. A whole-chord
   strike (`x`, `~`) on a bass is already its root. Pattern bars are still picked by the loop's bar (no plan 13).
2. Every melodic track (guitar arpeggios too): the 6/8 ballad's guitar over `| C G |` would play G2 on beat 4 where it
   now plays B2 (`3` of G); an arpeggio's later notes are its colour, so this is less clearly right.
3. Keep it: the style's author places the roles.

Over the built-ins (option 1): boom-chuck, folk, strum, ballad, 6/8 ballad, and pop basses take the new chord's root
on the change and their own roles after it; rock's second bar (`R R R R 5 5 5 5`) and a two-bar chord in the waltz
play as written (the change's first note is already `R`, or there is no change); the worship pad's bass is all `R`. A
chord held over two bars in the waltz keeps its alternation only where its first bar is the pattern's first: over `| G
| G | C |` the second pass plays G's two bars `R R` where the first plays `R 5`, the price of the loop picking the bar.

Docs: `ui/backing/CLAUDE.md`, "Changes inside a bar": add "a bass's first note on or after a chord change, inside a bar
or at its bar line, is the new chord's root". `documentation/plans/backing-track.md`, "What plays", the change rules:
the same sentence.

## Tests

`BackingArrangerTest`:

- `a bass’s first note after a change inside a bar is the new chord’s root`: `arrange(bars("| D~G |"), "bass: R . 5
  .")` notes are `38, 31`, and `arrange(bars("| C G |"), "bass: R . 5 .")` notes are `36, 31`.
- `a bass’s first note on a new chord at the bar line is its root`: `arrange(bars("| G | C | D | G |"), "bass: R . . | 5
  . .", time = "3/4")` notes are `31, 36, 38, 31`; over `| G | G |` they are `31, 38` (a held chord alternates).
- `a bass’s later notes after a change keep their roles`: `bass: R 5 5 5` over `| C G |` is `36, 43, 31, 38`.
- `a guitar’s roles are not moved by a change`: `guitar: R 5 8 3 8 5` over `| C G |` in 6/8 is unchanged.
- `a change on a half beat between steps reaches held tracks on the change and struck ones from the next step`
  (`R - - -`) is unchanged; run it.
