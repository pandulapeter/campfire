<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Hand a song's playing backing over to the groove sheet it opens, from the next bar line, instead of stopping it

**Kind:** ux  ·  **Severity:** medium  ·  **Platforms:** all
**Files:**
`presentation/feature-song-details/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/SongPageBacking.kt`,
`presentation/feature-song-details/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/SongGrooveSheetHost.kt`,
`presentation/feature-song-details/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/CLAUDE.md`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingPlayer.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/SongBackingPlayback.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/SongGrooveEditing.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/CLAUDE.md`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/metronome/CLAUDE.md`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingPlayerTest.kt`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/SongBackingPlaybackTest.kt`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/SongGrooveEditingTest.kt`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/SongBackingTest.kt`

**Challenged:** amended — checked against `main` after lanes F and S (every quoted snippet still matches). Three holes
closed: (1) only a backing **on the engine** is handed over (`isOnEngine`, not `isPlaying`): one still being arranged
under the song's playing click would have joined that click again in `apply` (`hasJoinedClick = true`) with
`stopSound()` skipped, so the sheet's Stop left the click playing behind the sheet, `a9ddeddd9`'s case; nothing was
heard yet, so it is stopped as before. (2) `isMovedAtBarLine` is cleared by **every** `apply` that hands the engine a
loop (a start from silence too), else the first edit after such a start jumped the loop back to bar zero at the next
bar line. (3) The heard beat is held at null from `takeOver` until the sheet's loop is heard: meanwhile the beats are
the song's (bar 23 of the song read against the sheet's four-bar loop), which lit an arbitrary step, chord, and groove
chip on the sheet; null shows the play mark's wait instead. The test note on `RecordingMetronome` was wrong (it counts
`stops`). Traced and sound: Stop and close during the wait (`hasJoinedClick` false, `isTrackMixed` true: the engine
stops), the screen left (`stopSound`, independent of `_song`), the app paused (unchanged), the sheet's track-mix swap
in `start` (a from-the-next-beat update, which the engine makes wait with a pending bar-line change), and a song that
ends by itself before the handover reaches the engine (`end()`, the sheet then shows Play).

Runs in lane W after lane S has landed: plan 01 rewrites `SongGrooveEditing.start` / `close` (the serialized writes) and
plan 07 adds `onNothingToPlay` to `BackingPlayer`'s constructor and to every test builder of it
(`BackingPlayerTest`, `SongGrooveEditingTest.player()`, `SongBackingPlaybackTest.player()`, `BackingSessionTest`). Find
the code below by the quoted snippets, not by line numbers.

## Problem

The owner: "For a song that uses the automatic backing, the user selecting a groove as a starting point instantly stops
the playback, which feels weird."

The path: on song details a song plays its backing (a section's play chip, `SongBackingPlayback.play`); the user opens a
section's groove chip (`SongGroovesHost`), taps New groove (on a song playing the automatic groove it is the only way to
a groove of its own: "Song's groove" has no Edit groove there, `rows.defaultEdited` is null), and picks a starting point
in `SongGrooveStartHost` (`GrooveStartSheet`). The pick calls `controls.openGrooveSheet(SongGrooveOpening(pick,
groove = null, start = GrooveStart.StartingPoint(choice, tab)))`, and opening the sheet stops everything on purpose
(`SongPageBacking.kt`, `SongBackingControls`):

```kotlin
/**
 * Opens the groove sheet as [opening] says, stopping a backing its song plays, which the sheet's loop would cut, and
 * the song's click, which the sheet covers the dock of and has no control to stop.
 */
fun openGrooveSheet(opening: SongGrooveOpening) {
    println(if (opening.start == null) "Song groove sheet opened" else "Song groove sheet opened on a new groove")
    playback.stop(opening.pick.fileName)
    stopSound()
    grooveSheet = opening
}
```

