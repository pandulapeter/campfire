<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Receive the files found beside songs a few at a time, each opening its staging request only once its turn comes

**Kind:** bug  ·  **Severity:** high  ·  **Platforms:** desktop (and the web's dropped folder, the same shape, unmeasured)
**Files:**
`presentation/foundation/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/platform/ArchiveReceiver.kt`,
`presentation/foundation/src/desktopMain/kotlin/com/pandulapeter/campfire/presentation/ui/platform/FilesBesideSong.kt`,
`presentation/foundation/src/wasmJsMain/kotlin/com/pandulapeter/campfire/presentation/ui/platform/FilePicker.wasmJs.kt`,
`presentation/foundation/src/desktopTest/kotlin/com/pandulapeter/campfire/presentation/ui/platform/ArchiveCopyTest.kt`,
`presentation/foundation/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/platform/CLAUDE.md` (the
"Arriving archives" bullet),
`presentation/state/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/state/importing/ImportWork.kt` (the
order its two discard loops run in)
**Challenged:** amended — the receptions are discarded last first, so that a cancel never hands a freed permit to a
waiting companion only to delete what it copies; a test of a discard while waiting; the deadlock argument no longer
leans on dispatch order; `::maxOf` replaced; Android's and iOS's picked companions named out of scope.

## Problem

Measured in a live run of the desktop app: a folder of N songs, each naming its own 600-byte picture beside it, the
songs picked alone (not the folder): live heap 288 MB at N = 750, and `OutOfMemoryError` at N = 3,000 with a 512 MB
heap. The same files as a zip cost 10–16 MB, and picking every file 12 MB. Anybody importing a large library kept as
loose files on the desktop hits it; the import dies instead of planning.

`withFilesBesideSongs` (`FilesBesideSong.kt`) hands every file a song names to the receiver at once:

```kotlin
val known = read.map { (file, imported) ->
    val isWanted = beside.remove(file.realFile()) && imported.bytes.isEmpty() && imported.receiving == null
    if (isWanted) receiver.receiveCompanion(file) else imported
}
return known + beside.map(receiver::receiveCompanion)
```

```kotlin
/** Opened only as its copy starts, since a folder's songs may name thousands. */
private fun ArchiveReceiver.receiveCompanion(file: File) = receive(name = file.name, announcedSize = file.length()) { copy ->
    Files.newInputStream(file.toPath()).use { it.copyInto(copy, expectedSize = file.length()) }
}.copy(isCompanion = true)
```

and every `ArchiveReceiver.Reception` (`ArchiveReceiver.kt`) starts its job the moment it is built:

```kotlin
private val job: Deferred<StagedFile> = scope.async {
    val archive = receiveImportArchive(announcedSize)
    try {
        copy(Counted(archive))
        archive.finish()
    } catch (throwable: Throwable) {
        archive.abandon()
        throw throwable
    }
}.also { job -> job.invokeOnCompletion { closeOnce() } }
```

So the KDoc's "opened only as its copy starts" holds for the input stream, but every copy starts at once.
`receiveImportArchive` (`ImportStagingLocalSourceImpl.receiveArchive`) makes a staging request and opens its sink,
whose `JvmFileSink` holds an open file and a `BufferedOutputStream` of `BUFFER_SIZE` = 64 KiB; `copyInto`
(`ArchiveCopy.jvmShared.kt`) then allocates `ByteArray(ARCHIVE_COPY_SLICE_SIZE)` = 256 KiB. Each `archive.write` is a
suspension point, so the `Dispatchers.IO` threads do not bound how many copies are under way: about 320 KiB and an open
file per companion, all at once (N = 750 × 320 KiB ≈ 240 MB, matching the measured heap). A folder walk may yield up to
`ImportLimits.MAX_FOLDER_ENTRIES` (10,000) files.

The web's dropped folder does the same (`FilePicker.wasmJs.kt`, `toImportedFiles`): every picture or recording a song
names starts `receiver.receive(...) { archive -> archive.take(...) }` at once. Not measured there.

**Who awaits, and in which order** (verified): `ImportWork.received` (`presentation/state/.../ui/state/importing/
ImportWork.kt`) awaits `file.receiving` one file after another, in the batch's order (`files.map { … receivedFile(file)
{ reception.await() } }`), the batch's order being `known + beside`, the order the receptions were made in. Progress
is `combine(receptions.map { it.receivedBytes }) { it.sum() }` against the sum of the announced sizes, so a reception
that has not started simply counts 0 until it does. A cancelled preparation, and `ImportWork.settle`, call `discard()`
on every reception in turn; `discard()` cancels the job, calls `closeOnce()`, and joins. The `close` KDoc already
promises that `close` runs "whether or not [copy] ever ran (the job may be discarded before it starts)", which a job
cancelled while waiting for its turn keeps (its `invokeOnCompletion` still runs `closeOnce`), and a job cancelled
before it ran leaves nothing staged, so `discard()` deletes nothing (`job.isCancelled`).

## Fix

Options:

- **(a) A `kotlinx.coroutines.sync.Semaphore` taken around the whole reception** (the request, the sink, and the
  copy), so that a waiting companion holds nothing but its coroutine. Needs a way into `ArchiveReceiver`, since the
  request is opened there, not in the copy lambda.
- **(b) A semaphore around only the copy lambda** in `receiveCompanion`: smallest, but the request and sink (64 KiB
  buffer and an open file each) are still opened for every companion at once before the copy waits: 3,000 × 64 KiB is
  192 MB and 3,000 open files, so it bounds neither memory nor files enough.
- **(c) A copy buffer of `min(expectedSize, slice)`**: a 600-byte picture would cost 600 bytes instead of 256 KiB, but
  the sink's 64 KiB and the open files stay, and a folder of 1 MB recordings is not helped at all.

**Recommended: (a)**, the only one that bounds both memory and open files. Do it as one app-wide gate for companions
rather than a semaphore passed per call: it needs no new parameter on `receive` (used by Android's and iOS's shells and
by `tools/screenshots`), it also bounds two batches received at once, and the batches are prepared one at a time in
queue order anyway, so a later batch's companions waiting behind an earlier one's cost nothing.

1. **`ArchiveReceiver.kt`** (134 lines):
   - Add, below `receive`, a public member
     ```kotlin
     /**
      * [receive] for a file only a song names (`ImportedFile.isCompanion`), never unpacked: received [COMPANIONS_AT_ONCE]
      * at a time across the app, the rest waiting before their staging request is opened, since a folder's songs may name
      * thousands and each open one holds a file and its buffers.
      */
     fun receiveCompanion(name: String, announcedSize: Long?, copy: suspend (archive: ReceivedArchive) -> Unit): ImportedFile =
         ImportedFile(name = name, bytes = ByteArray(0), receiving = Reception(announcedSize, close = {}, copy, gate = companions), isCompanion = true)
     ```
     with `private val companions = Semaphore(COMPANIONS_AT_ONCE)` in the class and `private const val
     COMPANIONS_AT_ONCE = 4` beside `DISCARDED` (four keeps a slow disk busy without the memory: 4 × 320 KiB).
   - `Reception` gains a last constructor parameter `gate: Semaphore?` (`receive` passes `null`), and its job takes the
     permit around everything it does:
     ```kotlin
     private val job: Deferred<StagedFile> = scope.async {
         if (gate == null) staged(copy) else gate.withPermit { staged(copy) }
     }.also { job -> job.invokeOnCompletion { closeOnce() } }

     private suspend fun staged(copy: suspend (archive: ReceivedArchive) -> Unit): StagedFile {
         val archive = receiveImportArchive(announcedSize)
         try {
             copy(Counted(archive))
             return archive.finish()
         } catch (throwable: Throwable) {
             archive.abandon()
             throw throwable
         }
     }
     ```
     (`copy` stays a plain constructor parameter, read in the initializer; `staged` must be declared so the initializer
     can call it, which a member function always can.) Imports: `kotlinx.coroutines.sync.Semaphore`,
     `kotlinx.coroutines.sync.withPermit`.
   - The class KDoc's "its copy into the staging folder starts at once" gets ", a companion's once its turn comes
     ([receiveCompanion])".
   - No deadlock: a permit is held only by a running reception, which ends by itself (or by `discard`) whatever any
     awaiter does, and the copy needs nothing an awaiter holds (`ImportWork.received` holds no lock while it awaits), so
     every waiter gets its turn in a bounded time whatever order they are awaited in. The semaphore is fair, so they run
     roughly in the order they were made (`Dispatchers.Main.immediate`), which is also the order `ImportWork` awaits them.
   - A reception discarded while it waits: `job.cancel()` ends its `acquire` without a permit taken (kotlinx's
     semaphore hands a cancelled waiter's place on), `invokeOnCompletion` and `discard` both reach `closeOnce`, which runs
     `close` once, and `job.isCancelled` keeps `discard` from deleting anything, since nothing was staged.
2. **`FilesBesideSong.kt`** (60 lines): rename the private extension `ArchiveReceiver.receiveCompanion(file: File)` to
   `ArchiveReceiver.companionOf(file: File)` (a member of the same name would otherwise be what `receiver::receiveCompanion`
   means), calling the new member:
   ```kotlin
   /** Opened only once its turn comes, see [ArchiveReceiver.receiveCompanion]. */
   private fun ArchiveReceiver.companionOf(file: File) = receiveCompanion(name = file.name, announcedSize = file.length()) { copy ->
       Files.newInputStream(file.toPath()).use { it.copyInto(copy, expectedSize = file.length()) }
   }
   ```
   and `withFilesBesideSongs` calls `receiver.companionOf(file)` and `beside.map { receiver.companionOf(it) }`.
3. **`FilePicker.wasmJs.kt`** (484 lines, near the 500 limit: this step must not add lines), in `toImportedFiles`:
   ```kotlin
   receiver.receive(name = imported.name, announcedSize = size) { archive -> archive.take(file = PickedFile(file), size = size) {} }.copy(isCompanion = true)
   ```
   becomes
   ```kotlin
   receiver.receiveCompanion(name = imported.name, announcedSize = size) { archive -> archive.take(file = PickedFile(file), size = size) {} }
   ```
4. **`ImportWork.kt`** (`presentation/state`, 456 lines; no line added): both loops that discard a batch's receptions,
   `receptions.forEach { it.discard() }` in `settle` and in `received`'s `catch`, become
   `receptions.asReversed().forEach { it.discard() }`, and the one in `received` gets the comment
   `// Last first: a running one discarded first would hand its turn to a waiting one, only for its copy to be deleted.`
   Discarding in the order made, each running reception's cancel frees a permit the next waiter takes at once (its
   `discard` has not come yet), so cancelling 3,000 waiting companions would open, copy, and delete nearly all of them,
   and the loading screen, which stays until every discard has ended, would wait as long as the whole reception. Last
   first, every waiter is cancelled before any permit is freed. Receiving is not otherwise order-dependent.
