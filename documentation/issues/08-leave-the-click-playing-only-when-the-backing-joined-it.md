<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Leave the click playing on a backing's stop only where the backing joined a click that was already playing

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingPlayer.kt`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingPlayerTest.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/metronome/CLAUDE.md`,
`documentation/plans/backing-track.md` (step 9, a note)
**Challenged:** amended — the fix is right for the Backing screen, where no click is ever joined (leaving the
Metronome tab stops one), so it always stops the engine there; but in a song (step 9) it makes the same dock click
behave two ways by the order it was pressed in. That case is handed to step 9 as an owner decision.

## Problem

`BackingPlayer.stop()` keeps the engine running whenever the clicks sound under the backing:

```kotlin
when {
    loop == null -> Unit
    isClickSounding -> metronome.update(clickPattern(), fromNextBar = false)
    else -> metronome.stop()
}
```

On the Backing screen: Play (from silence, so the clicks are silent), then the click toggle on, then Stop. The click
plays on at the Metronome tab's tempo (`clickPattern()` is the `Standalone` context there), while the screen shows Play
and disables its click toggle (`isClickToggleEnabled = loop != null` in `BackingScreen.kt`), and M does nothing there
(finding 11). Nothing on screen stops it; Play again joins it, and Stop leaves it again. Only leaving the screen ends
it.

The rule "stopping the backing under sounding clicks takes the loop away" is right only for a click the backing joined
(a song's click already playing when its backing started, `isJoiningClick` in `apply`). A click the user sounded
under a backing started from silence is the backing's own layer and should go with it.

## Fix

In `BackingPlayer`, remember whether the loop on the engine joined a playing click:

- a `private var hasJoinedClick = false`, set in `apply` to `isJoiningClick` where a loop first goes on the engine (the
  branch after `if (isOnEngine) { … return }`), and reset in `end()`;
- `stop()`: `isClickSounding && hasJoinedClick -> metronome.update(clickPattern(), fromNextBar = false)`, every other
  case with a loop on the engine `metronome.stop()`.

A joined click silenced with `toggleClick` and then stopped still stops the engine, as today. Update the KDoc of
`stop()` ("the engine with it, unless it joined a click that sounds, which plays on").

`ui/metronome/CLAUDE.md`, "The backing", second bullet: replace "stopping the backing under sounding clicks takes the
loop away from the next beat, under silent ones stops the engine" with "stopping a backing that joined a playing click
takes the loop away from the next beat while those clicks sound; any other stop of the backing stops the engine".

## In a song (step 9)

The dock's tempo chip is the song's click whatever the backing does: under a backing `toggleMetronome` sounds or
silences the clicks (`toggleClick`), and the chip stays to stop them once the backing ends. With this fix, a song's
click started before the backing plays on at the backing's Stop, while the same click turned on from the same chip
after the backing started stops with it. Add to step 9's "To settle in this step" in `backing-track.md`: **Stop of a
song's backing under sounding clicks**: (recommended) the clicks play on whichever came first, since the dock offers
their own stop and the grid's tempo is the song's, so `stop()` keeps the engine where the screen has a click of its own
(`clickPattern()` is a song's) and `hasJoinedClick` only decides it on the Backing screen; or stop both, which the joined
case then needs too. Nothing of it is built here.

## Tests

In `BackingPlayerTest` (the existing `stopping the backing under a playing click takes the backing away and the click
plays on` stays as it is: that click was joined):

- `stopping a backing started from silence stops the engine even with its clicks sounding`:
  `player.start(draft("C . . ."))`, `player.toggleClick()`, `player.stop()`; assert `metronome.stops == 1`,
  no update after the toggle's carries a pattern without an accompaniment, and `player.isPlaying.value` is false.
