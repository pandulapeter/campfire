<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# Count an imported score's tempo in its meter's beats

**Challenged:** amended — the cases that keep the number are named (`Q:C=120`, an unchanged beat), `C` and `C|` read by `ChordProTime`; the claim and the table hold.

**Kind:** bug  ·  **Severity:** medium (metronome and backing at the wrong speed)  ·  **Platforms:** all
**Files:** `libs/chordpro/.../abc/AbcFieldValues.kt`, `AbcToChordPro.kt`, `AbcToChordProTest.kt`, `data/source/local/implementation/.../backup/MusicXmlFile.kt`, its test, `libs/chordpro/.../abc/CLAUDE.md`
**Decision:** see the README (whether ABC import changes too).

## Problem

A tempo mark names a note value and a number; `{tempo}` is beats a minute, a beat being the unit of `{time}`. The import
keeps the number and drops the note value:

```kotlin
// MusicXmlFile.kt:52
directive("tempo", score.tempo?.perMinute?.takeIf { ChordProTempo.parse(it) != null })
```

| Meter | Mark | Written now | Right |
| --- | --- | --- | --- |
| 6/8 | dotted quarter = 60 | 60 | 180 |
| 2/2 | quarter = 120 | 120 | 60 |
| 4/4 | half = 60 | 60 | 120 |

Compound meters are common in hymns and folk tunes, whose click and backing then run at a third of their speed.
`AbcFieldValues.tempo` does the same with `Q:3/8=60`. Checked: the metronome's tempo counts the clicks of the bar, six in
6/8 (`libs/metronome/api/CLAUDE.md`); its groups of three only accent and name the tempo. `playableTuneOf` (`ui/backing`)
already converts a tune's tempo this way, so the import now writes what the tune is played at.

## Fix

One public function in `:libs:chordpro` (the module is `explicitApi`), `perMinute × (beat ÷ meter unit)`, both lengths as
fractions of a whole note, rounded to a whole number, used by both imports. The unit is `ChordProTime.parse`'s of the
`{time}` written, so `C` and `C|` count. Where the beat is the unit already, the number stays as written (`97.5`); one that
rounds to 0 gives no tempo:

- `AbcFieldValues.tempo(value: String, meter: String?)`: the beat is what stands before `=` (several, `1/4 3/8 1/4=40`,
  add up, as ABC defines); a bare number, a beat it cannot read (the old
  `Q:C=120` and `Q:C3=40`, counted in `L:`, or a zero denominator), or no readable meter keep the number as written.
- `MusicXmlFile.sungSong`: from `score.tempo.beat` (in ticks) and `score.meter`; an instrumental score goes through
  `AbcToChordPro` already.
- The tune's own `Q:` is left as it is: abc2svg plays by it.

The product rule stays that the page shows what the file says and the metronome holds it to 30–300: a 12/8 at dotted
quarter = 120 is written as 360 and clicked at 300. That is no worse than today's 120, and the file is right.

## Tests

The table above in both importers' tests; `Q:3/8=60` with `M:6/8` is 180 and with no meter 60 (the existing assertion);
`Q:1/4=120` with `M:C|` is 60; `Q:1/4 3/8 1/4=40` with `M:7/8` is 280; `Q:"Allegro" 1/4=120` in 4/4, `Q:1/4=97.5` in 4/4,
`Q:96`, `Q:C=120`, and `Q:"Lively"` are unchanged. The frozen fixtures and the corpus tests are not affected.
