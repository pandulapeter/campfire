<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Stop a backing left on the engine by a view model before this one, which the new player cannot adopt

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** Android
**Files:** `presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingPlayer.kt`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingPlayerTest.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/metronome/CLAUDE.md`

**Decided (default taken, not asked):** the backing is stopped, never adopted.

## Problem

The engine is a singleton that outlives the view model; `ui/metronome/CLAUDE.md` keeps a click playing through an
Android activity destroyed without finishing ("Don't keep activities", or the system reclaiming it while the media
service keeps the process), and says "a rebuilt view model does not stop a playing click". A backing plays on too, but
the new `BackingPlayer` starts empty (`_isPlaying`, `_loop` false / null) while the engine carries the old loop:

- the Backing screen shows Play while the backing sounds, and its click toggle is disabled;
- Play then sees `metronome.playback.value is MetronomePlayback.Playing`, so it "joins the click": the new loop comes
  in from the next bar with `isClickSounding = true`, and clicks the user never asked for start sounding;
- the first change `MetronomeController.startFollowingPattern` applies (`backingPlayer.playedPattern(pattern)`, which
  is `pattern` while `_loop` is null) replaces the pattern with one without an accompaniment: the backing vanishes
  mid-bar, the player none the wiser.

Traced by reading at `2aed926c9`, not reproduced on a device.

## Fix

**Decision** (the owner's):

1. **Recommended: stop it.** In `BackingPlayer`'s `init`, before the collectors start: where
   `metronome.playback.value` is `MetronomePlayback.Playing` and its `pendingPattern ?: pattern` carries an
   `accompaniment`, call `metronome.stop()` (it fades, never pops) and log "Backing stopped: left by an earlier view
   model". A backing cannot be adopted: its source text, its track mix, and its style's instruments are gone with the
   old player. A plain click is left alone, as today.
2. Adopt it: rebuild `_loop` from the engine's pattern. Rejected: `BackingLoop.styleKind` and `instruments` are not
   in the pattern, so the mixer (`mixedBy`) could not be applied again, and a song's backing (step 9) cannot tell which
   song it came from.

`ui/metronome/CLAUDE.md`, "What a click plays for", second bullet: "a rebuilt view model does not stop a playing
click" becomes "a rebuilt view model does not stop a playing click, but stops a backing, which it cannot take over".

## Tests

`BackingPlayerTest`:

- `a player built while the engine plays another player’s backing stops the engine`: `player().start(draft("C . . ."))`
  with the shared `RecordingMetronome`, then build a second `player()`; assert `metronome.stops == 1` and the playback
  `Stopped`.
- `a player built while a plain click plays leaves it playing`: `metronome.start(click)`, build `player()`; assert
  `metronome.stops == 0`.

Check the existing tests that build two players over one metronome
(`a backing from silence counts in as many bars as the device asks for and none where it says off` stops it between
them, so it is unaffected).
