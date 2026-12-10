<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Hold a sound over the bar line where the next bar of the pattern opens on a hold (`-`), and write that into the spec

**Kind:** bug (file format) · **Severity:** high · **Platforms:** all
**Files:** `presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingSounds.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingTiedBars.kt` (new),
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingHeldChords.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingArranger.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/CLAUDE.md`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingTiedBarsTest.kt` (new),
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/backing/BackingStep.kt` (KDoc),
`documentation/BACKING_FORMAT.md`
**Challenged:** amended — step 3 answered from the engine (no `libs/metronome` change: a longer hit rings longer, past
its bar and the loop's end, one render per sound), and the fix rewritten so it is correct: the opening holds are read by
`stepSoundsOf` with the sound tied in (so swing, plan 13's warp, a short bar's cut, chord changes inside the holds, and
the bass's root rule all apply, with no second root after a change), "reaches its bar's end" means the bar's played
length (a short bar's cut, not 1), chains of whole-bar holds carry on, held voices keep `heldOverBarLines`' limits, the
loop's wrap ties (as `chordBefore` and "the wrap is a section's start like any other" already read it), and the spec
text is written in full (the spec has no "What plays" section; the change rule a hold follows is stated in it now).
No shipped or test file has a bar opening on `-`, so nothing existing changes sound.

Lane F: after plan 13 (both write `documentation/BACKING_FORMAT.md` and the two `CLAUDE.md` files; this plan does not
edit `BackingFeel.kt`, and works with either `BackingSwing.positionOf`), before plan 15 (spec only, another section).

## Problem

Reported by the owner, on a guitar track of two bars:

```
{x_campfire_track: guitar: x - x - x ~ x x | - - x - x ~ x -}
```

The last chord of the first bar should ring through the first two steps of the second. It does not: the second bar
opens on silence. `stepSoundsOf` (`BackingSounds.kt`) reads one bar at a time, and a hold with nothing struck before it
in its own bar is skipped as a rest:

```kotlin
val strike = strikeOf(step)
if (strike == null) {
    index++
    continue
}
```

The only thing carried over a bar line is `heldOverBarLines` (`BackingHeldChords.kt`): a held chord (`~`) of a held voice
(pad, organ, tone) joined to the next bar's `~` of the same chord. A guitar, a piano, or a bass has no way at all to tie
a note over the bar line, in the grid or in the text, although the step grid offers Hold on a bar's first step like on
any other (`StepGrid.kt`, `MELODIC_CHOICES` / `STRUMMED_CHOICES`), where it silently means a rest.

The specification's step table says of `-` only "the sound before lasts through this step too (after a rest, a rest)"
and of `~` "held until the next step that sounds or the bar's end": it does not say what a bar's first `-` means, nor
(anywhere) what a held sound does at a chord change. Once 6.0.0 ships that reading is frozen as "a rest", and a tie over
the bar line could then only come as a new token or a `requires` feature (which makes an older reader play the
automatic groove instead).

Checked: no built-in groove (`presentation/resources/src/commonMain/composeResources/files/backing/*.cho`), no file of
the demo library, no frozen fixture (`libs/chordpro/src/commonTest/.../backing/format/BackingFormatV1.kt`), no test
groove, and not the automatic style (`AutomaticBackingStyle.kt`) has a bar opening on `-` (one test builds such a
style, `GrooveChoicesTest`'s `style("Mine", BackingStep.Hold, BackingStep.Rest)`, and never arranges it). So either
reading changes nothing that ships; this is the last moment it can be chosen.

## Fix

**Decision for the owner** (the recommended option first):

- **(a) A bar's opening holds continue the sound before, as inside a bar (recommended).** A track's bars are read as one
  row: a bar opening on `-` holds on the sound reaching the end of the bar the same track played before it, and that
  sound, held on, follows the rule a hold already follows inside a bar: it ends at a chord change it reaches and the new
  chord is struck on the change, here the bar line. One rule for `-` wherever it stands, which a third-party reader can
  follow without a special case at the bar line.
- **(a′) Only over the same chord.** As (a), but where the bar opens on another chord the opening holds are rests. Its
  one merit: a tie is only ever a longer sound, never a new strike, so the loop's first pass and a start from a later
  section never hear a strike the holds made. Against it: `-` reads differently at the bar line than inside a bar
  (`x - - -` over `| C G |` strikes G on beat 3; `x | -` over `| C | G |` would fall silent), and the push the owner
  wrote (`… x x | - - x …`) goes silent on every chord change, where a player would at least sound the new chord. Once
  frozen, turning those rests into sounds later is "plays more", which only a `requires` feature may do.
- **(b) Specify the rest.** Leave the player, say in the specification that a bar's opening `-` is a rest, and have the
  step grid offer no Hold on a bar's first cell (its choices are per instrument today, `stepChoicesOf`, so this needs
  choices per cell, and the Text view can still write one). A tie then needs a later version's token or `requires`
  feature, which an older reader plays as a rest or as the automatic groove.

(a) is recommended: it is what a written hold means to a player, it is the in-bar rule already played
(`stepSoundsOf`'s KDoc, `ui/backing/CLAUDE.md`'s "Changes inside a bar"), and nothing shipped changes.

### For (a)

1. **The engine needs no change** (step 3 of the earlier draft, answered from the code). `BackingTiming.hitOf` makes a
   hit's duration from `sound.end` with no clamp to its bar (`endTick = barStarts[loopBar] + (sound.end * barTicks)`,
   `duration = millisOf(endTick - tick - delay, bpm)`; only the humanizing delay is kept before the loop's end).
   `AccompanimentRenderer` places a hit at its tick round the loop and damps it at its duration
   (`RenderedSound.dampFrameOf`), and the mixer plays a placed sound on across bar lines and the loop's wrap. A plucked
   voice, the keys, and a mallet ring longer for a longer duration up to their own ring
   (`InstrumentSynthesizer.longestRingMillisOf`: guitar 4.5 s, bass 8 s, …), past which they have died away by
   themselves; a held voice (pad, organ, tone) is rendered at most `LONGEST_HELD_MILLIS` (16 s) and released there, which
   step 3's limit keeps a tie under. A sound is rendered once per voice, notes, and pitch (`SoundKey`), for the longest
   duration the loop asks of it rounded up to a whole second and capped at that ring, and reused while long enough
   (`cached.holdFrames >= framesOf(holdMillis)`): a tie makes no new sound per length, and adds memory only where a tied
   hit is the longest of its chord, within the same caps a whole-bar `x - - - - - - -` already reaches (plan 24's
   figures are per those caps). A played-once song (`isPlayedOnce`) ends at its last bar line as now; a last sound
   tied into the loop's first bar rings into the engine's end as a ringing guitar does today.

2. **`stepSoundsOf` reads a bar's opening holds with the sound tied in** (`BackingSounds.kt`). It gains a parameter
   `tie: BackingSound?`: the sound reaching the end of the bar played before, or null. Where `tie != null` and
   `steps[0] is BackingStep.Hold` (the arranger passes `step.played`, so a modified hold `-@60` is one), the run of
   leading holds `0 until h` (only the holds; rests after them stay rests, even after a tied `~`) is read as one held
   step struck as `tie.strike`, with `tie.emphasis` and `tie.isSustained`: `isHeld` is true, so it is cut at every chord
   change inside it and the later pieces strike the new chord, exactly as a held step inside a bar. Its first piece
   starts at 0 and sounds the chord the bar opens on. For the bass's root rule, where `isRootOnChange` and `tie.chord`
   differs from the chord the bar opens on, 0.0 counts as a change (put first into `unanswered` where it is missing):
   so the first piece over a new chord takes its root, and the change is answered there, the next struck step keeping
   the role written (no second root); over the same chord nothing is answered and the next struck step plays as
   written (a fifth stays a fifth). `tie = null` reads exactly as today. The KDoc says it ("A bar opening on held steps
   with [tie] given holds on that sound: …"). `soundsOf` (`BackingArranger.kt`) passes `tie` through; the strum row
   ignores it.

3. **`tiedOverBarLines`** (new `BackingTiedBars.kt`, a pure function; make `LONGEST_HELD_MILLIS` in
   `BackingHeldChords.kt` `internal` and use it from both):

   ```kotlin
   internal fun tiedOverBarLines(
       bars: Int,
       read: (loopBar: Int, tie: BackingSound?) -> List<BackingSound>,
       opensOnHold: (loopBar: Int) -> Boolean,
       lengthOf: (loopBar: Int) -> Double,
       timings: List<BackingSectionTiming>,
       isHeld: Boolean,
       barMillisOf: (loopBar: Int) -> Int,
   ): List<List<BackingSound>>
   ```

   `read` is the arranger's per-bar body (empty where the track is not heard; read, swung, and cut, see step 4).
   `lengthOf` is a bar's played length as a fraction of a whole bar: `shortBars[loopBar] / beats`, else 1 (all positions
   here are the ones `read` returns: after swing and `cutTo`, so a sound "reaches its bar's end" where
   `end >= lengthOf(bar) - EPSILON`; a short bar's sounds are cut at its length, never at 1; and a bar's end is a pair
   boundary of the swung subdivision, so neither today's swing nor plan 13's warp moves it).

   - **Fast path:** where no bar `opensOnHold`, return `(0 until bars).map { read(it, null) }`: every groove that
     ships, and every existing test, arranges bit for bit as now.
   - **The fold** goes through the bars in order, keeping `open`: the sound reaching the end of the bar just read, its
     owner bar `j` (the bar whose list holds it), and `reach`, how far bar `j`'s start is from the end of the bar just
     read, in bars (`lengthOf(j) + … + lengthOf(k - 1)`). For bar `k`, with `prev = (k - 1).mod(bars)`:
     - `incoming = open` where `opensOnHold(k)` and `timings[k] == timings[prev]`, else null; `list = read(k, incoming?.sound)`.
     - Where `incoming != null` and `list` starts with a sound at 0 (the tied piece), it **joins** the open sound where
       `piece.chord == incoming.sound.chord` and, on a held voice only, `incoming.owner == prev` and
       `(incoming.reach + piece.end - incoming.sound.start) * barMillisOf(k) <= LONGEST_HELD_MILLIS` (the limits
       `heldOverBarLines` keeps a pad and an organ to: one bar line, 16 s): the owner's sound is to end at
       `incoming.reach + piece.end` (record it per owner, the latest winning) and the piece is taken out. Otherwise the
       piece stays: the chord struck again on the bar line, as written in step 2.
     - The new `open`: the last sound left in `list` where it reaches `lengthOf(k)` (owner `k`, reach `lengthOf(k)`);
       else, where the piece joined, nothing is left in `list`, and the piece reached `lengthOf(k)` (a bar of holds
       only), the same open sound, its reach grown by `lengthOf(k)`; else null. A bar the track is not heard in reads
       empty, so nothing is carried into it or out of it.
   - **The loop's wrap ties too:** the bar before the loop's first is its last, as `chordBefore` already reads it for
     the bass, and as `ui/backing/CLAUDE.md` says of the loop ("the loop's wrap … being a section's start like any
     other"). So the fold runs once from bar 0 with nothing open, and, only where bar 0 `opensOnHold` and that run ends
     with an `open`, runs again with that `open` entering bar 0 (`prev` of 0 is the last bar, `reach` counted round);
     the second run's lists are the result. The end of the loop does not depend on what enters bar 0 unless every bar
     is held from its start to its end, when nothing is struck anywhere and nothing is open, so the second run starts
     from what every pass after the first hears.
   - **Apply** each owner's recorded end to the last sound of its list (the owner's open sound is always its list's
     last: a tied piece is first in a bar, before any sound of its own) with `copy(end = …)`.

   The first pass, and a start from a later section (`Accompaniment.startBar`), hear what the loop's hits are: a joined
   tie is a longer hit of the bar before, so the holds of the first bar heard are silent where nothing was struck before
   them, while a chord struck again on a change is a hit of the bar itself and sounds there too. That is the same every
   pass, as `chordBefore` wants.

4. **The arranger** (`arrangeBacking`, `BackingArranger.kt`): the body of `written` becomes a local
   `read(loopBar, tie)` (the same lines, with `tie` handed to `soundsOf` and so to `stepSoundsOf`, then `swung` and
   `cutTo` as now). For a track whose pattern is `BackingPattern.Steps` and whose instrument is not a drum
   (`!instrument.isDrum`: a drum's hit lasts its own sound, and a chord struck again would add a drum hit),
   `written = tiedOverBarLines(loopBars, read, opensOnHold, lengthOf, timingOfBar, notes.voice.isHeld, timing::barMillisOf)`,
   with `opensOnHold(k)` true where the track is heard in bar `k` (the existing `grooveOfBar` / `isHeardIn` test) and
   the pattern bar it plays there (`bars[patternBar % bars.size]`, a fill's bar 0, the same `patternBar` as now) has a
   first step whose `played` is `BackingStep.Hold`, and `lengthOf(k) = (shortBars[k] ?: beats) / beats`; for any other
   track `written` is `(0 until loopBars).map { read(it, null) }`. `heldOverBarLines` runs after it, unchanged: it joins
   only a next bar's first sound that is sustained and starts at 0, which a joined tie has taken out, and where a held
   voice's piece stayed for the 16 s limit its own identical check refuses the join too. (It may still join a `~` into
   the next bar's `~` that a tie has already held on past that bar; its 16 s check covers the whole length.)
   `arrangeBacking` stays well under 120 lines.

   What follows from the per-track fold, to be stated, not coded: a fill is a track of its own
   (`BackingTrack.isFill`), heard only in a section's last bar where the track it fills is not, so nothing ties from a
   track into its fill or from a fill into the next section's first bar; a section in another groove is another
   style's track, empty here, so nothing ties across a groove change; a section repeated (`times`) is heard bars like
   any other, so its passes tie into each other; a mute or a solo is a level of the whole track (`BackingTrackMix`), never
   a bar's, and changes nothing here.

5. **The writers need no change.** `spreadBars` (`StepGrid.kt`), the refit (`BackingRefit.bar`), and the regrid
   (`BackingRegrid.bar`) keep each bar's first step first and put holds only after a step, so they never write a new
   opening hold (a one-cell bar of `-` spread is `- - - -`, a hold already); `. -` stays a rest. A refit cutting a bar
   short, or a regrid to fewer steps, can make a bar's last sound reach its end where it did not (`x - . .` cut to 2/4 is
   `x -`), so a later bar opening on `-` may tie after such a lossy rewrite: accepted, as those rewrites already change
   lengths. The step grid's lit steps and playhead (`HeardStep`, `LitStep`), the editor's problems (`BackingProblems`,
   which marks no hold), the Shortcuts' caret context, and the Hold choice (its word is "Hold", no description) need
   nothing.

6. **The specification** (`documentation/BACKING_FORMAT.md`), in the track section:
   - The step table's `-` row becomes: "the sound before lasts through this step too, from the bar before where a bar
     opens on it (see **Holds across bar lines**); after a rest, a rest". The `~` row becomes: "the whole chord, held
     until the next step that sounds or the bar's end, and on through the next bar's opening `-`".
   - After the table, before "A step token is one of these heads…", add:

     > **Holds across bar lines.** A sound held on, by `-` or a `~`, ends at every chord change of the grid it reaches,
     > and the new chord is struck there the way the held sound was struck (a bass may play the new chord's root); a
     > step struck and not held sounds its step whatever changes inside it. A bar opening on `-` holds on the sound
     > that reaches the end of the bar the same track played just before it (a step struck on that bar's last step,
     > one held to its end, or a `~` lasting to it), as if the bar line were not there: over the same chord the sound
     > goes on, over another it is struck again on the bar line, for as long as the opening `-` last. The bar before is
     > the one heard just before: the pattern's previous bar, the last bar of the section heard before at a section's
     > first bar, and the last bar heard at the first, the backing playing round; the first time through, and wherever
     > playing starts, nothing sounded before, so such holds are silent there over the same chord. Nothing is carried,
     > and the opening `-` are rests, after a bar ending on a rest, from or into a bar the track does not play (a fill
     > plays instead of it, or the section plays another groove; a fill carries nothing in or out either), between two
     > bars of another meter or tempo, and on a drum, whose hit lasts its own sound. A run of opening `-` through a
     > whole bar carries the sound on into the next bar the same way. Lengths are the ones swing gives the steps (see
     > **Swing**), and a bar played shorter than its pattern (the first beats of a bar, cut) ends where it is cut. A
     > reader may strike a held sound again on a bar line where it cannot hold it that long (Campfire does so for a pad
     > and an organ held across more than one bar line or for more than 16 seconds), but never sounds a chord over
     > another. A modified hold (`-@60`) is a hold.

     (If plan 13 is not taken, write "Lengths are the ones `swing` gives the steps" without the cross-reference.)

7. **Notes:**
   - `ui/backing/CLAUDE.md`, under "A held chord over the bar line", a bullet: "**A hold over the bar line**
     (`tiedOverBarLines`, `stepSoundsOf`'s `tie`): a step track's bar opening on `-` holds on the sound reaching the end
     of the bar the track played before (the loop's last before its first), longer over the same chord, struck again on
     the bar line over another (a bass's root, the change then answered); after a rest, across a change of meter or
     tempo, into or out of a fill or another groove, and on the drums, a rest. A held voice keeps `heldOverBarLines`'
     limits (one bar line, 16 s), the next bar then striking it again." The "Changes inside a bar" bullet's "a step held
     on (`-`)" gains "(from the bar before too)".
   - `BackingStep.Hold`'s KDoc (`BackingStep.kt`): "The sound of the step before lasts through this one too (`-`); a
     bar's first ones hold on the sound reaching the end of the bar played before it. After a rest, a rest." (The
     format notes in `chordpro/backing/CLAUDE.md` hold no step list; they need nothing.)

## Tests

`BackingTiedBarsTest` (new, in `presentation/music/src/commonTest/.../ui/backing/`), through `arrangeBacking` with the
helpers `BackingArrangerTest` and `BackingFeelTest` use (`sections`, `style`, a `placed`/`placedNear` that allows
`HUMANIZING_TICKS`), 4/4 at 120 BPM (a beat 480 ticks, 500 ms; an eighth 250 ms). Each fails at HEAD (an opening hold
is a rest) unless noted:

- The owner's track, `guitar: x - x - x ~ x x | - - x - x ~ x -` over `| C | C |`: hits at 0, 480, 960, 1200, 1440, 1680,
  2400, 2880, 3120, 3360 (none at 1920), the one at 1680 lasting about 750 ms (at HEAD 250).
- The same over `| C | G |`: the hit at 1680 lasts about 250 ms, and a G hit at 1920 lasting about 500 ms opens bar 2.
- A bass, `bass: R . . . . . . 5 | - - . . 5 . . .`, over `| C | G |`: G's root at 1920 (from the holds, about 500 ms),
  then at 2880 the fifth of G (D), not a second root (at HEAD: nothing at 1920, and the root G at 2880); over `| C | C |`: the fifth at 1680 lasting about 750 ms and the fifth again at
  2880.
- The loop's wrap: `guitar: - - x x x x x x` over `| C | C | C | C |`: 24 hits, none on a bar line, the last of every
  bar, the loop's last included, lasting about 750 ms. Over `| C | C | C | G |`: a G hit at 5760 and a C hit at 0, each
  about 500 ms.
- A chain: `guitar: x - - - - - - - | - - - - - - - - | - - - - - - - -` over `| C | C | C |`: one hit, about 6000 ms;
  the same on `pad:` gives hits at 0 (about 4000 ms) and 3840 (about 2000 ms), a pad held across one bar line only.
- A short bar: the chart `| C . . . | C . | C . . . |` (its middle bar two beats) with `guitar: - - x x . . . x`: the
  short bar's hit on its fourth step (tick 1920 + 720) lasts about 750 ms, reaching its cut and tying into the third bar.
- Swing: `guitar: x . . . . . x - | - x . . . . . .` with `swing="1"`: the hit at 1440 lasts until the swung second
  eighth of bar 2, about (1920 + 320 − 1440) ticks = 833 ms.
- Nothing carried: a bar ending `. -` (`guitar: x . . . . . . - | - - x . . . . .`: the first hit about 250 ms, no hit
  on bar 2's line); two sections of different tempos (`BackingSetting.sectionTimings`), the first ending on a sound and
  the second opening on holds (no join, the second's holds silent); a section of two bars whose groove has a guitar fill,
  followed by a section opening on holds (silent); a drum, `kick: - - x . . . . x`, arranged the same as at HEAD (this
  one passes at HEAD too, and guards the drum exclusion).
- A `~` reaching the end ties: `keys: ~ . . . . . . . | - - x . . . . .` over `| C | C |`: one hit for the `~`,
  about 2500 ms.

Every existing test in `BackingArrangerTest`, `BackingFeelTest`, `BackingShortBarsTest`, and the loop and player tests
passes unchanged (no input of theirs opens a bar on `-`; the fast path keeps them bit for bit), including
`heldOverBarLines`' own (`a held chord goes on over the bar line into the same chord held`, `… over one bar line only`,
`… struck again past the longest held sound`, `… never goes on over the loop's end`).
