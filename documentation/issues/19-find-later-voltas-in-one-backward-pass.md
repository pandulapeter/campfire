<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Find the endings after a closing repeat in one backward pass, not a scan from every closing bar

**Kind:** performance  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProGridPlayback.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProGridPlaybackTest.kt`

## Problem

`ChordProGridPlayback.Player.isRepeatedAgain` walks forward from every closing bar it plays through the run of endings
after it:

```kotlin
val laterEndings = mutableListOf<Int>()
for (index in position + 1 until bars.size) {
    laterEndings += bars[index].ending ?: break
    if (bars[index].isLastEnding) break
}
return if (laterEndings.isNotEmpty()) laterEndings.any { it > closed.pass } else closed.pass < 2
```

A grid line of `|1 C ` + `:|1 C ` × n + `:|` is one long run of endings, so each of the up to `MAX_BARS * 4` (16,384)
steps the player takes scans to the run's end: O(n · min(n, 16,384)). Probe at `2aed926c9` (desktop, after warm-up):
n = 4,000 takes 74 ms, 16,000 takes 343 ms, 64,000 (about 384 KB) takes 1.04 s, against 8 to 22 ms for a plain grid
of as many bars. `ChordProGrids` builds every grid's playback when a song opens, so a pasted or synced file of that
shape stalls the song view; no real chart comes near it, hence low.

## Fix

After `markEndings(bars)` in `flatBarsOf` (or once at the start of `play`), compute in one backward pass the largest
ending of the run that starts at each position:

```kotlin
// largestEndingFrom[i]: the largest `ending` among bars[i], bars[i + 1], … up to the first bar with none, or
// the first last ending (included); 0 where bars[i] has no ending.
val largestEndingFrom = IntArray(bars.size + 1)
for (index in bars.indices.reversed()) {
    val ending = bars[index].ending ?: continue  // stays 0
    largestEndingFrom[index] = if (bars[index].isLastEnding) ending else maxOf(ending, largestEndingFrom[index + 1])
}
```

Then `isRepeatedAgain` becomes: the count check as now; else
`largestEndingFrom[position + 1].let { if (it > 0) it > closed.pass else closed.pass < 2 }`. Volta numbers are at
least 1 (`a volta numbered zero or past reading plays as no volta`), so 0 safely means "no ending follows". Hold the
array in `Player` (pass it to `play`, or make it a field built from `bars`), so `Player` keeps its one entry point.

## Tests

In `ChordProGridPlaybackTest`, with `assertTakesTimeInProportion` from `chordpro/TimeInProportion.kt`:

- `a long run of closing voltas is played in time proportional to its length`
  (`inputOf = { n -> gridTokens("|1 C " + ":|1 C ".repeat(n) + ":|") }`, `read = { ChordProGridPlayback.barsOf(it) }`,
  `wholeSize` large enough that the quadratic version fails, e.g. 16,000).

The existing volta tests (`voltas play their ending on its pass`, nested voltas, a volta continued on the next line)
must pass unchanged: they pin that the answer is the same.
