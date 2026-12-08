# Measure what each draft edit costs to arrange, then arrange again only what the edit changed and let a newer edit cancel an older one

**Kind:** performance  ·  **Severity:** low (medium on the web if the measurement says so)  ·  **Platforms:** web
above all (arranging runs on its main thread), all
**Files:**
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingLoop.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingArranger.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingPlayer.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/CLAUDE.md` ("The source and the mix"),
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingLoopTest.kt`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingPlayerTest.kt`
**Challenged:** sound

**Runs after plans 01 and 02**, which change what is arranged (plan 01 alone takes a multi-section loop from up to 8×
the chart to the chart, which may settle this plan).

## Problem

Every draft edit, each step of a held tempo button among them (`Stepper` repeats down to every 30 ms), is a new
`BackingPlayer.update(text)`, which arranges the whole loop again (`BackingPlayer.startArranging`):

```kotlin
withContext(arrangingDispatcher) { arrange(request.source, storedShapes, referencePitch()) }
```

`arrange` is `backingLoopOf` (`BackingLoop.kt`): it parses and transposes the text, reads its grids, runs
`songChordsOf` and `selectShape` for every chord (`guitarVoicingsOf`, "The search for a shape is slow"), and arranges
every bar of every track. `MetronomeController` passes `arrangingDispatcher = Dispatchers.Default`, which on wasm is
the main thread, and nothing in `backingLoopOf` after `readBuiltInStyle` suspends, so `collectLatest` cannot cancel a
run that has started: on the web a held tempo button queues runs that each hold the UI for their whole length.

What verifying found, which narrows the fix:

- **The shape search is already cached**: `ChordVoicings.default` keeps a 256-entry map by chord and tuning
  (`MAX_CACHED_DEFAULTS`), so after an edit's first run `selectShape` reads cached shapes; a memo of the guitar voicings
  per draft (the finding's proposal) would save `songChordsOf`'s walk over the song and little else.
- **A mix change arranges nothing already** (`startFollowingMixer` only calls `mixedBy`).
- **A tempo change does change the arrangement**, so it cannot simply skip arranging: `BackingTiming` turns a sound's
  bar fractions into each hit's `durationMillis` (`millisOf`), its humanizing delay into ticks (`ticksOf`, a delay
  capped in milliseconds), and `heldOverBarLines` decides a pad's hold over a bar line by `barMillis` (the 16 s cap).
  What does not depend on the tempo is everything before that: parsing, the grids, the shapes, and each bar's written
  sounds (`soundsOf`).

## Fix

### 1. Measure (decides whether the rest is done)

A throwaway probe, never committed (the `no-temporary-tooling` rule): an untracked
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingArrangeProbeTest.kt`
that builds a draft of **120 bars in 15 sections of 8, cycling 12 chords** (C G Am F Dm E7 B♭ D/F# Cmaj7 Gsus4 A7 Em),
under a copy of the heaviest built-in written into the text as its own style (`rock` or `pop`: six tracks; read the
file's lines from `presentation/resources/src/commonMain/composeResources/files/backing/rock.cho` and paste them in, so
no resource is read), and also a one-section 7-bar draft under an 8-bar pattern (plan 01's longest loop, 56 bars). For
each: 20 warm-up runs of `backingLoopOf`, then 50 timed with `TimeSource.Monotonic`, printing the median and the
maximum, and the same split by stage (parse + transpose + `gridsOf`; `guitarVoicingsOf`, called through a temporary
`internal`; `arrangeBacking`) and for `AccompanimentRenderer.loopOf` of the result's accompaniment (its walk, with
every sound already cached: call it twice and time the second). Run it with
`./gradlew :presentation:music:desktopTest --tests '*BackingArrangeProbeTest*'`, and once in headless Chrome
(`./gradlew :presentation:music:wasmJsBrowserTest --tests '*BackingArrangeProbeTest*'`, the times printed to the
test output) where that runs. Delete the file after.

**Drop this plan** (record the numbers in the README's measurements) if, after plans 01 and 02, the 120-bar draft
arranges in **at most 3 ms median on the desktop and at most 8 ms on the web**. Why those: a held tempo button repeats
every 30 ms at its fastest, and on the web the arranging, the engine's `loopOf`, and a frame (16.7 ms) share one
thread; 8 ms is half a frame, leaving the other half for the render and the recomposition, and 3 ms on the JVM is about
what wasm's 2–3× slowdown brings to 8. Where only the desktop can be measured, its 3 ms decides.

### 2. If it is over: arrange again only what the edit changed

Do the step that the measurement names as the largest; the order below is the expected one.

- **(a, expected) Keep the tempo-free arrangement between edits.** Split `arrangeBacking` into what the tempo does not
  change, a track's written sounds per loop bar (`soundsOf`, the loop's length, and plan 01's pattern bars), and the
  placing (`heldOverBarLines` by `barMillis`, the notes with their voice leading, `BackingTiming.hitOf`). `BackingPlayer`
  keeps the last written sounds with what they were built from (the sections' bars, the style, the time signature),
  one entry only, owned by the player and handed to `arrange`; a request whose inputs are equal places the kept sounds
  at its tempo instead of writing them again. The draft's `{tempo}` line is the only difference in a tempo step's text,
  so the cache key is the inputs, never the text.
- **(b) Memoize the guitar voicings only if the probe shows `guitarVoicingsOf` at a fifth of the time or more**:
  one entry in `BackingPlayer`, keyed by the song's chord names in order, its guitar `{define}`s, the stored shapes, and
  the shape transposition, as (a)'s.
- **(c) Never** move the arranging to a worker on the web in this plan; that is a design change of its own (the arranger
  and the engine share the models), for the owner if (a) is not enough.

### 3. Let a newer edit cancel an older one

`backingLoopOf` calls `yield()` (`kotlinx.coroutines.yield`) between its stages: after reading the grids, after the
voicings, and between each track's arranging if (a) makes the placing a loop in `backingLoopOf`. A newer request then
cancels a stale run at the next stage (`collectLatest`), and on the web the UI gets a frame between stages. Cheap, and
done whatever step 2 does, unless step 1 dropped the plan.

`ui/backing/CLAUDE.md`, "The source and the mix": add "An edit arranges again only what it changed: a tempo step places
the kept sounds at the new tempo (`BackingPlayer`), and a newer edit cancels an older one between stages."

## Tests

- `BackingLoopTest` (for 2a): arranging a text, then the same text at another `{tempo}` through the kept sounds, gives
  exactly the accompaniment a fresh `backingLoopOf` of the second text gives (every hit's tick, notes, duration, and
  level), for a style with a pad held over a bar line at a tempo where the 16 s cap applies at one tempo and not the
  other.
- `BackingPlayerTest` (for 3): with `arrangingDispatcher = StandardTestDispatcher(testScheduler)` and an `arrange`
  lambda that records its entry, `yield()`s, then calls `backingLoopOf`, an update made while the first update's
  arrange is suspended at its `yield` reaches the engine alone (one `metronome.updates` entry, the second text's) and
  the first never returns a loop. What the `yield`s inside `backingLoopOf` buy on a real run is not unit-testable
  beyond that; the probe of step 1, run again after the fix, shows it.
- No timing assertion is committed: the probe answers the question once.
