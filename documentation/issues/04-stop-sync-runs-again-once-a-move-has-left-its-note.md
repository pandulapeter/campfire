# Write a move's note under the run lock, and stop the runs asked for meanwhile before taking the connection apart

**Challenged:** amended — the second stop moves inside the run lock, after the note: in the app the scheduler's scope
is on `Dispatchers.Default`, so a run queued on the lock resumes on another thread the moment `leaveNote` lets go,
before the disconnect's thread gets to the cancel, and the plan's reliance on prompt cancellation held only on one
thread (as in the test). Deadlock-free checked; the test is unchanged and still fails on today's code.

**Kind:** bug · **Severity:** low (latent: only a build with two services offers a move) · **Platforms:** all
**Files:**
`data/sync/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/data/sync/implementation/connection/SyncConnectionManager.kt`,
`data/sync/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/data/sync/implementation/connection/LibraryMove.kt` (KDoc only),
`data/sync/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/data/sync/implementation/connection/LibraryMoveTest.kt`,
`data/sync/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/data/sync/implementation/connection/CLAUDE.md`,
`data/sync/implementation/CLAUDE.md` (Locks)

## Problem

`SyncConnectionManager.disconnect` stops the scheduler once, then writes the move's note, which may take up to
`LibraryMove.NOTE_WRITE_BOUND` (15 s), with the account still connected:

```kotlin
suspend fun disconnect(isMoving: Boolean): Boolean {
    accountRefresh.cancel()
    scheduler.stopForConnectionChange()
    val isNoteLeft = !isMoving || libraryMove.leaveNote()
    withContext(NonCancellable) {
        val pendingRevocations = listOfNotNull(... { syncProviders.connected()?.disconnect() })
        // ... no new one can slip in, since the providers above no longer say they are connected.
        runner.withRunLock {
            indexStore.clear()
            forgetSteps()
            connectionBefore.forget()
            stateHolder.update { SyncState.Disconnected }
        }
        revocations.start(pendingRevocations)
    }
    return isNoteLeft
}
```

While `leaveNote` runs, the state is still `SyncState.Connected` and the credentials are still stored, and nothing
holds the scheduler back: `SyncRunScheduler.schedule` (every library edit, `AUTOMATIC_RUN_DELAY` = 1 s),
`synchronizeOnReturn` (the app back in front), and `synchronize` (Sync now) all start a run. That run:

- runs in full against the folder being left; `withRunLock` in the `NonCancellable` block then waits for it, which on a
  large library is minutes, with the Disconnect dialog's progress on screen;
- reaches its first run step, `LibraryMovedNotes.run`, which reads the note this very device just wrote (its revision
  is new to it) and publishes `libraryMovedNotice`: "another device moved this library" about itself, until the
  state becomes `Disconnected`.

Nothing is lost (the run syncs the same library to the same folder, and the disconnect completes), and only
`isMoveOffered = syncProviders.size > 1` (`presentation/state/.../ui/sync/SyncController.kt`) reaches `isMoving = true`,
which no build has yet; the Google Drive plan turns it on.

What the code does around this, checked:

- `SyncRunner.withRunLock` is `mutex.withLock { block() }` over a `kotlinx.coroutines.sync.Mutex`: **not reentrant**,
  and **fair** (FIFO): a run waiting for the lock gets it before a later `withRunLock` caller.
- `LibraryMove.leaveNote` takes no lock (only `dismissNotice` takes the run lock). It downloads and uploads through
  `syncProviders.connected()`; it never touches the index or the state.
- `SyncRunScheduler.startRun` puts `SyncProgress()` in the state before the run gets the lock, and its
  `invokeOnCompletion` clears it for a run cancelled before its body did; `stopForConnectionChange` drops the waiting
  run, forgets the watch point, cancels and **joins** the going one (so the lock is released when it returns).
- Caller cancellation before the `NonCancellable` block (the user leaving the screen during the note) leaves the
  account connected and the scheduler without a waiting run; the next change schedules one again as usual.

## Fix

Options:

1. **Stop the scheduler again after `leaveNote()`.** Cancels whatever started meanwhile, so the disconnect no longer
   waits minutes. But a run started during the note still lists the folder and may run its steps before the second
   stop arrives; with the note written early in the window (a slow answer to the upload, the 15 s bound), it shows the
   notice about this device. Narrows the race, does not close it.
2. **Write the note under the run lock**, after the first stop. No run lists the folder while the note is written. But
   the lock is fair: a run asked for meanwhile waits on it and gets it as soon as `leaveNote` releases it, before the
   disconnect's own `withRunLock`, and then runs in full and reads the note. Alone, worse than today.
3. **Hold the scheduler off for the whole disconnect** (a flag `startRun` and `schedule` refuse while set). Closes
   both, but is new state on a class `connect` shares, which every exit of `disconnect`, caller cancellation included,
   must release (`try`/`finally`); Sync now would then silently refuse during the note.
