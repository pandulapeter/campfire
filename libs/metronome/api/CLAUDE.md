<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :libs:metronome:api

The contract of the click: depends on nothing but coroutines, so no data or domain type leaks in and the engine reads
no settings of its own.

- `Metronome`: **every call returns at once and never throws**; a start that cannot happen ends in `Stopped(reason)`.
  `pause` is a stop that leaves `Stopped(PAUSED_REMOTELY)`: the media session's Pause, never a caller's own stop.
  Its `HeldPause` is only a caller's word of where it stands (`pauseState`: nothing, a backing that keeps a pause, a
  pause held, its resume) and the session's presses to it (`sessionRequests`): the engine keeps no stopped session, and
  a press nobody hears does nothing. `mediaSessionStateOf` is what a media session shows for both, waiting on the
  holder rather than a timer; every shell follows it through `mediaSessionStates`, never a `combine` of its own: a new
  `Playing` arrives with every change of the mix, and only a changed state (or an end, every time) may draw the session.
  `beats` emits when a click is *heard*, not scheduled. `update` applies timing from the next beat (or, with
  `fromNextBar`, after the current bar as beat one of a new count) and sound, volume, and accents from the next click.
  `setStartable` matters only to the web output, which needs a user gesture for audio.
- The engine has no notion of what a click is played for: the screen holding the controls starts and stops it.
- `MetronomePattern`: volume 0 keeps the click running silently for the visual beat; `isClickSounding` is the backing's
  own switch for the clicks (off: they still count, and a count-in still sounds). `canSound` / `canBeFelt` let the
  app stop a click it can no longer sound or vibrate; `canSound` counts an accompaniment, so a backing with its clicks
  off is never taken for silence, but only clicks are felt: `canBeFelt` and each beat's `isClickSounding` are false
  for clicks switched off (a count-in's beats sound, and are felt, even then).
- **An accompaniment** is the pattern's, not a call of its own: `AccompanimentHit`s (an `InstrumentHit` at a tick,
  `Accompaniment.TICKS_PER_BEAT` a click, wrapped into the loop) in `AccompanimentTrack`s (a level each), looped over
  `bars`, moved on at the click's bar lines, so it comes in with an update from the next bar, at its `startBar` (bar
  zero unless named, wrapping to bar zero after the last), and an update from the next beat keeps its place (bar and
  count-in left, whatever the new `countInBars` and `startBar`). Its count-in (`countInBars`) is the
  engine's, since only the running clock can sound the clicks for exactly one bar (the signature's default accents, beats
  only, full volume where the click's is zero); the caller asks for one where nothing
  counted the player in. `beats` carry the loop's bar. No chord, grid, or style reaches it, and a hit's duration is in
  milliseconds, set by the caller for the tempo. One `isPlayedOnce` (a song) ends at the bar line after its last bar
  instead, as a stop then would: clicks that sound play on without it, else the click stops; `accompanimentEnds` counts
  the end before `playback` or `beats` show it, so a caller tells it from a stop.
- **Its tempo and meter map** (`spans`: each `AccompanimentSpan`'s first bar, signature, and bpm) times the clicks while
  it plays, switched at a span's bar line; a bar no span covers plays the pattern's own, so a loop of one tempo is a
  map of one span or none. Ticks count each bar's own beats. The count-in counts in the span of the bar it leads to,
  and each `MetronomeBeat` carries its bar's `timeSignature` and `bpm`, which a playhead follows.
- **A phrase** (`play`) is hits played once beside the click: an `InstrumentHit` (MIDI notes struck together, how long
  they ring, a level, a voice) says nothing of when, so the one-shot `PhraseHit` places it in milliseconds and a looped
  accompaniment places the same type by tick. No chord, scale, or style reaches the engine. `phrase` reports a hit
  as heard, as `beats` does a click, its cue lead early, so a highlight that travels arrives as its note sounds.
- Enum `id`s are stored settings; never change them. `TimeSignature` is written and parsed as `"7/8"`.
- **The tempo counts the clicks of the bar**: 6/8 at 120 is six clicks a bar at 120 a minute; the unit only decides the
  default accents (one, and every group of three in a compound meter, `isCompound`, which the tempo marking reads too).
