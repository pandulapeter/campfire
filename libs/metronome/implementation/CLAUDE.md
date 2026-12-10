<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :libs:metronome:implementation

`MetronomeImpl` only builds a `MetronomeEngine` with the real scope and dispatcher, so the state machine is testable on
virtual time.

## Timing

- **Every click is placed by sample position, never a timer.** Each tick's frame is the timing's start frame plus
  `ticks × sampleRate × 60 / (bpm × clicksPerBeat)` in one integer division — never more than a frame off; summing
  rounded intervals drifts.
- A pattern change applies from the next tick (sound) and next beat (placement), so a subdivided beat is never split
  into two lengths; a `fromNextBar` change waits for the bar to end and starts at beat one of bar zero, and later
  changes queue behind it. `Playing.pattern` is always what reaches the ear (the engine keeps every unheard change).
- `ClickSynthesizer` uses a seeded `Random` (same on every platform); its golden test checksums the 16-bit samples,
  never floats (they differ by an ulp between JVM interpreter and JIT). `ClickMixer` must give the same result however
  the stream is chunked.
- **Every click is loudest within its first 3 ms** (tested), so a sound's attack never moves the beat it is heard on:
  the cowbell's strike (the backing drums' analog recipe: band-passed square waves) rides over its ring for that reason.
- `AudioClock` and `PlaybackGapTracker` are common and tested; platform outputs only call them.

## Phrases

