<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Play a slash chord's own root as its octave, so the chord's root is heard over its bass

**Kind:** product (musical rule)  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingChordNotes.kt`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingArrangerTest.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/CLAUDE.md`,
`documentation/plans/backing-track.md`
**Challenged:** amended — the missing seventh's fallback keeps today's `bass + OCTAVE` where the slash bass is no tone
of the chord (`G/F`, `C/Bb`, `D/C`): that bass is the seventh a player hears, and option 1 as written would turn
today's F over `G/F` into a G.

**Decided (owner, 2026-12-07):** adopted, as the recommended option.

## Problem

`roleNoteOf` (`BackingChordNotes.kt`) counts `3 5 7` from the chord's root but `8` from the bass:

```kotlin
BackingRole.SEVENTH -> first(MINOR_SEVENTH, MAJOR_SEVENTH) ?: seventhOfDiminished(intervals)?.let { root + it } ?: (bass + OCTAVE)
BackingRole.OCTAVE -> bass + OCTAVE
```

Over a slash chord whose bass is one of its own tones, no role but the whole chord plays the root. A probe of
`arrangeBacking` at `2aed926c9`:

| Style over | Track | Heard today | After the fix |
|---|---|---|---|
| 6/8 ballad, `C/E` | guitar `R 5 8 3 8 5` | E2 G3 E3 E3 E3 G3 (40 55 52 52 52 55) | E2 G3 C4 E3 C4 G3 (40 55 60 52 60 55) |
| 6/8 ballad, `C/E` | bass `R - - 5 - -` | E1 G2 (28 43) | unchanged |
| 6/8 ballad, `G/B` | guitar | B2 D3 B3 B2 B3 D3 (47 50 59 47 59 50) | B2 D3 G3 B2 G3 D3 (47 50 55 47 55 50) |
| roles test, `C/E` | bass `R 3 5 7 8` | 28 40 43 40 40 | 28 40 43 48 48 |

The 6/8 ballad has no pad, so its `C/E` has no C at all; the 4/4 ballad's pad supplies it there. The format's own
table (`libs/chordpro/.../backing/CLAUDE.md`) already reads `8` as "the root an octave up", the chord's root.

## Fix

**Decision** (the owner's musical rule):

1. **Recommended: `8` is the chord's root an octave above the one `3 5 7` are counted from**: `BackingRole.OCTAVE ->
   root + OCTAVE`, and the missing seventh's fallback `root + OCTAVE`, except where the chord has a slash bass that is
   none of its own tones (`(bass - root).mod(OCTAVE) !in intervals`, as `G/F`, `C/Bb`, `D/C`), which keeps today's
   `bass + OCTAVE`: there the bass is the seventh heard (G/F is a G7 voiced over its seventh), and a `7` landing on it
   is what the style asks for. A chord without a slash is unchanged (`root ==
   bass`); `R` stays the bass. One rule for every role but `R`, no special case.
2. `8` is the root nearest above `R` (`placed(chord.root, bass + 1)`): C/E's octave becomes C2 under its third E2 for a
   bass (28 40 43 36 36), an odd order for `R 3 5 7 8`.
3. Keep it: a slash chord means its bass, and a track wanting the root writes `x` or `~`.

Under option 1 also `3` where it is the bass (C/E) stays E: the third is a role the chord has.

Docs: `ui/backing/CLAUDE.md`, "Roles": "`8` is `R` an octave up" becomes "`8` is the chord's root an octave above the
one `3 5 7` are counted from, which over a slash chord is not `R`"; "a missing seventh `8`" stands. In
`documentation/plans/backing-track.md`, step 3's test list ("each role on major, minor, seventh, and slash chords")
needs no change.

## Tests

`BackingArrangerTest`:

- Rename and update `a slash chord’s root is its bass and its other roles are the chord’s own` to `a slash chord’s
  root is its bass and its other roles and octave are the chord’s own`, expecting `listOf(28, 40, 43, 48, 48)` for
  `roles("C/E")`.
- Add `a slash chord’s octave is its own root over the bass`: `arrange(bars("| C/E |"), "guitar: R 5 8 3 8 5", time =
  "6/8")` notes are `40, 55, 60, 52, 60, 55`.

- Add `a missing seventh over a bass outside the chord is that bass`: `roles("G/F")`'s `7` is `bass + 12` (F2, 41,
  for a bass from E1), and `roles("C/E")`'s `7` is the root's octave (48).

The other role tests (`C`, `Am`, `G7`, `C5`, `Csus4`) are unchanged by option 1. No built-in plays `7`; the ballads'
guitars (`8` over `C/E`, `G/B`) are the ones that change, for the better.
