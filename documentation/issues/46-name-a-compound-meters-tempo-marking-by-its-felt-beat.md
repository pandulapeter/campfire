<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Name the tempo marking of a compound meter (6/8, 9/8, 12/8) by its felt beat, a third of the clicks

**Kind:** ux  ·  **Severity:** low  ·  **Platforms:** all
**Files:**
`libs/metronome/api/src/commonMain/kotlin/com/pandulapeter/campfire/metronome/api/model/TimeSignature.kt`,
`libs/metronome/api/src/commonTest/kotlin/com/pandulapeter/campfire/metronome/api/TimeSignatureTest.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/metronome/TempoMarking.kt`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/metronome/TempoMarkingTest.kt` (new),
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingTempoPart.kt`,
`presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingScreen.kt`,
`presentation/feature-editor/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/backing/EditorBackingPage.kt`,
`presentation/feature-metronome/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/metronome/TempoSetting.kt`,
`presentation/feature-metronome/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/metronome/MetronomeScreen.kt`,
`presentation/feature-metronome/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/metronome/CLAUDE.md`
**Challenged:** amended — `TimeSignature` already decides which meters are compound (its private `isCompound`, `unit >= 8 && beats >= 6 && beats % 3 == 0`, which groups the default accents in threes), so the marking reuses it, made public, instead of a second rule for 6/8, 9/8, and 12/8 only that would disagree with the click's accents on 6/16, 12/16, and 15/8.

## Problem

The song editor's Tempo part names House of the Rising Sun's `{tempo: 236}` in 6/8 "Prestissimo"
(`/private/tmp/claude-501/s/645932374384/scratchpad/ux/e2-13-groove-row.png`,
`/private/tmp/claude-501/s/645932374384/scratchpad/ux/e3-01-groove-pill.png`). Campfire's tempo counts the bar's
clicks (`libs/metronome/api/CLAUDE.md`: "6/8 at 120 is six clicks a bar at 120 a minute"), so 236 is eighths, about 79
dotted quarters a minute, which a player feels and calls Andante. The marking is worked out from the number alone
(`TempoMarking.kt`):

```kotlin
fun tempoMarking(bpm: Int) = TEMPO_MARKINGS.last { bpm >= it.first }.second
```

and is shown by the Backing screen and the editor's Tempo part (`BackingTempoPart`) and the Metronome tab
(`TempoSetting`). The marking is notation, not translated (`metronome/CLAUDE.md`), so the fix is the number it is read
from, not a string.

## Fix

1. `TimeSignature.isCompound` becomes public (`public val isCompound: Boolean`, `explicitApi()`), its rule unchanged
   (`unit >= 8 && beats >= 6 && beats % 3 == 0`: 6/8, 9/8, 12/8, 15/8, 6/16, 12/16; not 3/8, 5/8, 7/8, nor any x/4),
   with a KDoc: "Whether the bar is felt in groups of three of its clicks (6/8, 9/8, 12/8), which its default accents
   mark and its tempo marking is read by." It is the same rule the default accents already use, so the marking and the
   click's accents never disagree. `TimeSignatureTest` gains a case for it. Lane E (plans 23 to 25) has landed before
   this lane starts and edits no file of `:libs:metronome:api`'s model.
2. `tempoMarking(bpm: Int, timeSignature: TimeSignature?)`: where `timeSignature?.isCompound == true`, the marking is
   read from `bpm / 3` (the felt beat: a dotted quarter in x/8), else from `bpm`. `TEMPO_MARKING_NAMES` is unchanged (the
   room the widest takes). A player's own accents (a beat tap) do not change the marking: it follows the meter.
3. Callers pass their meter: `BackingTempoPart` gains `timeSignature: TimeSignature` (the Backing screen's
   `BackingScreen.kt` and the editor's `EditorBackingPage.kt` pass `reading.timeSignature`), and the Metronome tab's
   `TempoSetting` gains it from `MetronomeScreen.kt`'s time signature.
4. `metronome/CLAUDE.md`'s tempo line: "the Italian marking is notation, not translated, and read from the felt beat (a
   third of the clicks in a compound meter, `TimeSignature.isCompound`)".

Drop this plan if, at execution, the 6/8 tempo turns out to count dotted quarters anywhere it is shown (it does not at
the reviewed commit: the engine and the notes count clicks).

Checked: no layout change (the marking's room is the widest name's already); Hebrew and 200 % unchanged. Every caller
of `tempoMarking` is named above (`BackingTempoPart`, `TempoSetting`); song details' dock and Tempo sheet show no
marking. `BackingTempoPart.kt` is also edited by plan 44 and `EditorBackingPage.kt` by lane S's plans 03 and 35, all
before this plan: the call sites are re-located by their `BackingTempoPart(` / `bpm = reading.tempo,` lines, and
`reading` is in scope in both `tempoPart` lambdas.

## Tests

`TempoMarkingTest`: 236 in 6/8 is Andante, 236 in 4/4 Prestissimo, 120 in 12/8 Largo (40 felt beats), 90 in 3/8 (not
compound) Moderato, 236 with no meter Prestissimo. `TimeSignatureTest`: `isCompound` holds for 6/8, 9/8, 12/8, and
6/16, not for 3/8, 6/4, 5/8, or 7/8.