5. **`ui/platform/CLAUDE.md`**, the "Arriving archives" bullet: after "the file handed over as
   `ImportedFile.receiving`." add "A file only a song names (`receiveCompanion`) waits its turn first, four at a time
   across the app, before its request is opened." The file is past its package word budget (a note, not a failure):
   pay for the sentence by tightening the same bullet, rules kept.

Out of scope: archives found in a folder walk still open their stream at once (`receiveStream` in `readAsImportedFiles`),
which a folder of thousands of zips would hit; nobody keeps a library that way, and Android's grants need the stream
opened while valid. The same holds for the recordings Android and iOS stage as companions through
`ImportIntake.Decision.StageCompanion` (`ImportLimits.kt`, `stage()?.copy(isCompanion = true)`): each is a file the
user picked, its stream opened while the grant is valid, so they keep `receive`.

## Tests

In `ArchiveCopyTest.kt` (276 lines), beside `the desktop intake finds the files a song names beside it and nothing
outside its folder`, add `the desktop intake receives the files beside songs a few at a time`. It needs its own
receiver on a test dispatcher, so that which receptions are open is decided by order rather than by timing:

```kotlin
@Test
fun `the desktop intake receives the files beside songs a few at a time`() = runTest {
    val open = AtomicInteger()
    val mostOpen = AtomicInteger()
    val receiver = ArchiveReceiver(
        scope = ApplicationScope(CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))),
        receiveImportArchive = object : ReceiveImportArchiveUseCase {
            override suspend fun invoke(announcedSize: Long?): ReceivedArchive {
                mostOpen.accumulateAndGet(open.incrementAndGet()) { a, b -> maxOf(a, b) }
                return CountedArchive(onEnd = { open.decrementAndGet() })   // a small ReceivedArchive keeping its bytes,
            }                                                               // calling onEnd from finish and abandon
        },
        deleteImportStaging = object : DeleteImportStagingUseCase { override suspend fun invoke(files: Collection<StagedFile>) = Unit },
    )
    val folder = Files.createTempDirectory("campfire-intake").toFile().apply { deleteOnExit() }
    val songs = (1..40).map { index ->
        folder.resolve("p$index.png").writeBytes(bytes(600 + index))
        folder.resolve("s$index.cho").apply { writeText("{title: S$index}\n{image: src=p$index.png}\n") }
    }

    val files = songs.map { it.absolutePath }.readAsImportedFiles(receiver = receiver)
    val received = files.mapNotNull { it.receiving }.map { it.await() }

    assertEquals(40, received.size)
    assertTrue(mostOpen.get() <= 4, "${mostOpen.get()} received at once")
}
```

