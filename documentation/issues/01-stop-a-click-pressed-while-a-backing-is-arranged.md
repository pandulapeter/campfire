<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Stop a playing click when it is pressed while a backing is still being arranged

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingPlayer.kt`,
`…/ui/metronome/ClickDecisions.kt`, `…/ui/metronome/MetronomeController.kt` (KDoc only), `…/ui/metronome/CLAUDE.md`, and
`presentation/music/src/commonTest/…/ui/backing/BackingPlayerTest.kt`

**Challenged:** amended — the choice moves into `BackingPlayer.toggleClick`, a press whose backing is gone by the time it is
decided never starts a click, and the ways to reach the bug are corrected (the dock's button is not one).

## Problem

On a song's page with its click playing, the user presses the backing's play, then stops the click with M or the tempo
sheet's button before the loop is arranged. The click plays on, and the backing comes in with the clicks sounding. Before
`fd35dad1b4` the same press stopped the click. The window is as long as arranging takes. (The dock's own button is the
backing's stop from the press on, `rememberDockBackingStop`. The Backing screen's toggle calls `BackingPlayer.toggleClick`
directly, but no plain click ever plays there; the song editor sounds none.)

`MetronomeController.toggleMetronome`:

```kotlin
// A backing still being arranged is one too: a click started under it would be counted in over by it.
if (backingPlayer.isPlaying.value) backingPlayer.toggleClick() else clickDecisions.toggle { currentMetronomePattern(metronomeContext) }
```

`isPlaying` is true from `start`, before the engine carries anything. `toggleClick()` then flips `_isClickSounding` from
false to true and returns, `_loop` being null; `apply()` sounds the clicks whatever was chosen, as it joins a playing
click: `isClickHeard && (isJoiningClick || _isClickSounding.value)`.

With no click playing the press is right as it is and must stay: it chooses whether the clicks sound under the backing
that is coming.

## Fix

Choose in `BackingPlayer.toggleClick`, by what the engine plays once it has settled, so that every caller is covered and
`toggleMetronome`'s line stays as it is. `ClickDecisions` gets the launch `toggle` already makes as a function of its own,
`toggle` built on it, so that `cancelToggles` reaches this press too:

```kotlin
/** Makes [choose] a decision of a press, dropped by [cancelToggles] while it waits. */
fun press(choose: (MetronomePlayback) -> Unit) {
    toggles.launch { decide(choose) }
}
```

In `BackingPlayer`, today's body after its first line becomes a private `toggleClickLayer()`:

```kotlin
fun toggleClick() {
    if (_isPlaying.value && !isClickHeard) return
    if (!_isPlaying.value || isOnEngine) return toggleClickLayer()
    clickDecisions.press { playback ->
        when {
            isOnEngine -> toggleClickLayer()
            playback is MetronomePlayback.Playing -> metronome.stop()
            _isPlaying.value -> toggleClickLayer()
        }
    }
}
```

- On the engine, or with no backing, the press stays immediate, as now.
- The press and `apply` share the one mutex. Press first: the click stops, `apply` then reads a settled `Stopped` and
  starts from silence, its clicks silent, with the count-in the device asks for. `apply` first: the loop has joined the
  click, and the press silences the clicks under it.
- A second quick press finds the engine silent and chooses the clicks for the backing that is coming.
- The backing stopped while the press waits: a playing click is stopped, as asked; with the engine silent nothing happens.
  It must not fall back to `ClickDecisions.toggle`, which would start a click just after the user pressed the backing's Stop.
- Nothing in the decision suspends or decides again, so the mutex is never taken twice.

Say it in the KDoc of `toggleClick`, `toggles`, `cancelToggles`, and `toggleMetronome` ("Under a backing it only sounds or
silences the clicks"), and in `ui/metronome/CLAUDE.md`'s "Under a backing, one still being arranged included,
`toggleMetronome` only sounds or silences the clicks": a click playing while the backing is arranged is stopped instead.

## Tests

In `BackingPlayerTest`, over `RecordingMetronome` with `arrangingDispatcher = StandardTestDispatcher(testScheduler)`:

- `metronome.start(click)`, `player.start(…)`, `player.toggleClick()`, `runCurrent()`, with `backingCountInBars = 2` (the
  default is none, which would prove nothing): one stop, no update, and a second start with its clicks silent and two bars
  counted in; `hasJoinedClick` false. Fails today: the backing joins by an update and nothing stops.
- The same with two presses: the clicks sound under the backing started from silence.
- The press, then `player.stop()` before the press is decided, with no click playing: nothing is started, and
  `isClickSounding` is false. The press has to wait for this, so run it in a plain `runTest` (standard dispatcher), where
  launched work waits for `runCurrent()`, not under `UnconfinedTestDispatcher`.
- In the same plain `runTest`, with a click playing: the press, then `cancelToggles()` and `cancelPendingStart()` as
  `stopSound` calls them: the press makes no stop of its own. `player()` needs a `clickDecisions` parameter for it.

`the click chosen while the start is being arranged sounds from the start` and `the click silenced while the start is being
arranged…` pin the silent case and must pass unchanged.

Independent of plan 02, in either order; both add to `BackingPlayerTest`.
