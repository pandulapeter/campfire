<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Await the groove sheet's write on the app's pause and exit, and build each of its writes on the one before

**Kind:** bug (data loss) · **Severity:** high · **Platforms:** all (exit: desktop quit, Android activity finished)
**Files:** `presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/SongGrooveWrite.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/SongGrooveEditing.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/SongSectionGrooves.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/CLAUDE.md`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/SongGrooveEditingTest.kt`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/SongGrooveWriteTest.kt`,
`presentation/feature-song-details/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/SongGrooveSheetHost.kt`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/SongBackingTest.kt`
**Challenged:** amended — a file already holding the sheet's text is now `Write(saved)` rather than `Unchanged`, so the
baseline moves and a later write of the same sheet is not taken for `FileChanged`; the registered-flush test launches
its flush (a direct call deadlocks on the gated `Mutex`), and the `file = saved` test expects that `Write`.

Plan 02 edits `songGrooveWriteOf` and `SongSectionGrooves.writeEdited` after this one; this plan lands first.

## Problem

Song details' groove sheet (`SongGrooveEditing`) writes the grooves it edited when it closes, and registers the same
write with `PendingWrites.whileOpen` so that the app's pause or exit writes them meanwhile. `PendingWrites`' contract is
that `flushAll()` and `takeAll()` *await* a registered flush (it takes a `suspend () -> Unit`), and `AppExitController`
relies on it: `settleSynchronizationBeforeExit` does `pendingWrites.flushAll()` because "the process ends right after
this", and `onCleared` runs `takeAll()`'s result on `CoroutineScope(Dispatchers.Default + NonCancellable)` because the
view model's scope is being cancelled.

But the sheet's write is fire-and-forget. `SongSectionGrooves`:

```kotlin
override fun writeEdited(edit: SongGrooveEdit, onWritten: (String) -> Unit) {
    if (edit.write(file = edit.fileText) == SongGrooveWrite.Unchanged) { … return }
    messageSink.launchLibraryChange("write a song's edited grooves") {
        var write: SongGrooveWrite? = null
        songTextStore.editSongText(edit.fileName) { file -> … }
        …
        when (outcome) { is SongGrooveOutcome.Written -> onWritten(outcome.text) … }
    }
}

