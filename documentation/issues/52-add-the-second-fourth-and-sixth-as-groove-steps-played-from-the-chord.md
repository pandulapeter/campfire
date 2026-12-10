<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Add the second, fourth, and sixth as groove steps (`2` `4` `6`), each played as the chord's own or else a stated default

**Kind:** feature (file format)  ·  **Severity:** medium  ·  **Platforms:** all
**Files:**
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/backing/BackingStep.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/backing/BackingTrackLines.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/backing/CLAUDE.md`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/backing/BackingStepTokensTest.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/backing/format/BackingFormatV1.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/backing/format/BackingFormatTest.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingChordNotes.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/CLAUDE.md`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingArrangerTest.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/StepGrid.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/StepGridLabels.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/CLAUDE.md`,
`presentation/song-view/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/StepGridTest.kt`,
`presentation/resources/src/commonMain/composeResources/values/strings.xml` and the 14 others
(`values-cs`, `values-de`, `values-el`, `values-es`, `values-fr`, `values-he`, `values-hu`, `values-it`, `values-nl`,
`values-pl`, `values-pt`, `values-ro`, `values-sk`, `values-uk`, each `strings.xml`),
`documentation/BACKING_FORMAT.md`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingValueStripTest.kt`

**Challenged:** amended — checked against `main` after lanes F and S: `BackingRole`, `stepTokens`, `roleNoteOf`,
`stepMarkOf`, `stepWordOf`, `MELODIC_CHOICES`, the fixture's bass line, and the 15 languages' interval names all as
quoted; the only exhaustive `when`s over `BackingRole` are `roleNoteOf`'s and `StepGridLabels`' two; every worked note
checked against `placed` and `BASS_LOWEST`. Changed: (1) the strip at 360 dp: plan 47 counts each segment's 1 dp
border, and so counted a strummed track's 14 segments leave `m` 23.4 − 4 − 1 = 18.4 dp, under its 18.7 dp at 200 %:
it would ellipsize, so the strip's `labelSidePadding` goes from 2 dp to 1 dp (20.4 dp); (2) the arranger tests keep
today's `roles` helper and its expectations (index-based checks like `roles("G/F")[3]` and the `C5`/`Csus4` rows would
all shift) and add a `degrees` helper for the eight steps; (3) the specification is placed as lane F left it: after
plan 16's **Holds across bar lines** paragraph, as a bold run-in paragraph like it, not a subsection; (4) plan 16's
ties carry any role (`BackingSound.Strike.Role`), so a held `4` tied over another chord strikes that chord's fourth on
the bar line: one test pins it.

Runs in lane W after plans 47 and 48: 47's value strip (`StepValueStrip`) and long-press list, 48's track sheet, and
the Text view's track-line row (`trackLineInsertions`) all list `stepChoicesOf`, so they take the new values with no
change of their own, but 47's widths and its UI test are counted on today's nine and eleven values and are updated
here. Lane F (plans 10–16, 37) has landed by then: `BackingTrackLines.kt`, `BACKING_FORMAT.md`, and `backing/CLAUDE.md`
are theirs first; plan 16 changes `stepSoundsOf` (`BackingSounds.kt`), which this plan does not touch. Find the code by
the quoted snippets.

## Problem

The owner: "We should allow all scale degrees in grooves, not just the root, 3, 5 etc."

A pitched step is one of five roles (`BackingStep.kt`):

```kotlin
/** Which note of a chord a [BackingStep.Note] plays: its root, third, fifth, seventh, or the root an octave up. */
public enum class BackingRole { ROOT, THIRD, FIFTH, SEVENTH, OCTAVE }
```

read and written by `BackingTrackLines`' `stepTokens` (`"R"`, `"3"`, `"5"`, `"7"`, `"8"`, a lowercase `r` read as `R`),
specified in `BACKING_FORMAT.md`'s step table ("`R` (`r`) `3` `5` `7` `8` | the chord's root, third, fifth, seventh,
or the root an octave up"), and played by `roleNoteOf` (`BackingChordNotes.kt`). A walking bass (`R 2 3 5`), a
country bass's sixth (`R . 6 5`), a suspended fourth resolving (`4 - 3 -`), or a pad's added second cannot be written:
`2`, `4`, and `6` are no tokens.

