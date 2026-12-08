# Restart a style's pattern where each section starts, so the loop is the chart's own length

**Kind:** bug (musical, playhead, performance)  ·  **Severity:** medium  ·  **Platforms:** all
**Files:**
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingArranger.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingLoop.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/CLAUDE.md` ("Time": "The loop"),
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingArrangerTest.kt`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingLoopTest.kt`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingPlayerTest.kt`,
`presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/StepPlayhead.kt`,
`presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingStepGrid.kt` (`rememberLitStep`),
`presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/CLAUDE.md` ("The playhead"),
`presentation/feature-backing/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/StepPlayheadTest.kt`,
`documentation/plans/backing-track.md` (step 4's "The loop lasts until the grid and every pattern come round together.")

**Challenged:** amended — the one-section exception (a chart shorter than its pattern looping until both come round)
**Decided** (owner, 2026-12-08): (a) a pattern restarts at each section's start and runs on through its repeat passes; the loop is always the chart's own length.
and the engine's `passBars` that existed only to serve it are cut: the loop is always the chart, so `:libs:metronome`
is not touched; the exception is kept as the owner's option (a2). The plan's own tests contradicted its rule (a 2-bar
pattern over a 3-bar section), and its `barsIntoSection` was longer than a loop cut at 4,096 bars; both fixed.

Lands before plan 02 (both edit `backingLoopOf`) and before plan 20 (both edit `rememberLitStep`: this plan what it
works out, plan 20 how its result reaches the cells), in one lane with them or merged first.

**Decision (the owner's, awaiting):** where a pattern restarts. This plan is written for the recommended option.
- **(a, recommended)** At each section's (grid's) start, running on through that section's repeat passes, and **the
  loop is the chart**: an 8-bar phrase over a 2-bar vamp played four times still reaches its fill; a section whose heard
  bars are fewer than the pattern's plays the pattern's first bars. The loop's wrap is a section's start like any other,
  so a chart of one 4-bar section under an 8-bar pattern plays its bars 1–4 (today: all eight, over two passes), until
  the section is played twice or made longer. One rule, no loop longer than the chart, and no edit that jumps.
- (a2) As (a), but a chart of **one section shorter than its longest pattern** runs the pattern on round the loop,
  which is then lcm(chart, pattern) bars: the starting draft with its pattern lengthened to 8 keeps playing all eight.
  It costs a second rule that ends the moment a second section is added (the fill then goes unheard, as in (a)), keeps
  `loopBarsOf`'s lcm, and keeps the jump of (3) below on Add bar for that chart, unless the engine also learns the
  chart's length (an `Accompaniment.passBars` and a new place rule in `MetronomeSequencer.applyPendingTiming`). No
  built-in style is longer than two bars, so only a pattern the player lengthened past a one-section chart is affected.
- (b) At every pass of a section too (`ChordLane.litPassOf`'s passes): an 8-bar pattern over a section repeated four
  times plays its bars 1–2 four times, and never its fill.
- (c) Leave it (the least common multiple of the chart and the patterns).

Not the 72nd sweep's dropped idea ("picking a two-bar pattern's bar by chord run"): this restarts by form, never by
chord.

## Problem

`arrangeBacking` picks a track's pattern bar by the loop's bar, counted across the whole loop
(`BackingArranger.kt`, `soundsOf`):

```kotlin
is BackingPattern.Steps -> pattern.bars.takeIf { it.isNotEmpty() }?.let { stepSoundsOf(it[loopBar % it.size], bar, isRootOnChange, previousChord) }.orEmpty()
```

and makes the loop as long as it takes the chart's heard bars and every pattern to come round together
(`loopBarsOf`):

```kotlin
val loop = patternBars.fold(gridBars.toLong()) { loop, bars -> if (loop > MAX_LOOP_BARS) loop else loop / gcd(loop, bars.toLong()) * bars }
return if (loop > MAX_LOOP_BARS) gridBars else loop.toInt()
```

`backingLoopOf` (`BackingLoop.kt`) hands it every grid's bars flattened, so nothing of the sections reaches it:

```kotlin
val accompaniment = arrangeBacking(
    bars = grids.flatMap { it.bars },
```

1. **The pattern ignores the form.** Intro 2 + Verse 8 + Chorus 8 (18 heard bars) under an 8-bar groove whose bar 8 is
   a fill: the Verse starts on pattern bar 3, the fill lands in the Verse's sixth bar, and it moves on every pass, since
   the loop is lcm(18, 8) = 72 bars.
2. **The loop is up to 8× the chart.** A 121-bar chart with an 8-bar pattern arranges lcm(121, 8) = 968 bars (about
   29,000 hits for a busy style), rebuilt on every draft edit (each tempo step among them) and walked again by
   `AccompanimentRenderer.loopOf` on every fader step; on the web all of it on the main thread (plan 04).
3. **An edit that changes the chart's length jumps the playhead.** The sequencer keeps the loop's place on an update
   from the next beat by wrapping it (`MetronomeSequencer.applyPendingTiming`):

   ```kotlin
   } else if (nextLoop != null) {
       loopBar %= nextLoop.bars
   }
   ```

   With an 8-bar pattern over 17 bars the loop is 136 bars; at loop bar 40 (chart bar 40 % 17 = 6) adding a bar gives
   18 bars and a 72-bar loop, 40 % 72 = 40, chart bar 40 % 18 = 4: the playhead and the sound jump two bars back.
   (A change of the pattern's length alone keeps the chart bar, both loops being multiples of the chart, but moves the
   pattern's bar.)

The step grid's playhead follows the same count (`StepPlayhead.kt`, `litStepOf`): `LitStep(bar = loopBar.mod(maxOf(1, bars)), …)`,
fed the beat's `accompanimentBar` by `rememberLitStep` in `BackingStepGrid.kt`.

## Fix

### What a heard bar carries

Every heard bar gets its **index within its section's heard bars** (repeat passes included, since `ChordProGridPlayback`
expands a grid's repeats into its heard bars): Intro 2 + Verse `|: 4 bars :|` + Chorus 8 gives
`0 1 | 0 1 2 3 4 5 6 7 | 0 1 … 7`.

- `arrangeBacking` takes the sections instead of the flattened bars: `sections: List<List<GridPlayedBar>>` (each grid's
  `bars`, in the text's order). Null where every section is empty, as for no bar today. Update its KDoc.
- **The loop's length is the chart's heard bars**, the first `MAX_LOOP_BARS` of them as today
  (`sections.flatten().take(MAX_LOOP_BARS)`). `loopBarsOf` and `gcd` go; `MAX_LOOP_BARS`' KDoc loses "and no pattern
  lengthens a loop past it".
- One internal function in `BackingArranger.kt` gives the pattern bar of every loop bar, so the arranger and the
  playhead agree:

  ```kotlin
  /**
   * For each of the loop's [loopBars] bars, how far into its section's heard bars it is: the bar a pattern plays
   * there, round the pattern's own length.
   */
  internal fun barsIntoSectionOf(sections: List<List<GridPlayedBar>>, loopBars: Int): List<Int> =
      sections.flatMap { it.indices }.take(loopBars)
  ```

  (`take`, so that it is as long as a loop cut at `MAX_LOOP_BARS`.)
- `soundsOf` takes the pattern bar instead of the loop bar for the pattern:
  `it[barsIntoSection[loopBar] % it.size]`; the chart bar is `bars[loopBar]`.
- **Unchanged, and say so in a test (below)**: `chordBefore` (the bass's chord before a bar) still walks the loop's
  heard bars backwards across section boundaries and the loop's wrap, since a bass moving to a new section's chord is a
  chord change like any other; `heldOverBarLines` still joins a pad's `~` across a section boundary on the same chord,
  since it reads sounds, not pattern bars (one bar line only, never across the loop's end, as now).

### What the loop carries for the playhead

- `BackingLoop` gains `val barsIntoSection: List<Int>` (from `barsIntoSectionOf`, `accompaniment.bars` long), KDoc:
  the bar of the pattern each loop bar plays, which the step grid lights. `mixedBy` reads nothing of it.
- `litStepOf` (`StepPlayhead.kt`) takes `patternBar: Int` in place of `loopBar` (`LitStep(bar = patternBar.mod(maxOf(1, bars)), …)`),
  its KDoc saying the bar is the one into its section round the grid's bars.
- `rememberLitStep` (`BackingStepGrid.kt`) passes
  `patternBar = currentLoop?.barsIntoSection?.let { it.getOrNull(loopBar.mod(it.size.coerceAtLeast(1))) } ?: loopBar`,
  read where `bpm` is read: inside the coroutine, each time a step is worked out (never in composition, the 72nd
  sweep's rule for `currentLoop`). The beat may come from the loop the engine played a moment before an edit's loop
  arrives (the screen holds the new loop at once, the engine from the next beat, heard a queue's depth later); for
  that beat the lit bar may be the new chart's, as the lit step's tempo already is.
- `ChordLane.litBarOf` and `litPassOf` need nothing: they already go by the heard bars (`loopBar.mod(heard.size)`).

### The engine is not touched

The loop being the chart, the place the sequencer keeps on an update from the next beat (`loopBar %= nextLoop.bars`)
is the chart's bar, so (3) is gone for every chart. Traced:

- A bar added at or after the one heard, a pattern's length changed, a tempo step, a style picked: the same bar plays
  on; a longer or shorter pattern plays the bar of it that the place in the section asks for.
- The bar being heard removed (not the last): its index names the bar after it, which plays the rest of the bar from
  the next beat, then the bar after that. The last bar removed: `k % (N − 1)` is 0, the chart's first bar from the next
  beat. Both are the edit's own consequence, not a jump.
- **Left as is (name it in the CLAUDE.md)**: an edit before the bar heard (a bar or a section added or removed
  earlier, an earlier section's passes changed) moves the heard bar by as many bars, since the place is an index, not
  the bar's identity. Keeping the identity would need `BackingPlayer` to hand the engine a place, which its API has no
  way to say; not built.
- The count-in, the Metronome screen, and song details (no accompaniment, or one started at its bar zero) see no
  change: nothing in `:libs:metronome` changes.

### The docs

- `ui/backing/CLAUDE.md`, "Time", "The loop" bullet, becomes: "**The loop** is the chart's heard bars, every section's
  in order (its first 4,096 at most). A pattern restarts where each section starts and runs on through its repeat
  passes; a section of fewer heard bars than the pattern plays its first bars, the loop's wrap being a section's start
  like any other. So the loop's bar is the chart's, which an edit from the next beat keeps (an edit before the bar
  heard moves it by as many bars). Each style track is one engine track in its order; an unknown instrument is an
  empty one at level 0."
- `feature-backing`'s CLAUDE.md, "The playhead": "the bar lit is the loop's bar round the longest pattern" becomes "the
  bar lit is the pattern's bar the loop plays (`BackingLoop.barsIntoSection`) round the longest pattern".
- `documentation/plans/backing-track.md` step 4: "The loop lasts until the grid and every pattern come round together."
  becomes "A pattern restarts at each section and runs on through its passes; the loop is the chart."

## Tests

In `BackingArrangerTest`, a helper reading several grids (`ChordProGrids.gridsOf(...).map { it.bars }`) and a pattern
whose bars are told apart by where their one hit falls (pattern bar *i* of an 8-step bar hitting on step *i*, a kick),
so each loop bar's pattern bar reads off its hit's tick. The existing tests hand their one grid as one section.

- a 2-bar pattern over a one-section 3-bar grid: 3 loop bars, pattern bars `0 1 0`;
- the existing "a pattern longer than the grid plays all its bars before the loop repeats" becomes "a pattern longer
  than a section plays its first bars, and all of them once the section's passes reach": an 8-bar pattern over one
  section of `| C | F | G | C |` is 4 loop bars, pattern bars `0 1 2 3`; over the same section written `|: … :|`
  (eight heard bars), 8 loop bars, `0 … 7`;
- a 4-bar pattern over sections of 3 and 6 bars (9, not a multiple of 4): 9 loop bars, pattern bars
  `0 1 2 | 0 1 2 3 0 1`;
- an 8-bar pattern over Intro 2 + Verse 3: 5 loop bars, the Verse's first bar on pattern bar 0;
- a section of `|: C | G :|` (four heard bars) and one of `| F |` under a 4-bar pattern: pattern bars `0 1 2 3 | 0`
  (the run goes on through the repeat pass);
- one section of 12 bars under an 8-bar pattern: 12 loop bars, bar 9 on pattern bar 0;
- the existing "a chart longer than a loop holds plays its first bars", over two sections: 4,096 loop bars, and
  `barsIntoSectionOf` as long;
- a bass whose pattern's first step is `5`, over a Verse ending on G and a Chorus opening on C: the Chorus's first note
  is C's root (the chord-before logic across a section boundary), and a pad's `~` over a section boundary on the same
  chord is one hit (held over), as within a grid.

In `BackingLoopTest`: `barsIntoSection` of a two-section text is the bars into each section, and its length is
`accompaniment.bars`.

In `StepPlayheadTest`: the existing `loopBar` cases renamed to `patternBar`, the same answers.

In `BackingPlayerTest`: on a two-section draft of 5 heard bars under an 8-bar pattern, an update adding a bar gives a
loop of 6 bars (the chart's, not lcm(6, 8) = 24).

`MetronomeSequencerAccompanimentTest`'s "a loop made longer or shorter from the next beat carries on from its bar"
already pins the place kept; nothing is added there.