4. **2 and 1 together, the second stop after the lock.** The note is written under the run lock and the run that
   queued on it is cancelled after. Works on one thread, where the disconnect reaches the cancel before the queued
   run's resumption is dispatched. Not in the app: the scheduler's scope is `Dispatchers.Default`
   (`SyncEnvironment`), so `unlock` hands the lock to the waiting run, which resumes on another thread at once and is
   past its checks and into its opening index writes before the cancel arrives; prompt cancellation only covers a
   cancel that comes first. It is cut off at its next suspension, almost always before the listing, but that is a race.
5. **2 and 1 together, the second stop inside the lock (recommended).** No run can take the lock between the note
   and the stop, on any dispatcher. `stopForConnectionChange` cannot deadlock under the lock: the job it cancels and
   joins is either waiting for the lock (a cancelled `Mutex.lock` waiter leaves the queue and the job completes;
   `runner.run` does nothing before `mutex.withLock`), not yet started (it is `LAZY` only until `startRun` starts it,
   then the same), or already past its body (`afterRun` takes no lock). Nothing in `leaveNote` takes the run lock:
   `syncProviders.connected()`, the provider's download and upload (its token refresh has its own state, never the
   run lock), and the logger. No new state, nothing to release on cancellation (`withLock` unlocks on the timeout, an
   exception, and the caller's cancellation alike):

```kotlin
scheduler.stopForConnectionChange()
// Under the run lock, so that no run lists the folder while the note goes in and reads it as another device's. A run
// asked for meanwhile waits for the lock, and is dropped before the lock is let go, so it never gets to the folder.
val isNoteLeft = !isMoving || runner.withRunLock {
    libraryMove.leaveNote().also { scheduler.stopForConnectionChange() }
}
withContext(NonCancellable) { ... unchanged ... }
```

What is held up meanwhile, for at most `NOTE_WRITE_BOUND`: runs (the point), and `LibraryMove.dismissNotice` (a
"Keep syncing here" tapped during the move's progress waits for it and then finds the state about to go; harmless).
A finished authorization also takes the lock, but Connect is not offered while a disconnect is going. The change-feed
watcher and sharing never take it. A caller cancelled during the note (the disconnect runs in the controller's
library-change launch, so in practice never) skips the second stop and leaves the account connected with the note
written: a queued run then reads it as today. That is the cancelled move itself, not this race; left as is.

Also:

- Correct the comment in the `NonCancellable` block ("no new one can slip in, since the providers above no longer say
  they are connected"): a run asked for in the instant before `syncProviders.connected()?.disconnect()` can still
  queue on the lock; it then finds no provider and sets `ConnectionFailed`, which the block's own `Disconnected`
  replaces. Pre-existing, an instant wide, harmless; say so rather than claim it cannot happen.
- `LibraryMove.leaveNote`'s KDoc: called under the run lock, so it must never take it (the lock is not reentrant).
- `connection/CLAUDE.md`, "The moved library note": written under the run lock, and the runs asked for while it is
  written are dropped before the lock is let go. `data/sync/implementation/CLAUDE.md`, Locks, the run lock: "by `disconnect` around a move's
  note and around deleting the index …".

## Tests

In `LibraryMoveTest`, through the repository over the fakes as its other tests are:

```kotlin
@Test
fun `a run asked for while a move writes its note never reads it as another device's`() = runTest {
    val noteWritten = CompletableDeferred<Unit>()
    val proceed = CompletableDeferred<Unit>()
    val provider = FakeSyncProvider(account = TEST_ACCOUNT)
    val logger = RecordingLogger()
    val repository = syncRepository(provider = provider, logger = logger)
    repository.restore {}
    repository.run()  // the file's private helper: any launch run settles first
    val listed = provider.listCount
    // Held after the write, before the upload answers: the note is in the folder while the move still waits for it.
    provider.onDocumentWritten = { noteWritten.complete(Unit); proceed.await() }

    val disconnect = async { repository.disconnect(isMoving = true) }
    noteWritten.await()
    repository.synchronize(SyncDeletionPolicy.ASK)  // Sync now, during the note
    runCurrent()
    proceed.complete(Unit)

    assertTrue(disconnect.await())
    assertEquals(SyncState.Disconnected, repository.syncState.value)
    assertEquals(listed, provider.listCount)
    assertTrue(logger.lines.none { "another device moved this library" in it })
}
```

The test runs on one thread, so it passes with option 4 as well as 5; it guards the ordering, and the code comment
names why the stop is inside the lock. Without the fix the Sync now run lists the folder, reads the note, and logs "Sync: the folder says another device
moved this library", so the test fails on both of the last two assertions. Add a second case with the run asked for by
a library edit (`schedule`, through the `LibraryChanges` the repository's scheduler listens to, or
`advanceTimeBy(AUTOMATIC_RUN_DELAY)` after it) only if `syncRepository` exposes a way to emit one; Sync now covers the
same path through `startRun`. Advance with `runCurrent`/`advanceTimeBy`, never `advanceUntilIdle`
(`scheduling/CLAUDE.md`). The existing move tests (a note that never answers, one that fails) must still pass: the
lock is released by `withLock` on the timeout and on the exception alike.