`songDetails/CLAUDE.md` states it as a rule ("Opening the groove sheet stops a backing the song plays."). So the music
stops the moment a groove is picked, and the sheet that opens shows Play. The same call stops it for every other way
into the sheet: a song with grooves of its own, New groove → any starting point or From scratch, and a row's Edit
groove (`SongGroovesHost`'s `edit(groove)`), so the fix covers them all.

Checked and not affected (read through to the player): every swap of a groove *inside* a playing workbench already goes
on from the next beat, as `ui/backing` rules. `BackingSession.pour` → `pick` / `newGroove` → `heard` →
`BackingPlayer.update` (the song editor's Visual pane pill, the groove sheet's Starting point pill, the Backing screen's
style pill, `pickForSection`, `pickForSung`, `edit`, `remove`, `takeChart`); none calls `stop`, and `update` only
re-requests the arrangement (`if (_isPlaying.value) request(source)`), which `apply` hands the engine with
`fromNextBar = false`. `SongGrooveEditingTest`'s "another groove picked for editing moves the loop to its plays from
the next beat" pins the sheet's case. The section grooves sheet's own picks (`pick.picked(sectionGrooves, …)`) write
the file at once and reach the playing song through `rememberGridBacking`'s `controls.playback.update`, also from the
next beat. The only stop on a groove swap is `openGrooveSheet`'s.

Why it stops: the song's backing and the sheet's loop are two different plays of the one `BackingPlayer`. The song's is
the whole song from a section's first bar, played once (`isPlayedOnce = true`), the groovebox's track mix not heard
(`isTrackMixed = false`), its bars lit on the page (`SongBackingPlayback.song`). The sheet's is only the groove edited's
plays, looped, the sheet's own mix heard (`SongGrooveEditing`'s `sourceOf` with `OnlyGroove`). Handing the sheet's
source to the playing player with `update` alone would keep the song's flags (`startBar`, `isPlayedOnce`,
`isTrackMixed`, `hasJoinedClick`) and the song's place wrapped into the shorter loop, and the page behind would keep
lighting bars from the sheet's beats; so the sheet stopped it instead.

## Fix

Hand the playing backing over: the player plays on, the song lets go of it, and the sheet's loop takes over at the next
bar line, from its first bar, looped and mixed as the sheet's, with no count-in.