- `PluckSynthesizer` is the plucked string (Karplus–Strong, seeded noise, an all-pass tuning it to a fraction of a
  sample), its sound a `PluckVoice` of numbers: guitar, ukulele, mandolin, banjo, bass, and pizzicato are sets of them
  in its companion (the bass's own low-pass in the loop, its delay taken out of the period, is what keeps it from
  sounding like a guitar played low), plus a course's second string (a hit's `partners`: later, detuned, quieter) and
  body modes struck with each hit (a guitar's air and top, the banjo's head, the violin's knock).
- **A hit's strings are struck in its order, a few milliseconds apart** (`PluckVoice.strumSeconds`): the first on the
  hit's frame, so a strum is heard as one and a downstroke differs from an upstroke; bass and pizzicato pluck together.
- **The bass is heard through an amp** (`PluckAmp`): a compressor (4:1 over a low threshold, started as if the pluck had
  reached it), a soft clip driven no further than it bends, and a speaker's low-pass. The compressor is why a note held
  for a bar is still there at its end (a low E loses 2 dB over two seconds, 29 without it), the clip regenerates the
  harmonics a small speaker needs from whatever still rings, and the speaker, with a dark, slow pluck, is why the note
  starts round: the compressor brings a pluck's noise up with the note, and a clip that flattens makes it a click
  (tested: no jump between two samples). It runs once over the rendered hit, and **the hit's release comes after it**,
  so a hit damped as it is mixed is the hit rendered for its duration (tested).
- `FmSynthesizer` is the electric piano (`FmVoice`: two carrier and modulator pairs, decaying indices),
  `ToneSynthesizer` the held tone, its harmonics the tuner's reference tone's on purpose, `OrganSynthesizer` the drawbar
  organ (its drawbars one wavetable, a percussion harmonic, a vibrato that restarts with every hit), and
  `MalletSynthesizer` the vibraphone and the marimba (`MalletVoice`: modal, the note and its overtones at four and ten
  times it, each a sine dying at its own rate; the vibraphone's tremolo restarts with every hit). Their numbers are
  reasoned, not yet judged by ear. `InstrumentSynthesizer` maps an `InstrumentVoice` to one. Sines come from
  `SineTable`, `sin` being too slow per frame. Every voice has a golden checksum test like the clicks', a peak test on
  its largest hit, and a pitch test; a low string keeps the upper partials a phone speaker plays (tested). A 2.5 s hit renders in about 1–3 ms on the desktop.
  `PadSynthesizer` (PolyBLEP saws, a biquad low-pass) and `DrumSynthesizer` (General MIDI keys; each drum scaled to a
  peak of its own) are the backing's voices. A drum's seed is its place among the drums, so a new one goes last; each
  drum has a golden checksum of its own (`DrumSynthesizerTest`).
- A phrase is a layer of whichever session is open: mixed into a playing click's stream, else in one opened as a
  preview's (preview focus) and held 1.5 s after it is heard ending. Its hits are rendered whole on the engine's thread
  and handed to the stream, which reports each back (`HitEvent`) for the beats' release loop to release when heard.
- **`phrase` stops as the last hit is heard, not when it has rung out**: the engine keeps it sounding
  (`isPhraseSounding`) until its end is heard, which is what holds the output (and a stopped click's session) open and
  what `stopPhrase` still fades.
- **A phrase's stop fades** (`ClickMixer.FADE_SECONDS`, 20 ms) from the next frame rendered; what is already queued
  plays out, so nothing is cut. The click's `stop` under a phrase only ends the clicks and leaves the output to the
  phrase; a click's `start` takes the output from it (no sheet that plays one lets the click be started).

## Accompaniment

- The pattern's accompaniment is rendered by the engine's one `AccompanimentRenderer`, kept across sessions, on the
  engine's thread into an `AccompanimentLoop` of beats (an update a stop overtook renders nothing). A start's first loop
  renders at once; an update's sounds render one at a time (`loopOfInSteps`), yielding between them and handing the
  event loop a turn every 8 ms slice (the web's `yield()` does not), the playing loop playing on until the new one is
  whole; a newer update or a stop abandons a render, keeping what it rendered. **Rendering never depends on the tempo**: a sound is keyed by voice, notes, partners, and
  reference pitch only; a hit's level is a gain and its duration a damping applied as it is mixed (from `frame +
  duration` over the voice's release, the synthesizers' own values; on the web a gain ramp). A damped voice is rendered
  for the longest duration the loop asks of its key, rounded up to a whole second and capped at the voice's ring (16 s
  held), so a tempo step rarely renders; drums ignore durations, never damped (a drum has no release, so its step's end
  would cut it and its room mid-waveform, a pop on every hit; tested). A sound stays cached while its key is in the current
  loop, a muted track's too, and for a minute after the output closes (a backing played again renders nothing); phrases still render whole, durations included.
  **Rendered sounds are stored in 16 bits** (`RenderedSound`, scaled by `Short.MAX_VALUE`, read back as each is mixed),
  what the web always played: a 200-bar song of 16 chords over five voices holds about 49 MB, 98 MB during a
  transposition (floats held twice that). No rendered sound reaches full scale, so nothing is clipped. The sequencer hands a
  beat's hits out with the beat's own click, in that beat's tempo, so clicks and hits never disagree; a loop comes and
  goes with the timing (next beat, or the bar line), except that one taken away from the next beat fades at once (unless
  a change from the next bar waits, which it waits with, as the clicks' switch does).
- **The loop's place is latched in the sequencer** (a loop bar and the count-in bars left, moved on at each bar line),
  never derived from the bar count: an update from the next beat bringing a loop while one plays keeps it (wrapped into
  the new `bars`) and ignores the new `countInBars` and `startBar`; only a start, a loop arriving where none played, and
  a change from the next bar start it at its `startBar` (bar zero unless named) after the count-in: a song played from
  a later section starts there, or jumps there at the next bar line.
- **A loop played once** (`Accompaniment.isPlayedOnce`) ends in the sequencer at the bar line after its last bar (no
  hit or loop bar after it, whole bars on, the clicks going on; an update from the next beat keeps it ended, one from the
  next bar plays it again), its tick marked (`endsPlayedOnce`); an update from the next beat leaving it fewer bars than
  the bar heard (a song edited shorter) ends it at that beat, never wrapping. The engine acts when that tick is heard, as a stop made
  then: clicks that sound play on and the loop goes from the next beat (faded as a backing taken away), else `stop`'s
  path (a fade of everything from the next frame rendered, a queue's depth after the bar line, so the last hits ring
  as long as under a press); no beat is released after it. Platform outputs have no part in it. A change from the next
  bar wins over the end: one applied at that bar line unmarks it, and one made after it was rendered (a press a queue's
  depth before the end) leaves the engine playing on, the loop coming in again at the bar line after.
- **The tempo and meter map** (`Accompaniment.spans`, normalized by the renderer: within the loop, the pattern's timing
  at bar zero where no span starts there) is the loop's (`AccompanimentLoop.spanAt`, its beats indexed by each bar's
  start, `barStartsOf`). While a loop plays the sequencer times the bar by its span (beats, tempo, accents: the
  pattern's where the signature is the pattern's, else the signature's defaults), the count-in by the start bar's,
  the bars after a loop played once by its last; each switch restarts the timing from the frame the old one gave the
  bar line, as a change from the next beat does. An update from the next beat that keeps the place re-reads the span
  there, passing a bar line where the new meter is shorter than the beat reached.
- **A short bar** (`Accompaniment.shortBars`, a chart's two-beat bar in 4/4) ends after its beats, and the click's bar
  line with it (beat one accented again), so clicks and loop never part; a count-in's bars are whole. Its hits are
  placed from its bar's start in the loop's whole-bar ticks; one past its beats is never heard.
- **The reverb is per hit** (Freeverb): it is linear and time-invariant, so a hit rendered with its own tail is the
  shared reverb on the mix (tested), costs nothing per frame played, and needs no mixing on the web. A drum's is in its
  sound (`Reverb.withTail`); a damped voice's is a sound of its own (`Reverb.tailOf`), never cut by the damping but
  brought down from halfway through the release by `Reverb.dampingCurve` (the room's 50 dB over 1.5 s less what the
  voice's ring already loses), within 6 dB in envelope of the hit rendered for its duration (tested). Each voice's send
  is `InstrumentSynthesizer.reverbSendOf`; phrases play dry.
- The accompaniment is a layer of the mixer apart from the phrase's: each fades on its own, from a frame that may be in
  the future (a bar line), and a closed hi-hat cuts an open one struck before it (5 ms): the renderer makes the open hat
  of a drum hit a sound of its own, at its share of the hit's peak, so the cut leaves the rest.

## Engine

- Every call runs on one confined coroutine (`limitedParallelism(1)`), so UI, platform callbacks, and media buttons
  apply in order without a lock; each start is a session whose late callbacks are ignored.
- **Updates are coalesced**: `ClickStream.update` only queues the change, and one render job at a time on the engine's
  thread renders the latest one's accompaniment (a held tempo button renders once), keeping the latest change from the
  next bar's id among those it replaced; the engine's other calls (a stop, the beats' release) run between its sounds.
- **`beats` are released when heard**: polled from `heardFrame()` (playback position including reported latency) every
  5 ms only within 50 ms of the next tick, otherwise once a chunk. Only Android's position moves continuously, so a wait
  computed to the frame could end just short.
- `AudioOutputStart.Unavailable` (no device, refused `AudioContext`) swaps in `SilentAudioOutput` clocked by
  `TimeSource.Monotonic`, so the UI has one beat source. `Refused` (audio taken by a call) ends in `Stopped(reason)`.
- A preview sounds only while stopped (a preview mixed into a playing click would be a doubled beat), holding the output
  open 1.5 s after the last tap, with preview focus (Android transient duck, iOS playback mixed with others), not playback's.
- A loop that cannot be rendered ends the session with `OUTPUT_FAILED`; outputs render before taking focus (iOS right
  after activating its session, whose rate it needs, the web after opening its context), and release what they took
  when it throws.
- The mix passes a soft knee above 0.8 (`SoftClip`; the web a `WaveShaperNode` of the same curve after the master
  gain), never a hard clip: a dense backing's accented beats would crackle. Fades are before it, so a fade's bound is
  through the curve (`MetronomeStopTest`).

### No stop is a pop

- **An output is never stopped, flushed, paused, or suspended mid-waveform**: a step from a sounding sample to silence
  is heard as a pop, worst under a pad and its room. Every session ends through `closeOutput`: the stream ends its
  clicks and loop and fades everything (`ClickMixer.fadeOutAll`; on the web the session's master gain node) over
  `FADE_SECONDS` from the next frame, reports the frame it is silent from, and the output is stopped once that frame is
  heard (or after 1 s where its position stops moving: a stalled or interrupted device). The stop is heard a queue's
  depth late, and that queue may still hold a click; no beat is released after it.
- That covers every stop: `stop` (the button, the backing's last layer, a screen left, the media session or
  notification, the app being left, a Features switch, a silent click in the background), the hold after a phrase or a
  preview, a preview session taken by a start, and a loss of focus, route, or session. Only `OUTPUT_FAILED` cuts at
  once, nothing being left to play a fade on; and a process that ends (a desktop quit) is not waited for.
- **The session ends at once, the output a moment later**: a start meanwhile shows as playing and opens the output once
  it is free, with the pattern it has been updated to since; a phrase waits likewise, a preview is dropped. Tested on
  rendered samples (`MetronomeStopTest`): after each kind of stop the sound stays under its ramp, steps no more than the
  music's own plus the ramp's slope, then is silent before the output closes.

## Outputs

~20 ms chunks, ~100 ms queued (the slack a locked phone, a busy desktop, or a Kotlin/Native GC needs; latency is only
heard at start and stop); a stop flushes only once its fade has been heard.

- **Android**: `AudioTrack` at the native rate, default performance mode (low latency buys nothing audible and
  underruns with the screen off). Owns audio focus (refusal = `Refused`, any loss stops) and
  `ACTION_AUDIO_BECOMING_NOISY`, so calls and pulled headphones stop it with or without the service. `heardFrame` from
  `getTimestamp`, extrapolated when one is missed — never the playback head, which runs ahead by the whole latency; only
  a track with no timestamp for 1.5 s is clocked by its head.
- **iOS**: `AVAudioEngine` + `AVAudioPlayerNode` fed from a Kotlin `NSThread`; the completion handler only signals a
  semaphore. Never an `AVAudioSourceNode` (Kotlin/Native on the real-time thread). The player starts once five buffers
  are queued, in `start`, never from the feed thread (`play()` on a stopped engine throws). `heardFrame` excludes frames
  played with nothing queued. Owns the session (playback category, so the silent switch does not mute; deactivated with
  `notifyOthersOnDeactivation`) and stops on interruption, `OldDeviceUnavailable`, engine configuration change, or media
  services reset.
- **Desktop**: `SourceDataLine` from a max-priority daemon thread. No focus, no media keys.
- **Web**: every sound plays through the session's master gain node, which a stop ramps to zero before the sources
  are stopped and the context suspended. A phrase's hits are copied into buffers of their own and scheduled 50 ms
  ahead, each through a gain node a fade ramps on the context's clock. An accompaniment's sounds are copied once (as 16-bit text, 32 K samples a call) as its loop arrives (the first before
  the session's clock starts, which is when the first beats are scheduled, 50 ms ahead of that moment, so that a long
  first frame after the start loses no click; every later one before the clock is read for that pull), freed once neither the playing
  loop nor one coming in uses them, and scheduled as a beat is (up to a beat past the 100 ms); a hit's damping, the cut
  hi-hat, and the backing's fade are ramps there too, each from the level the others left. A click or a drum hit more
  than 5 ms past (a stalled tab) is dropped, never played late in a burst; a held sound starts where it would be by now,
  faded in over 5 ms to its damping's level (`LateStart`). Tested in headless Chrome
  (`wasmJsBrowserTest`): the ramps rendered on an `OfflineAudioContext`, the scheduling on a real one, which
  `gradle/karma.config.d/audio.js` launches Chrome without its autoplay policy for; the tests share one page, so each
  puts back what it set of `window.__campfireMetronome`.
  Clicks within the next 100 ms scheduled on the `AudioContext` clock, woken every 25 ms by `metronome-timer.js` in
  `:app:web` (worker timers are not throttled in hidden tabs). A capture-phase listener resumes (or creates) the context
  on every press and key, before Compose sees it, installed only while `Metronome.setStartable` says a screen can start
  a click, so the rest of the app never opens audio. A start always resumes, since the previous stop's suspend may be in
  flight. An idle context is suspended 3 s after the last gesture. A context that stops running after it ran (an
  interruption) stops the click as `AUDIO_INTERRUPTED`; it never resumes by itself. Having run is the session's own
  `resume()` resolving, never its state read as running, which may still be the previous session's before its stop's
  suspend lands.

## The click as the app plays it

- **Playback is media**: Android `mediaPlayback` foreground service (`app/android`); iOS `audio` background mode, Now
  Playing, and remote commands (`app/ios`); web, a best-effort media session (`:presentation`'s `wasmJsMain`); desktop
  nothing. A click that stopped on its own says why.
- **A click outlives the app going to the background, not the app being left**: locked screen or another app in front
  keeps it (a phone on a music stand); swiped away, backed out of (Android), or quit (desktop) stops it.
