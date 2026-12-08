# Light the playing step in the draw phase, so that a step of the playhead recomposes nothing

**Kind:** performance  ·  **Severity:** medium  ·  **Platforms:** all (worst on wasm and low-end Android)
**Files:** `presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingStepGrid.kt`,
`…/backing/StepTrackCells.kt`, `…/backing/CLAUDE.md` (the step grid's "The playhead" bullet),
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingFlowTest.kt`
(only if its colour checks need a wait added)

**Challenged:** amended — the recomposition-counting test (a test-only `CompositionObserver` parameter of
`runAppTest`, an experimental runtime API) is cut: the sweep's own two fixes of the same kind on the chord lane
(`87c116e97`, `483a4b060`) landed without one, and the existing colour checks drive the new draw path. The fix itself
is sound: the state is written by the coroutine and read only while drawing, no semantics carry the light, and a lit
step a new grid no longer has matches no cell.

After plan 01 (both edit `rememberLitStep`: plan 01 its `litStepOf` call, this plan what it returns); not in parallel
with plan 24 (both edit `StepCell` and `CellMark` in `StepTrackCells.kt`).

(`…/backing/` is `presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/`.)

## Problem

The playhead's lit step is a value handed down through composition, so every step of the loop recomposes the whole
grid's scaffolding and loops over every cell.

`BackingStepGrid.kt`, `rememberLitStep` keeps the step in a state but returns its value:

```kotlin
private fun rememberLitStep(grid: StepGrid, heardBeat: StateFlow<MetronomeBeat?>, loop: BackingLoop?): LitStep? {
    var litStep by remember { mutableStateOf<LitStep?>(null) }
    ...
    return litStep
}
```

A composable function returning a value has no restart scope of its own, so the read in `return litStep` belongs to
`BackingStepGrid`'s scope, which the coroutine's write (`litStep = litStepOf(...)`, once a step) invalidates. Traced
from there, per step:

1. `BackingStepGrid` recomposes; its `BoxWithConstraints` content lambda captures `litStep`, so it is a new lambda and
   the subcomposition recomposes too.
2. `grid.tracks.forEach { track -> StepGridRow(..., litStep = litStep, ...) }`: every row's `litStep` parameter changed,
   so every `StepGridRow` recomposes (strong skipping cannot skip it).
3. Each row runs `val bars = track.rowOf(grid.bars)`, which builds a new `List` every time
   (`List(gridBars) { bar -> own[bar % own.size] }`), so `StepTrackCells` recomposes on two counts: the new `bars`
   instance (an unstable parameter compared by identity) and the new `litStep`.
4. `StepTrackCells` loops over every cell of the row, running per cell a `CompositionLocalProvider`, a
   `textResource(Res.string.backing_track_step, trackName, (bar * cells.size + index + 1).toString())` (a localized
   lookup and a string fill), a `LitStep(bar = bar, step = index)` allocation for `isLit = litStep == LitStep(...)`,
   and the `StepCell` call. The `StepCell`s themselves skip, except the two whose `isLit` flipped in each row (the step
   leaving and the step arriving), which recompose their `OverflowMenu`, `CellMark`, and `Text`.

An 8-bar pattern of 6 tracks at sixteenths is 6 × 8 × 16 = 768 cells; at 120 bpm the playhead moves 8 times a second,
so about 6,000 loop iterations, string fills, and allocations a second while the loop plays, plus 12 cell
recompositions a step, all on the main thread, beside the audio the same device is rendering.

What the lit step changes is colour only (`CellMark`): the container (`isLit -> colors.primary`) and the mark's text
(`isLit -> colors.onPrimary`). Nothing laid out depends on it (`fontWeight` depends on the step, not on the light), and
no semantics carry it.

`StepPlayhead.kt`'s `litStepOf` and `millisToNextStepOf` are pure and stay; `rememberLitStep`'s coroutine is right
(woken a step at a time, idle on the beat's last step, reading `currentGrid` and `currentLoop` only inside the
coroutine, which is the 72nd sweep's fix: its first version read a `rememberUpdatedState` before the frame's
recomposition and regressed). Only the way its result reaches the cells is wrong.

## Fix

1. **`rememberLitStep` returns the state, not its value**: `State<LitStep?>` (the remembered `mutableStateOf` itself,
   not a `by` delegate). Its effect body is unchanged: keep `LaunchedEffect(heardBeat, loop != null)`, the
   `rememberUpdatedState` holders read only inside the coroutine, `withFrameMillis`, and the step-at-a-time `delay`.
   Nothing reads the state in composition any more, so the 72nd sweep's trap (a state read in the same composition
   that writes it) cannot come back: the coroutine writes, only the draw phase reads.
2. **Hand the state down** through `StepGridRow` and `StepTrackCells` as `litStep: State<LitStep?>` (stable, the same
   instance for the grid's lifetime, so rows skip). In `StepTrackCells` pass each cell
   `isLit = { litStep.value.let { it != null && it.bar == bar && it.step == index } }` (a `() -> Boolean`; no `LitStep`
   allocated per cell or per frame).
3. **`CellMark` reads it only while drawing**:
   - the container: replace `.background(color = container, shape = CELL_SHAPE)` by a `drawBehind` that draws the
     `CELL_SHAPE` rounded rect (8 dp corners) in `if (isLit()) colors.primary else container`, where `container` keeps its
     `isSounding` / `isBeatStart` choice without the `isLit` branch;
   - the mark: replace Material's `Text` by `BasicText` with `color = ColorProducer { if (isLit()) colors.onPrimary else content }`
     and `style = MaterialTheme.typography.titleSmall.copy(fontWeight = …)` (the same weight rule), keeping
     `Modifier.clearAndSetSemantics {}`. `BasicText`'s `ColorProducer` is read in the draw phase, so a change of light
     redraws the text without measuring or composing it.
   Both read a snapshot state in a draw block, which invalidates only that node's drawing.
4. **Remember the row**: in `StepGridRow`, `val bars = remember(track, grid.bars) { track.rowOf(grid.bars) }`, so an
   unrelated recomposition of the grid (a mute, a volume change: `level` and `isHeard` are per row) does not hand
   every row's cells a new list.
5. **The cell's spoken name** stays a `textResource` per cell: after this fix it runs only when a row recomposes for an
   edit, never per step, which is not worth more code.

**Windowing the rows** (composing only the visible bars of an 8-bar pattern) is not part of this plan: once a step
composes nothing, the remaining cost is the first composition and an edit's, both one-off, and lazy rows would break
the one `ScrollState` every row shares (`bounceHorizontalScroll(horizontalScrollState)`) and the `animatePlacement`
rule. Reconsider only if a measured first composition of an 8-bar, 8-track pattern is slow on a low-end Android
device.

Update the "The playhead" bullet of `…/backing/CLAUDE.md`: the lit step is read only where the cells draw, so a step
recomposes nothing.

## Checked against the fix

- **The 72nd sweep's trap**: `currentGrid` and `currentLoop` stay read inside the coroutine only, after its
  `withFrameMillis` or `delay`; the lit step's state is written there and read in draw blocks alone, so no composition
  reads a state the same frame writes. Do not turn the state into a `derivedStateOf` over `grid`, and do not read it in
  `StepTrackCells`' body to pick the two changed cells: either puts the read back into composition.
- **A grid changed under the lit step** (the pattern shortened from 8 bars to 4 while bar 6 is lit, a resolution
  changed): the state keeps the old step until the coroutine's next wake (a step, or the next beat), as the value did;
  a cell is lit only where its own bar and step equal it, so a bar the grid no longer has lights nothing.
- **Accessibility**: the lit cell says nothing today (`contentDescription` and `stateDescription` are the track, the
  step's number, and what it holds), and nothing is added.
- **Hebrew**: the row is laid out left to right (`StepGridRow`) and the light is a fill of the cell's own bounds, so
  nothing mirrors.
- The lambdas handed down (`isLit`) capture the remembered state and two `Int`s, so strong skipping keeps each cell's
  lambda and `StepCell` still skips.

## Tests

No new test: `BackingFlowTest`'s "the Backing screen plays its draft …" already reads the lit cell's colour off the
rendered picture (`colorOf(firstStep) != unlitStep` after a beat, and the bar's after the next), which now passes only
if the draw-phase read invalidates the cell. Keep it green; a recomposition count is not pinned (see Challenged).