**Decision (where the handed loop picks up):**
- **(A) At the next bar line, from the sheet loop's first bar. Recommended.** The sheet's loop is the groove edited's
  plays only (`OnlyGroove`), not the song; its first bar is the first play of the section the sheet was opened for (a
  new groove's only plays, or `OnlyGroove.over`). The engine already does this for a section's move (`moveTo`: an
  update from the next bar, its `startBar` read there). At most a bar's wait (2 s at 120 bpm in 4/4), and the user hears
  the section they are editing, in the new groove, from its start.
- **(B) At the next beat, keeping the place.** The engine wraps the bar heard into the new loop's bars
  (`Accompaniment`: "keeps the loop's place (its bar, wrapped into the new bars …)"), so the song's bar 23 lands on an
  arbitrary bar of a four-bar section, mid-phrase. Sooner by up to a bar, but the bar it lands on means nothing.

"Every edit reaches the loop from the next beat" is about edits to the loop that plays; this changes which loop plays,
as a section's move does, which waits for its bar line.

1. **`BackingPlayer.takeOver()`** (new, beside `moveTo`), KDoc in the file's voice:

   ```kotlin
   /**
    * Makes the backing that plays (or is being arranged) the groove editor's that takes it over (a song's groove sheet
    * opened over the song's backing): the next source it is handed plays from the next bar line at its first bar, looped,
    * its [trackMix] heard, with no count-in, the clicks then its own layer, which its Stop stops; [heardBeat] is null
    * until that loop is heard. Nothing while none is on the engine.
    */
   fun takeOver() {
       if (!isOnEngine) return
       println("Backing taken over")
       startBar = 0
       isPlayedOnce = false
       isTrackMixed = true
       hasJoinedClick = false
       isMovedAtBarLine = true
       isAwaitingTakeOver = true
       _heardBeat.value = null
   }
   ```

   `private var isMovedAtBarLine = false`, KDoc "Whether the next loop handed the engine comes in at the next bar line
   rather than the next beat ([takeOver]); cleared by the first loop handed it.". In `apply`, the on-engine branch becomes
   `metronome.update(clickPattern().withBacking(loop, _isClickSounding.value), fromNextBar = isMovedAtBarLine)`, and
   `isMovedAtBarLine = false` is set in **both** branches once the engine has been handed the loop (the start branch
   too: `takeOver` only runs on the engine, but the start path must never leave the flag for a later edit, which would
   then jump the loop to bar zero at the next bar line). `end()` resets `isMovedAtBarLine` and `isAwaitingTakeOver`.

   `private var isAwaitingTakeOver = false`, KDoc "Whether the beats heard are still the loop [takeOver] took over, not
   the one handed the engine from the next bar line: until then they name bars of another loop, so [heardBeat] stays
   null.". In `startFollowingBeats`, before setting `_heardBeat`:

   ```kotlin
   if (isAwaitingTakeOver) {
       // The beats are the song's until the sheet's loop, waiting for its bar line, is heard.
       if (isMovedAtBarLine || (metronome.playback.value as? MetronomePlayback.Playing)?.pendingPattern != null) return@collect
       isAwaitingTakeOver = false
   }
   ```

   The engine sets `pattern` (and clears `pendingPattern`) before it emits that bar line's first beat, and an edit
   made meanwhile replaces the pending pattern without un-pending it (`MetronomeEngine.updatePlaying`), so the gate
   opens on the sheet loop's first bar. While `heardBeat` is null and the player plays, the sheet's play mark shows its
   wait, as before a start's first beat.
   - `hasJoinedClick = false`: a song's backing that joined the song's playing click would otherwise leave that click
     playing after the sheet's Stop, with the dock covered and nothing to stop it, the case `a9ddeddd9` closed. Under
     the sheet the clicks are the backing's layer, toggled by its click button, stopped by its Stop.
   - The flags are set before any source is requested, so every request after (the sheet's first `heard`, a pick, an
     edit while the first is still being arranged) carries them; `collectLatest` keeps only the last, and the flag is
     consumed by the one `apply` that reaches the engine.

2. **`SongBackingPlayback.handOver(fileName: String): Boolean`** (new, beside `stop(fileName)`):

   ```kotlin
   /**
    * Lets go of the backing of [fileName] without stopping it, for the groove sheet that takes it over
    * ([BackingPlayer.takeOver]): the page lights nothing of it any more. Answers whether it was handed over: only one
    * the engine plays, heard or counting in; one still being arranged has nothing to go on from, and another song's is
    * not this one's.
    */
   fun handOver(fileName: String): Boolean {
       if (_song.value != fileName || !player.isOnEngine) return false
       println("Song backing handed to the groove sheet")
       _song.value = null
       _pending.value = null
       player.takeOver()
       return true
   }
   ```

   With `_song` null, `rememberGridBacking`'s `controls.playback.update` (guarded by `_song.value == fileName`) no longer
   hands the page's text to the player, `stopUnless` returns at once, and the page lights no bar from the sheet's beats.

3. **`SongBackingControls.openGrooveSheet`** (`SongPageBacking.kt`): stop only where nothing was handed over:

   ```kotlin
   fun openGrooveSheet(opening: SongGrooveOpening) {
       println(if (opening.start == null) "Song groove sheet opened" else "Song groove sheet opened on a new groove")
       // The song's backing plays on in the sheet's groove; anything else playing (a click alone, another song's
       // backing) is stopped, as the sheet covers the dock and has no control for it.
       if (!playback.handOver(opening.pick.fileName)) {
           playback.stop(opening.pick.fileName)
           stopSound()
       }
       grooveSheet = opening
   }
   ```

   KDoc: "Opens the groove sheet as [opening] says. A backing its song plays on the engine is handed over to the sheet,
   whose loop plays on from the next bar line ([SongBackingPlayback.handOver]); otherwise that backing (one still being
   arranged) and the song's click, which the sheet covers the dock of and has no control to stop, are stopped."

4. **`SongGrooveEditing.start`**: where the player plays as the sheet opens (only a handed-over backing can, since
   `openGrooveSheet` stopped anything else), hear the sheet's draft once it is read, before a starting point is made:

   ```kotlin
   val isHandedOver = player.isPlaying.value
   if (isHandedOver || startingPoint != null) {
       scope.launch {
           draft.text.first { it != null }
           // The song's backing handed over plays the groove edited from the next bar line ([BackingPlayer.takeOver]).
           if (isHandedOver) draft.current?.let(session::heard)
           startingPoint?.let(::create)
       }
   }
   ```

   (replacing today's `startingPoint?.let { start -> scope.launch { draft.text.first { it != null }; create(start) } }`;
   keep plan 01's changes around it). `session.edit(…)` above it may already have heard the text where the draft was
   read synchronously; the second request replaces it, harmless. `create`'s `pick` then requests the new groove's loop,
   which replaces the first before it is arranged or, at worst, from the next beat inside the loop just taken over. The
   class KDoc gains: "Opened over the song's backing playing, it takes the backing over ([BackingPlayer.takeOver]): the
   sheet's loop from the next bar line."

5. **`SongGrooveSheetHost`**: the branch where the editing cannot be built (`text == null || read == null`, "the song's
   text is not read") must not leave a handed-over backing playing behind no sheet: in its `LaunchedEffect`, before
   `controls.grooveSheet = null`, `if (controls.player.isPlaying.value) controls.player.stop()` (nothing else can be
   playing there). Breadcrumb unchanged.

**Closing the sheet still stops its loop** (`SongGrooveEditing.close`: `if (player.isPlaying.value) player.stop()`),
as `songDetails/CLAUDE.md` says: the song's file is written only then, and handing back to a song's backing would need
the text just written and a section to play it from. Not asked; left as it is.

**Docs.**
- `songDetails/CLAUDE.md`: "Opening the groove sheet stops a backing the song plays." becomes "Opening the groove sheet
  over the song's playing backing hands it over (`SongBackingPlayback.handOver`): the sheet's loop takes over from the
  next bar line at its first bar, and the page lights nothing; anything else playing (a click alone) stops." Breadcrumbs:
  add `Song backing handed to the groove sheet`. In "It loops only the plays of the groove edited", add "opened over the
  song's backing, it plays on without a stop".
- `ui/backing/CLAUDE.md`, "A song's backing on its screen": after "let go of however the player stops" add ", or handed
  to the groove sheet opened over it (`handOver`, the player's `takeOver`: looped, mixed, from the next bar line at bar
  zero, the song let go)". "A song's groove sheet": add the same in a clause.
- `ui/metronome/CLAUDE.md`, the stop paragraph quoted in the Problem: add "; a backing taken over by a groove sheet
  (`takeOver`) is the sheet's, its clicks its own layer whatever it joined".

## Tests

Unit (`./gradlew :presentation:music:desktopTest --tests "*BackingPlayerTest*" --tests "*SongBackingPlaybackTest*" --tests "*SongGrooveEditingTest*"`):

- `BackingPlayerTest`, `a backing taken over plays its next source looped from the next bar line at its first bar`:
  `player.start(BackingSource(text = draft("C . . . | G . . . | F . . .")), startBar = 2, isPlayedOnce = true,
  isTrackMixed = false)`, `player.takeOver()`, `player.update(BackingSource(text = draft("Am . . .")))`: the last of
  `metronome.updates` has `fromNextBar == true`, `accompaniment.startBar == 0`, `accompaniment.isPlayedOnce == false`;
  `metronome.starts.size == 1`; a further `update` is `fromNextBar == false`. A `takeOver()` with nothing playing, or
  with a start still being arranged (an arranger that suspends, as the existing pending-start tests hold one), does
  nothing: no update, and the start once arranged is a plain one whose next `update` is `fromNextBar == false`.
- `BackingPlayerTest`, `a taken over backing’s heard beat waits for its own loop`: started and a beat emitted
  (`heardBeat` set), `takeOver()`: `heardBeat` null; a beat emitted before the next `update` leaves it null; with
  `metronome.playback` set to a `Playing` whose `pendingPattern` is the pattern just handed, a beat leaves it null;
  set back to `Playing(pattern)` (no pending), the next beat is the heard beat.
- `BackingPlayerTest`, `a taken over backing that joined a click stops the engine with its stop`: the metronome playing
  a click first (as the existing join tests set it), `start` joins (`hasJoinedClick`), `takeOver()`, `update(…)`,
  `stop()`: the metronome is stopped, not updated back to the click pattern.
- `SongBackingPlaybackTest`, `handing the song’s backing over lets go of the song and keeps it playing`: `play("song.cho",
  text, playback, chorus)`, then `handOver("song.cho")` is true, `song.value` and `pending.value` are null,
  `player.isPlaying.value` is true, `metronome.stops == 0`, and `metronome.playback.value` still `Playing`;
  `handOver("other.cho")` on a playing song is false and changes nothing; `handOver` with nothing playing is false, and
  so is one while the song's backing is still being arranged (`isOnEngine` false).
- `SongGrooveEditingTest`, `a sheet opened over the song’s backing playing takes it over from the next bar line`: a
  `player()` started with `player.start(SongBackingPlayback.sourceOf(text, playback), startBar = 2, isPlayedOnce = true,
  isTrackMixed = false)` (the helper's playback), then `editing(groove = "Pad", player = player)`: `metronome.starts.size
  == 1`, the last update `fromNextBar == true`, its accompaniment's `bars == 1` (Pad's one play) and `isPlayedOnce ==
  false`, `player.isPlaying.value` true. The same with `start = GrooveStart.StartingPoint(…Pad…)` on the automatic song
  (`text = plain`, `isAutomatic = true`, as `a new groove of a song playing the automatic style becomes the song’s`):
  still one start and playing, the last update's accompaniment the new groove's loop.

UI (`./gradlew :tools:screenshots:test --tests "*SongBackingTest*"`), `SongBackingTest`, `a new groove started while the
song’s backing plays goes on playing in its groove sheet` (the owner's case): `openSong()`, `tap(playButton())`, wait for
`SilentMetronome`'s accompaniment as the first test does, note `starts` (or the playback's identity); `tap(grooveChip())`,
then `startGrooveFrom(FOLK)`'s steps up to the name sheet's Done (split the helper so the sheet is left open, or inline
them): the metronome is still `MetronomePlayback.Playing` with an accompaniment, it never left `Playing` in between (collect
`metronome.playback` from before the pick and assert no `MetronomePlayback.Stopped` arrived), and the sheet's transport offers Stop
(`hasContentDescription(string(Res.string.metronome_stop)) and hasAnyAncestor(isDialog())`). Then the sheet's close
stops it, as before.

Compile `:presentation:feature-song-details:compileKotlinWasmJs` and `:app:desktop:compileKotlin`.
