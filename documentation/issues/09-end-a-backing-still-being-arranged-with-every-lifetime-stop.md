<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# End a backing still being arranged with every stop of the sound's lifetime, and survive an arranging failure

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all (the crash: Android)
**Files:** `presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingPlayer.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/metronome/MetronomeController.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/metronome/SoundLifetime.kt`,
`presentation/shell/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/CampfireViewModel.kt`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingPlayerTest.kt`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/metronome/SoundLifetimeTest.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/metronome/CLAUDE.md`
**Challenged:** amended — the guard catches `Throwable` (rethrowing `CancellationException`), not `Exception`: the
likeliest failure of a pathological text is a `StackOverflowError` on the JVM (the reason `BackingStyleLines` walks by
hand), an `Error`, which would crash Android on every Play of the persisted draft as before.

## Problem

`BackingPlayer.start` sets `_isPlaying` and queues a request, arranged on `arrangingDispatcher` (`Dispatchers.Default`).
The lifetime stops (`SoundLifetime.onBackStackChanged` / `onBeforeDialogChange`, `MetronomeController.stopMetronome`,
`startSongClickRule`) only call `metronome.stop()`: a no-op on a stopped engine, whose `playback` (an unchanged
`Stopped(null)`) emits nothing, and `startFollowingEngine` ends the backing only `if (… && isOnEngine)`. When the
arranging ends, `apply` starts the count-in and the backing over whatever screen is shown now, with no way to stop it.

Proven at `2aed926c9` with a probe: `StandardTestDispatcher(testScheduler)` as `arrangingDispatcher`,
`player.start(draft)`, `metronome.stop()`, then `runCurrent()`: `metronome.starts.size == 1`, the engine `Playing` with
the accompaniment, `isPlaying` still true. (`TestScope.advanceUntilIdle()` does not run `backgroundScope` work: use
`runCurrent()`.) Every `BackingPlayerTest` uses `UnconfinedTestDispatcher`, so nothing is ever in flight there.

Also, `startArranging` has no guard:

```kotlin
val arranged = withContext(arrangingDispatcher) { backingLoopOf(request.source, storedShapes, referencePitch()) }
```

An exception in parsing or arranging is uncaught in the view model's scope: an Android crash (the draft is persisted,
so every later Play crashes again), and elsewhere the collector dies, so no backing ever plays again in that session.

## Fix

1. `BackingPlayer.cancelPendingStart()`: `if (_isPlaying.value && !isOnEngine) end()` (logged "Backing stopped before
   it started"). `end()` sets `requests.value = null`, which cancels the `collectLatest` block, and `apply` already
   returns while `!_isPlaying.value`. A backing on the engine needs nothing: it ends with the engine's stop.
2. One stop for every lifetime rule, `MetronomeController.stopSound()`: `backingPlayer.cancelPendingStart()` then
   `metronome.stop()`. `stopMetronome()` (the web notifier's) and `startSongClickRule` call it. `SoundLifetime` takes
   `stopSound: () -> Unit` in place of `metronome`, `CampfireViewModel` passing `{ metronomeController.stopSound() }`
   (the controller is built after `soundLifetime`, so a lambda). `AppExitController` and `stopClickThatIsNotHeard`
   stop only a playing engine or end the process: left as they are.
3. In `startArranging`, around the arranging:

```kotlin
val arranged = try {
    withContext(arrangingDispatcher) { arrange(request.source, storedShapes, referencePitch()) }
} catch (exception: CancellationException) {
    throw exception
} catch (exception: Throwable) {
    println("Backing could not be arranged: ${exception::class.simpleName}")
    null
}
```

`apply(null)` then ends it as a text with no grid does. `Throwable`, not `Exception`: a stack overflow in the
parser or the arranger is an `Error` on the JVM, and the draft is persisted, so it would crash every later Play. (On the
web a stack overflow traps and cannot be caught; nothing to do there.) Every stop path was traced: the back stack, the
export and tuner dialogs, and the song's toolbar metronome or Features switches (whose screen leaves the back stack)
all reach `stopSound`; the view model's clearing cancels the arranging with its scope; the silent-click stop and the
media session's Stop act on a playing engine only, and a backing still being arranged has nothing to stop yet. To make this testable, `BackingPlayer` takes the arranging as a
constructor parameter, `arrange: suspend (BackingSource, Map<String, String>, Int) -> BackingLoop?`, which
`MetronomeController` and `BackingPlayerTest.player()` pass as `::backingLoopOf` (no default: it is not a Koin
definition, but the code-style rule is kept anyway).

`ui/metronome/CLAUDE.md`, "The click belongs to the screen it is played from": add that each rule stops through
`MetronomeController.stopSound`, which also ends a backing still being arranged.

## Tests

`BackingPlayerTest`, each with `StandardTestDispatcher(testScheduler)` as the arranging dispatcher (a `player()`
parameter) and `runCurrent()`:

- `a backing still being arranged when its screen is left never starts`: `start`, `cancelPendingStart()`,
  `runCurrent()`; no start, `isPlaying` false.
- `a backing that cannot be arranged ends and the next one still plays`: `arrange` throwing once, then
  `::backingLoopOf`; the first start ends with no start and `isPlaying` false, the second starts the engine.

`SoundLifetimeTest`: count `stopSound` calls where it counted `metronome.stops`.
