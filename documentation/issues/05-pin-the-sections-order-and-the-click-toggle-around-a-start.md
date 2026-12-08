# Pin the order a chart's sections and passes play in, and the click toggled around a backing's start and stop

**Kind:** tests  ·  **Severity:** low  ·  **Platforms:** all
**Files:**
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingLoopTest.kt`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingPlayerTest.kt`;
only where a new test fails on a real defect,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingLoop.kt` or
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingPlayer.kt`
**Challenged:** sound

Runs after plans 01 and 02 (same test files). What they add is left out here: the first grid silent and its tempo
(plan 02), and the bass's root and a held pad at a section boundary (plan 01's arranger tests). **If plan 01 was not
landed** (the owner chose to leave the pattern as it is), add those two here instead, in `BackingLoopTest` through
`backingLoopOf` as below.

No test is `@Ignore`d: a test here that fails on a real defect fixes that defect first, in its own commit before the
test's, and stops the plan for the owner where the fix is not obvious.

## Problem

What the section and click work of the last days landed with nothing pinning it, checked against the tests at the
reviewed commit:

- `BackingLoopTest`, "every grid plays one after another at the first one's tempo and time signature", asserts only
  `assertEquals(5, loop.accompaniment.bars)` and the tempo: a loop playing the Chorus before the Verse, or the Verse's
  repeat after the Chorus, passes it.
- `BackingPlayer.toggleClick` while a start is still being arranged (`_loop.value` null) only sets `isClickChosen`,
  which `apply` then reads (`val isClickSounding = isJoiningClick || isClickChosen`): no test toggles between
  `start` and the loop arriving; "the click chosen while nothing plays…" toggles before `start`.
- `BackingPlayer.stop` for a backing that joined a playing click whose clicks were then silenced takes the `else`
  branch (`metronome.stop()`), as its KDoc says ("unless it joined a click that sounds, which plays on"); the tests
  cover a joined click still sounding ("stopping the backing under a playing click…") and a backing from silence, not
  this one.

## Fix

Tests only (below).

## Tests

`BackingLoopTest`:

- **Sections and passes in order**: a Verse `|: C . . . | G . . . :|` and a Chorus `| F . . . |` under a style of the
  text's own with one bass track `bass: R . . .` play bars whose bass roots are C, G, C, G, F (MIDI 36, 31, 36, 31, 29
  from the E1 register), read as each bar's first bass hit.

`BackingPlayerTest` (its `player()` helper and the `draft(...)` text, which reads no resource):

- **The click chosen while the start is being arranged**: `player(arrangingDispatcher = StandardTestDispatcher(testScheduler))`,
  `start(draft("C . . ."))`, `toggleClick()`: `isClickSounding` is true, and no update and no start reached the engine;
  after `runCurrent()`, `metronome.starts.single().isClickSounding` is true. And the reverse: the click chosen before,
  `start`, `toggleClick()` while arranging: the start arrives with the clicks silent, and the choice stays silent after
  `stop()`.
- **A joined click silenced, then Stop**: `metronome.start(click)`, `start(draft("C . . ."))`, `toggleClick()` (the
  clicks silenced under the backing), `stop()`: the engine is stopped (`metronome.stops == 1`), both layers being off,
  and `isPlaying` is false. (The behaviour the KDoc states; plan step 9's open ruling on a song's Stop under sounding
  clicks is a different case and stays open.)