Write `CountedArchive` as a private inner class beside `MemoryArchive` (or extend `MemoryArchive` with an `onEnd`
parameter); keep the bytes so the test can also check one picture's content. Why it is deterministic: the intake makes
all 40 receptions before the test dispatcher runs any; without the gate each one opens its archive and suspends into
`Dispatchers.IO` before the next starts, so `mostOpen` reaches 40; with it, no fifth can open before one of four ends.
Run it once without the fix and see it fail (report that only in the lane report). No clock and no heap figure is
compared. `kotlinx-coroutines-test` is already on every test source set (`gradle/build-logic`); imports needed:
`StandardTestDispatcher`, `runTest`, `java.util.concurrent.atomic.AtomicInteger`.

Add beside it `a companion discarded while it waits for its turn opens nothing`, on a receiver built the same way
(counting every `receiveImportArchive` call in `opened`): eight `receiver.receiveCompanion(name = "p$it.png",
announcedSize = 1) { awaitCancellation() }`, then `testScheduler.runCurrent()`, then `assertEquals(4, opened.get())`;
discard all eight last first (`asReversed().forEach { it.receiving!!.discard() }`), `runCurrent()` again, and
`assertEquals(4, opened.get())`: no waiter was ever let in, and every `discard` returned (none hangs on a waiter).
Without the gate the first assertion sees 8. Imports: `awaitCancellation`, `kotlinx.coroutines.test.runCurrent`
(as an extension of `TestScope`, or `testScheduler.runCurrent()`).

The existing tests of the file must pass unchanged (they go through `receive`, which is ungated).