override fun whileOpen(flush: () -> Unit): () -> Unit = pendingWrites.whileOpen { flush() }
```

`launchLibraryChange` is `scope.launch` on the view model's scope (`MessageSink(viewModelScope)`), so the registered flush
returns as soon as the write is queued. Three ways this loses or misreports the player's grooves:

1. **Desktop quit** with sync off: `flushAll()` returns at once, `startScheduledSynchronization()` returns null, and the
   process ends racing the queued `editSongText`.
2. **The view model cleared** (an Android activity finished with the sheet open): `onCleared` runs the flush on its
   NonCancellable scope, but the flush only launches onto `viewModelScope`, already cancelled, so the write never
   starts.
3. **A pause, then the close** (`SongGrooveEditing`): the baseline the next write compares with moves only in the
   callback, after the write ran:

   ```kotlin
   private fun write(writer: SongGrooveWriter) {
       val edit = SongGrooveEdit(fileName, fileText, openedText, draft.current ?: openedText, builtIns, copies)
       writer.writeEdited(edit) { written ->
           fileText = written
           openedText = edit.draft
       }
   }
   ```

   A close right after a pause (the app comes back and the sheet is swiped away within the write's time) builds its edit
   on the stale `fileText`; `songGrooveWriteOf` then finds the file holding the pause's write, `file != fileText`, and
   answers `FileChanged`: the snackbar says "The song changed while its groove was edited, so your changes were not
   saved." although they were, and an edit made between the pause and the close is lost.

Probe (deleted): `songGrooveWriteOf(fileText = T, openedText = T, draft = D, file = <the pause's written text>)` returns
`FileChanged` both with the draft unchanged since the pause and with one more edit.

The unit test's double hides all three: `RecordingWriter` in `SongGrooveEditingTest` calls `onWritten` synchronously
inside `writeEdited`, so the pause → close test (`a write on the app’s pause is what the close then compares with`)
passes.

## Fix

1. `SongGrooveWrite.kt`, `SongGrooveWriter`: make the write suspending and returning, and let the close's write be
   launched where it outlives the sheet:

   ```kotlin
   interface SongGrooveWriter {
       /** Writes [edit] where it changed anything: the text written, or null where nothing was (said in a message where it could not be). Throws nothing but a cancellation. */
       suspend fun writeEdited(edit: SongGrooveEdit): String?
       /** Runs [write] where it outlives the sheet, as a change of the library. */
       fun launch(write: suspend () -> Unit)
       /** Has [flush] run, and awaited, whenever the app is paused or left, until the returned call takes it back. */
       fun whileOpen(flush: suspend () -> Unit): () -> Unit
   }
   ```

   In `songGrooveWriteOf`, add `saved == file -> SongGrooveWrite.Write(saved)` right after `saved == fileText -> Unchanged`
   (before `file != fileText -> FileChanged`): the file already holds what would be written (a write that ran but whose
   answer was lost: a close whose coroutine was cancelled after the write, `editSongText`'s `withContext(NonCancellable)`
   throwing the cancellation on its return; or the same edit arriving from another device). It is a `Write`, not
   `Unchanged`, so that `writeEdited` returns the text and the baseline (`fileText`, `openedText`) moves to it: answered
   `Unchanged`, the baseline would stay on the old `fileText`, and the next write of the same sheet (an edit made after,
   then the close) would find `file != fileText` and answer `FileChanged`, the very false message this plan removes.
   `SongTextStore.editSongText` writes nothing for it (`edited == text` returns before any write), so nothing is written
   twice. KDoc of `songGrooveWriteOf`: a file already holding the text is a write of it, written by nothing.

2. `SongSectionGrooves.kt`:
   - `writeEdited` becomes `override suspend fun writeEdited(edit: SongGrooveEdit): String?`: the `Unchanged` short cut
     returns null; then the body of today's launched block runs inline (`songTextStore.editSongText`, the outcome, its
     breadcrumb, the `SongGrooveNotWritten` message), returning `outcome.text` for `Written`, else null. Wrap it in the
     failure handling `launchLibraryChange` gives today, since a flush runs outside it: rethrow
     `CancellationException`; any other `Exception` → `println("The change could not be written (write a song's edited grooves): ${exception.message}")`,
     `messageSink.sendFailure(exception, Message.OperationFailed)`, return null. A flush that threw would otherwise end
     `settleSynchronizationBeforeExit` or, from `onAppPaused`'s `scope.launch`, the app on Android.
   - `override fun launch(write: suspend () -> Unit) { messageSink.launchLibraryChange("write a song's edited grooves") { write() } }`
     (keeps the `Library:` breadcrumb of the close's write).
   - `override fun whileOpen(flush: suspend () -> Unit): () -> Unit = pendingWrites.whileOpen(flush)`.
   - Update the KDoc of `writeEdited` and `whileOpen` (awaited, returns the text).

3. `SongGrooveEditing.kt`: serialize the writes and build each edit inside the lock, after the previous one moved the
   baseline:

   ```kotlin
   private val writing = Mutex()

   private suspend fun write(writer: SongGrooveWriter) = writing.withLock {
       val edit = SongGrooveEdit(fileName, fileText, openedText, draft.current ?: openedText, builtIns, copies)
       writer.writeEdited(edit)?.let { written ->
           fileText = written
           openedText = edit.draft
       }
   }
   ```

   `start` registers `writer.whileOpen { write(writer) }` (now a suspending flush). `close` stops the loop and puts the
   mix back as today, then:

   ```kotlin
   val stop = stopFlushing
   stopFlushing = null
   // Registered until the close's write has run: a view model cleared before it starts (its scope cancelled, so the
   // launched write never runs) still writes it through onCleared's own scope; a second write finds nothing to do.
   writer.launch {
       write(writer)
       stop?.invoke()
   }
   ```

   Update the KDoc of `close`, `write`, and the class ("nothing written while it is open but when the app is paused or
   left": now awaited). The `scope` parameter (the sheet's `rememberCoroutineScope`, cancelled with the sheet) must never
   run a write.

4. `SongGrooveSheetHost.kt`: no code change expected (`editing.close(sectionGrooves)` keeps its signature); adjust its
   KDoc only if it says the write happens before the sheet is gone.

5. `ui/backing/CLAUDE.md`, the "A song's groove sheet" paragraph: "Closing stops its loop and writes once …, as the
   app's pause or exit does meanwhile (`whileOpen`, `PendingWrites.whileOpen`)" → add that the pause's and exit's write
   is awaited, that writes are serialized (each built on the text the one before wrote), and that the close's write stays
   registered until it has run.

Breadcrumbs: unchanged (`Song groove sheet written…` from the outcome, `Library: write a song's edited grooves` for the
close); a failed flush now logs `The change could not be written (…)` too.

## Tests

- `SongGrooveEditingTest`: give `RecordingWriter` a gate: `writeEdited` records the edit, then, where a
  `CompletableDeferred<Unit>` gate is set, awaits it before returning the written text (`(edit.write(edit.fileText) as?
  SongGrooveWrite.Write)?.text`); `launch` runs its block on the test's `backgroundScope`; `flush()` becomes `suspend`.
  Adapt `a write on the app’s pause is what the close then compares with` to the new signatures (run `writer.flush()`
  in the test body). Add:
  - `a close during the pause’s write waits for it and writes only what changed since`: gate set, `launch {
    writer.flush() }` (suspended in the gate), one more edit (`editing.rename(from = "Strings", name = "Keys")`),
    `editing.close(writer)`, open the gate; assert two edits, the second's `fileText` is the first's written text, and the
    second `write(it.fileText)` is a `Write` holding `Keys`; with no edit between, the second is `Unchanged`.
  - `the flush stays registered until the close’s write has run`: gate set, `close`, then `launch { writer.flush() }`
    (launched, not called in the test body: it suspends on the `Mutex` the gated close's write holds, so a direct call
    would never return) before opening the gate → after opening it and `advanceUntilIdle()`, exactly one `Write` among
    the outcomes (the other `Unchanged`).
- `SongGrooveWriteTest`: `a file already holding what the sheet would write is a write of that text` (`file = saved`,
  `fileText` older): `Write(saved)`, which fails against today's code (`FileChanged`) and would fail as `Unchanged` too.
- `tools/screenshots` `SongBackingTest` (A8's gap): `a groove sheet closed by Back while its rename sheet is open writes
  its edits once`: open the song's groove sheet as `renameGroove` does, toggle a step or rename through the title, open the
  rename sheet again, press Back (`performKeyInput { pressKey(Key.Back) }` on the root, or the dialog's dismiss as the
  other tests do) until no dialog is left; `waitForLibrary` that the file holds the edit, then assert the snackbar never
  showed `song_groove_not_written`.

Run `./gradlew :presentation:music:desktopTest` and `:tools:screenshots:test --tests '*SongBackingTest*'`; compile
`:app:desktop:compileKotlin`.