The format freezes when 6.0.0 ships ("A built-in groove never changes once released", the frozen fixtures in
`format/`). After the release, new tokens still reach a 6.0.0 reader (an unknown token "plays as a rest and is kept as
written"), but a 6.0.0 reader would then play a groove written for the steps as rests: adding them now is what lets
every release play them.

**What `main` builds do with the new tokens today** (read through `BackingTrackLines.stepOf`): `knownStepOf("2")` is
null, and its head `"2"` is none, so `2`, `4`, and `6` are `BackingStep.Unknown`: played as a rest, written back as they
were, the editor marking each `UNREADABLE_STEP` ("This step can’t be read, so it plays as a rest."), and the step grid
locking the track ("not editable here", `isEditable`). `2'` is likewise unknown, not `Modified`. Since no release has
written the format, only a `main` build's own drafts could hold one, and they then play as this plan says: nothing
needs migrating.

**Decision needed** (one question, two parts): which pitch a `2`, `4`, or `6` plays.

- **(A) The chord alone, recommended.** The chord's own second, fourth, or sixth where it has one (a C9's ninth, a
  sus4's fourth, a C6's sixth); else a default fixed by the chord's quality (the table in the Fix): the major second,
  the perfect fourth, and the major sixth on major, dominant, augmented, suspended, and power chords; the minor sixth on
  minor chords; the minor second and the minor sixth on diminished ones. Self-contained, so the specification states it
  in one table; a step means the same on the same chord in every song and every library groove; the arranger stays
  pure (it gets the chord already); a song without a `{key}` plays the same. Its cost: a minor chord's sixth cannot be
  right for every key (Am in C wants F, Dm in C wants B); the default picks the natural minor's, which is right for the
  commonest minor chords (vi, iii, a minor key's i and v) and wrong on a ii or a minor key's iv, where writing the chord
  as `Dm6` makes it right (the chord's own sixth wins). Likewise the iii chord's `2` (Em in C wants F) gets F♯.
- **(B) The song's key consulted.** Each degree is the key's scale note above the chord's root where the root is in the
  key, else (A). More often diatonic, but the specification must then freeze how a key is found (`{key}` in the header,
  a grid's own, a mid-song `{key}` or `{transpose}`, a minor or modal key, none at all), the Backing screen's draft and a
  library groove would play differently in each song, and the arranger needs the key handed through `BackingSource`. Not
  recommended: a large spec surface frozen for a better guess on a minority of chords.
- **(C) Chord tones only**, like `3 5 7` today (a degree the chord lacks plays the root). Never a note outside the
  chord, but `2`, `4`, and `6` would be the root on every plain triad, most of a song's chords: the feature would not do
  what the owner asks. Rejected.

Second part, within (A): **a minor chord's default sixth**: the minor sixth (recommended, natural minor, as above) or
the major sixth (Dorian, right on ii and a minor key's iv, wrong on vi).

## Fix (option A, the minor sixth)

### 1. The tokens: `2`, `4`, `6`, and nothing else

- **Added:** `2` (the second), `4` (the fourth), `6` (the sixth). With `R 3 5 7 8` they are every degree of a scale,
  so `R 2 3 4 5 6 7 8` walks a scale up from the root.
- **Not added: `9`, `11`, `13`.** They are the second, fourth, and sixth an octave up: the same pitch classes, which a
  chord-relative step already picks (a C9's `2` is its ninth's pitch class). Where a step sounds is the instrument's
  register's (`roleLowestOf`); a later version that wants a step an octave up can say so with a modifier (`2'`, the
  reserved `'`), which 6.0.0 plays as the plain `2`: "plays less", not wrong. Writing both `2` and `9` now would give
  two tokens for one note.
- **Not added: `b`/`#` forms** (`b3`, `#4`, `b7`). A step names a role in the chord, and the chord already says which
  third or seventh it has (`3` is a minor chord's minor third, `7` a maj7's major seventh). A flat or sharp written
  against the chord would play a chromatic note the chord does not have on some chord of every progression, which the
  format's rule "never wrong notes" forbids for a step that cannot know the chord it lands on. A later version can add
  approach notes as new tokens; 6.0.0 plays them as rests. Nothing is reserved for them: an unknown token already
  degrades to a rest and is kept, and `#` only puts a track aside at the start of a track's value.
- `2`, `4`, and `6` take modifiers as every head does (`2'` is `Modified(Note(SECOND), "2'")`).

`BackingStep.kt`:

```kotlin
/** One note of the chord the grid names (`R`, `2`, `3`, `4`, `5`, `6`, `7`, `8`). */
public data class Note(val role: BackingRole) : BackingStep
…
/**
 * Which note of a chord a [BackingStep.Note] plays: its root, second, third, fourth, fifth, sixth, seventh, or the root
 * an octave up, in the order of a scale from the root.
 */
public enum class BackingRole { ROOT, SECOND, THIRD, FOURTH, FIFTH, SIXTH, SEVENTH, OCTAVE }
```

The order is a scale's, so `stepChoicesOf`'s `BackingRole.entries.map { BackingStep.Note(it) }` lists `R 2 3 4 5 6 7 8`
(no ordinal is stored anywhere: grep `BackingRole` for `.ordinal` and `valueOf` and find none).

`BackingTrackLines.kt`, `stepTokens`: add `"2" to BackingStep.Note(BackingRole.SECOND)`, `"4" to …FOURTH`,
`"6" to …SIXTH`, in scale order among the others. `tokensOfSteps` follows. Nothing else changes: `stepOf`, `Modified`,
and writing go through the map.

### 2. The pitch: `roleNoteOf` (`BackingChordNotes.kt`)

Counted, as `3 5 7` are, from the chord's own root (`root`), not a slash chord's bass, in the octave from the
instrument's `lowest` up, so `R 2 3 4 5 6 7 8` rises. The chord's `intervals` are folded into the octave
(`ChordProChords`: a ninth is `2`, an eleventh `5`, a thirteenth `9`). "Has" below means "the interval is in the chord":

| Step | The chord's own, first that it has | Else, by the chord's quality |
|---|---|---|
| `2` | the major second (2: `sus2`, `add9`, `9`, `11`, `69`), else the minor second (1: `7b9`) | the minor second (1) on a diminished chord (a minor third and a diminished fifth, no perfect fifth: `dim`, `m7b5`, `dim7`); else the major second (2) |
| `4` | the perfect fourth (5: `sus4`, `11`, `711`), else the augmented fourth where the chord has it beside a perfect fifth (6 with 7: `#11`) | the perfect fourth (5) |
| `6` | the major sixth (9: `6`, `m6`, `13`, `69`, and a `dim7`'s seventh, the sixth's sound), else the minor sixth where the chord has it beside a perfect fifth (8 with 7: `b13`, `m(b6)`) | the minor sixth (8) on a chord with a minor third and no major third (minor and diminished chords); else the major sixth (9) |

So on C: `2` D, `4` F, `6` A; on Am: B, D, F; on G7: A, C, E; on Bdim / Bm7b5: C, E, G; on Csus4: D, F, A; on C+: D, F,
A; on C9: D (its ninth); on Cmaj7#11: F♯; on Dm6: B; on Cdim7: `2` D♭ (diminished), `6` A (its own 9).

Code, in the voice of the existing `when`:

```kotlin
BackingRole.SECOND -> first(MAJOR_SECOND, MINOR_SECOND) ?: root + if (isDiminished(intervals)) MINOR_SECOND else MAJOR_SECOND
BackingRole.FOURTH -> first(FOURTH) ?: AUGMENTED_FOURTH.takeIf { it in intervals && FIFTH in intervals }?.let { root + it } ?: root + FOURTH
BackingRole.SIXTH -> first(MAJOR_SIXTH) ?: MINOR_SIXTH.takeIf { it in intervals && FIFTH in intervals }?.let { root + it }
    ?: root + if (MINOR_THIRD in intervals && MAJOR_THIRD !in intervals) MINOR_SIXTH else MAJOR_SIXTH
```

with `private fun isDiminished(intervals: List<Int>) = MINOR_THIRD in intervals && DIMINISHED_FIFTH in intervals && FIFTH !in intervals`
(reuse it in `seventhOfDiminished` where it reads the same) and the constants `MINOR_SECOND = 1`, `MAJOR_SECOND = 2`,
`FOURTH = 5`, `AUGMENTED_FOURTH = 6` (equal to `DIMINISHED_FIFTH`, named for its use), `MINOR_SIXTH = 8`,
`MAJOR_SIXTH = 9` (equal to `DIMINISHED_SEVENTH`). The function's KDoc gains a sentence: "A second, a fourth, or a sixth
is the chord's own where it has one, else the one its quality makes likeliest (the specification's table): never the
root, since a plain triad has none of them." The song's key and scale are not consulted.

Unchanged and stated in the docs: a bass's first sound on a chord change plays the root whatever its step names
(`stepSoundsOf`'s `isRootOnChange`), a `2` included; the whole chord (`x`, `~`) is not affected.

### 3. The step grid (`StepGridLabels.kt`, `StepGrid.kt`)

- `stepMarkOf`: `BackingRole.SECOND -> "2"`, `FOURTH -> "4"`, `SIXTH -> "6"` in the `when`.
- `stepWordOf`: `BackingRole.SECOND -> Res.string.backing_step_second`, `FOURTH -> …_fourth`, `SIXTH -> …_sixth`.
- `StepGrid.kt`: no change (`MELODIC_CHOICES` takes `BackingRole.entries` in order); update its KDoc where it lists the
  choices. A melodic track then offers 12 values (`·  R  2  3  4  5  6  7  8  x  ~  -`), a strummed one 14 (`u  m` after
  `x`), a drum still 3.
- **How each picker gets them:** plan 47's strip lists `stepChoicesOf(track.instrument)` and its long-press list the
  same; plan 48's track sheet stamps the strip's current value; the Text view's track-line row
  (`trackLineInsertions`, `CaretContextInsertions.kt`) lists `stepChoicesOf` with `stepWordOf`. None needs a change.
- **The strip's width at 360 × 640 dp** (plan 47: 328 dp of room, segments at most 48 dp, 2 dp side padding, each
  segment's 1 dp border taken off its label's room): melodic 328 / 12 = 27.3 dp a segment (was 36.4), strummed
  328 / 14 = 23.4 dp (was 29.8). A token is one glyph: at 200 % text `m`, the widest, is 18.7 dp after
  `SegmentedChoice`'s 75 % shrink, and 23.4 − 4 − 1 = 18.4 dp does **not** hold it. So the strip's
  `labelSidePadding` (plan 47's `SegmentedChoice` parameter, passed by `StepValueStrip`) goes from 2 dp to 1 dp:
  23.4 − 2 − 1 = 20.4 dp holds `m`, and the melodic 27.3 dp segments keep 24.3. Update plan 47's sentence on the
  padding in `ui/workbench/CLAUDE.md` / `controls/CLAUDE.md` where it names 2 dp. Check it in a render at 200 % on a
  360 dp window, the guitar's strip (the UI test below asserts one row and no cut label). The segments are narrower than the grid's 33 dp cells; Material's touch-bounds expansion gives a touch between
  two segments to the nearer. Accepted: splitting the strip into two rows would cost 48 dp over the grid on every track.
- The long-press list grows to 12 (14) rows: it scrolls, as it does today; it is the way to a value used once.

### 4. Strings (all 15 `strings.xml`, after `backing_step_root` in scale order, each beside its neighbours)

`backing_step_second` "Second", `backing_step_fourth` "Fourth", `backing_step_sixth` "Sixth", and in each language the
interval's name in the form its `backing_step_third` / `_fifth` use:

| | second | fourth | sixth |
|---|---|---|---|
| cs | Sekunda | Kvarta | Sexta |
| de | Sekunde | Quarte | Sexte |
| el | Δεύτερη | Τέταρτη | Έκτη |
| es | Segunda | Cuarta | Sexta |
| fr | Seconde | Quarte | Sixte |
| he | סקונדה | קווארטה | סקסטה |
| hu | Szekund | Kvart | Szext |
| it | Seconda | Quarta | Sesta |
| nl | Secunde | Kwart | Sext |
| pl | Sekunda | Kwarta | Seksta |
| pt | Segunda | Quarta | Sexta |
| ro | Secundă | Cvartă | Sextă |
| sk | Sekunda | Kvarta | Sexta |
| uk | Секунда | Кварта | Секста |

No other string changes (`backing_step_choice` formats "Second (2)").

### 5. The specification (`documentation/BACKING_FORMAT.md`)

- The step table's row becomes:

  > | `R` (`r`) `2` `3` `4` `5` `6` `7` `8` | one note of the chord: its root, second, third, fourth, fifth, sixth, seventh, or its root an octave up (see **Which note a step plays**) |

- A new paragraph after the step table's **Holds across bar lines** paragraph (plan 16's) and before the modifiers
  paragraph ("A step token is one of these heads…"), a bold run-in as that one is, **Which note a step plays.**:

  > `R` is the chord's lowest note: a slash chord's bass. Every other step is counted from the chord's own root, upward
  > within the octave above it, so `R 2 3 4 5 6 7 8` rises; `8` is that root an octave up. The reader chooses the
  > octave the root is played in for each instrument. A step plays the chord's own note of that degree; where the chord
  > has none:
  >
  > - `3` and `5` play what `R` plays, and `7` plays the root an octave up (over a slash bass that is none of the
  >   chord's notes, that bass an octave up);
  > - `2`, `4`, and `6` play the note the chord's quality makes likeliest, never the root: [the table of § 2 above,
  >   as text, with its examples on C, Am, G7, Bdim, Csus4].
  >
  > A step never consults the song's key: a groove plays the same notes on the same chord in every song. A bass's first
  > note on a chord change is that chord's root, whatever its step names.

  (Check the existing wording of the `3 5 7` fallback against `roleNoteOf` and the arranger's goldens while writing
  this; the spec has not stated it until now, and this is where it is frozen.)
- "Rules for writers": no change. "Reserved characters and words": no change (nothing is reserved for `9`, `b`, `#`).

### 6. Docs

- `libs/chordpro/.../backing/CLAUDE.md`, the token bullets (after "`u` and `m` are lowercase only…"): "The pitched
  steps are `R` (`r`) `2 3 4 5 6 7 8` (`BackingRole`, in a scale's order); `9` `11` `13` and flat or sharp forms are no
  tokens: an octave is a later modifier's, and a step names a role of the chord, whose own third or seventh it plays."
- `ui/backing/CLAUDE.md`, **Roles**: after "`8` is the chord's root an octave above the one `3 5 7` are counted from…"
  add "`2 4 6` are the chord's own where it has one (a `9`'s ninth, a `sus4`'s fourth, a `6`'s sixth), else a default
  by its quality (`roleNoteOf`, tested, the specification's table): the major second, the perfect fourth, and the major
  sixth, but a minor chord's sixth is the minor one and a diminished chord's second and sixth the minor ones; never the
  root, and never the song's key."
- `ui/workbench/CLAUDE.md`, the cell / strip bullet that lists `R 3 5 7 8` (plan 47 rewrote it): `R 2 3 4 5 6 7 8`.

## Tests

- `BackingStepTokensTest`: `stepOf("2")`, `("4")`, `("6")` are `Note(SECOND)`, `Note(FOURTH)`, `Note(SIXTH)`;
  `stepOf("6'")` is `Modified(Note(SIXTH), "6'")`; `stepOf("9")`, `("b3")`, `("#4")`, `("26")` stay `Unknown`; a track
  `bass: R 2 3 4 5 6 7 8` is written back byte for byte and `isFullyRead`.
- **Frozen fixture**: `BackingFormatV1.SONG`'s bass line `R . 3 . 5 . 7 . | 8 . r . R - - .` becomes
  `R 2 3 4 5 6 7 . | 8 . r . R - - .` (same width, so no column moves), and `BackingFormatTest`'s
  `version 1 song reads as the format says` asserts `steps(style, 3)[0]` is `R 2 3 4 5 6 7 .` as `Note`s and a rest
  (its existing `steps(style, 3)[1][2]` still `ROOT`). Allowed now because no release has frozen the fixture; it is the
  release that freezes it with these tokens in it.
- `BackingArrangerTest`: the `roles` helper (`bass: R 3 5 7 8`) and every test using it stay as they are (several
  index into it, `roles("G/F")[3]`, and `C5` / `Csus4` list its five); a new helper beside it,
  `private fun degrees(chord: String) = arrange(bars("| $chord |"), "bass: R 2 3 4 5 6 7 8").hits.map { it.hit.notes.single() }`
  (bass from E1, so C is 36), for new tests:
  - `every degree plays its note on a major chord`: C → `[36, 38, 40, 41, 43, 45, 48, 48]` (no seventh, so `7` is the
    octave).
  - minor: Am (A1 = 33) → `[33, 35, 36, 38, 40, 41, 45, 45]` (F the minor sixth).
  - seventh: G7 (G1 = 31) → `[31, 33, 35, 36, 38, 40, 41, 43]`.
  - new `a fourth held over the bar line strikes the next chord’s fourth`: a guitar step track, which plan 16's
    `tiedOverBarLines` ties, `guitar: 4 - - - | - . . .` over `| C | F |`: the tied piece struck on F's bar line is F's
    fourth (B♭2, 46), not C's fourth held on and not F's root; a bass is left out (its first note on a change is the
    root).
  - new `a diminished chord’s second and sixth are the minor ones`: Bdim (B1 = 35) → `2` 36, `6` 43.
  - new `a chord’s own second, fourth, and sixth win`: C9 `2` 38, Csus4 `4` 41 and `3` 36 (no third: the root),
    Dm6 (D2 = 38) `6` 47 (B), Cmaj7#11 `4` 42 and a chord with a minor sixth beside its fifth `6` 44 (use
    whichever spellings `ChordProChords.parse` reads with those intervals; check with a probe and drop a case none parses).
  - new `a slash chord counts its second from its own root`: C/E `R` is its bass E1 (28), `2` is D above C's root (38).
  The numbers are worked from `BASS_LOWEST = 28` and `placed` (C is 36, A 33, G 31, B 35, D 38); the existing tests'
  `listOf(36, 40, 43, 48, 48)` is today's five roles of C.
- `StepGridTest`: `stepChoicesOf(BackingInstrument.BASS)` is Rest, the eight roles in scale order, Hit, Sustain, Hold
  (12); a guitar's 14, `Upstroke` and `MutedStroke` after the Hit.
- UI, plan 47's `BackingValueStripTest`: its "nine values" for the bass become twelve (`Second (2)` among them, between
  `Root (R)` and `Third (3)`), the guitar's "eleven" fourteen; its 200 % one-row assertion now runs on the guitar's 14;
  add: selecting `Sixth (6)` and clicking bass step 3 makes it Sixth (its state description), and the stored draft's
  bass line holds `6`.

Run `./gradlew :libs:chordpro:desktopTest :presentation:music:desktopTest :presentation:song-view:desktopTest` and
`:tools:screenshots:test --tests "*BackingValueStripTest*" --tests "*BackingFlowTest*"`.
