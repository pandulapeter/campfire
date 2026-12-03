<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Read whether a staging request is live under a lock of its own, so that a write never finds a live request deleted

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all (seen on the desktop)
**Files:**
`data/source/local/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/data/source/local/implementation/staging/ImportStaging.kt`,
`data/source/local/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/data/source/local/implementation/source/StreamingArchiveUnpack.kt`,
`data/source/local/implementation/src/desktopTest/kotlin/com/pandulapeter/campfire/data/source/local/implementation/staging/ImportStagingTest.kt`;
read, not changed: `staging/StagingSink.kt` and `data/source/local/implementation/CLAUDE.md` (its `staging/` section
says nothing about how liveness is read, so it stays as it is)
**Challenged:** amended — the stress test probed request 1, which `HashMap.resize` moves first, leaving a window of
nanoseconds; it now cycles through 50,000 requests made before the burst, so a read during the one resize the burst
crosses lands in buckets not yet moved; its imports named. The fix itself held (lock order, every caller suspending,
the `catch` in `nested`, the hot path, `deleteRequest`'s promise).

## Problem

Seen twice in ten live runs of 3,000 companions (plan 01's setup): one picture's reception failed with "The request
was deleted.", so `ImportWork.receivedFile` filed it as unread, the plan listed it among the skipped files, and its
song was imported naming a picture the library lacks. Nothing had deleted that request.

`StagingSink.write` and `take` (`staging/StagingSink.kt`) check liveness on every write:

```kotlin
check(staging.isLive(request)) { "The request was deleted." }
```

and `ImportStaging.isLive` reads the set with no lock:

```kotlin
private val liveRequests = mutableSetOf<Long>()
…
internal fun isLive(request: StagingRequest) = request.id in liveRequests
```

while `newRequest` and `deleteRequest` change it under the `files` mutex, on other threads:

```kotlin
suspend fun newRequest(): StagingRequest = files.withLock {
    StagingRequest(++lastNumber).also { liveRequests += it.id }
}
…
suspend fun deleteRequest(request: StagingRequest) = withContext(NonCancellable) {
    files.withLock {
        liveRequests -= request.id
        …
```

On the JVM `mutableSetOf` is a `LinkedHashSet` over a `HashMap`, whose `resize` publishes the new, still empty table
before moving the entries into it, so a `contains` on another thread during a resize can answer false for a live id.
Writes run on `Dispatchers.IO` (`copyInto`), new requests on the `ApplicationScope`'s main dispatcher, so with
thousands of receptions the two overlap. **This cause is inferred, not proven**: it fits the symptom and the
frequency, and nothing else in the code deletes a live request without its reception failing first.

`StreamingArchiveUnpack.kt` calls `isLive` too, from a non-suspending private extension used in a `catch` of a
suspending function:

```kotlin
private fun Exception.isNotTheArchives() =
    this is StagingRefusedException || this is LibraryStorageException || isOutOfSpace() || !staging.isLive(request)
```

Every other read of state the `files` mutex guards in `ImportStaging` (`lastNumber`, `unpackedFiles`, `movedFiles`, and
the other reads of `liveRequests` in `open`, `requireLiveLocked`, `deleteRequestsOf`, and `requestOf`) already runs
under `files`; `isLive` is the only unlocked one. (`StagingLedger` has its own mutex.)

Plan 01 makes this rarer (four receptions at a time instead of thousands) but does not remove it: requests are still
added while other ones write.

## Fix

Options:

- **(a) Take `files` in `isLive`** (making it `suspend`). No caller of `isLive` holds `files` (the Mutex is not
  reentrant, so that would deadlock), but `files` is held across long work: `moveOut` writes a whole file on the web,
  `deleteRequest` lists the staging folder and deletes a request's files, and settling an import of 3,000 companions
  runs 3,000 of those. Every 256 KiB write of every other import would wait behind them.
- **(b) A lock-free immutable snapshot**, `kotlin.concurrent.atomics.AtomicReference<Set<Long>>` swapped under `files`
  (`ArchiveReceiver` already uses that package in common code). Reads cost nothing, but every new request copies the
  live set: N live requests cost N²/2 insertions, 4.5 million for 3,000 and 50 million for 10,000
  (`MAX_FOLDER_ENTRIES`), on the main thread, where `newRequest` runs. Kotlin's standard library has no persistent set
  and the module has no `kotlinx-collections-immutable`.
- **(c) A small mutex of its own for the set**, held only to add to, remove from, or read it, never across a storage
  call; an uncontended `Mutex` is one compare-and-set per 256 KiB written.

**Recommended: (c)**, cheapest at every size and the smallest change.

In `ImportStaging.kt` (333 lines):

```kotlin
private val files = Mutex()

/** Held only to change or read [liveRequests], never across a storage call, since every write of a sink asks [isLive]. */
private val live = Mutex()
private var lastNumber = 0L

/** Changed under both [files] and [live], so read under either. */
private val liveRequests = mutableSetOf<Long>()
```

- `newRequest`: `StagingRequest(++lastNumber).also { request -> live.withLock { liveRequests += request.id } }` (still
  inside `files.withLock`).
- `deleteRequest`: `live.withLock { liveRequests -= request.id }` in place of `liveRequests -= request.id` (still inside
  `files.withLock`).
- `internal suspend fun isLive(request: StagingRequest) = live.withLock { request.id in liveRequests }`.
- The other reads stay as they are: they hold `files`, which every change holds too. The lock order is always `files`
  then `live`, and `live` is never held while taking anything else, so no deadlock is possible.

`StagingSink.write` and `take` are already `suspend`, so their `check(staging.isLive(request))` compiles unchanged. In
`StreamingArchiveUnpack.kt` (377 lines) make the extension `private suspend fun Exception.isNotTheArchives()`; its one
caller, `nested`, is a `suspend` function calling it in a `catch`, which may suspend.

## Tests

No deterministic test exists: the race needs two threads to interleave inside `HashMap.resize`, which moves the old
table's buckets in index order after publishing the new, empty one. Probing one early request would almost never miss
(request 1 lies in bucket 1, moved first), so the reader cycles through 50,000 requests made beforehand, and the burst
of 100,000 more crosses the resize at 98,304 entries (131,072 buckets to 262,144), during which about half of the
probes lie in buckets not yet moved. A stress test on real threads compares no clock and fails, without the fix,
whenever the reader runs during that resize, which is likely but not certain. Add it to `ImportStagingTest.kt`
(371 lines):

```kotlin
@Test
fun `requests stay live while many others are made`() = runTest {
    val staging = ImportStaging(LimitedFileStorage(capacity = MIB), Logger.Standard)
    val made = List(50_000) { staging.newRequest() }

    val misses = withContext(Dispatchers.Default) {
        val adding = launch { repeat(100_000) { staging.newRequest() } }
        val reading = async {
            var count = 0
            var index = 0
            while (adding.isActive) if (!staging.isLive(made[index++ % made.size])) count++
            count
        }
        adding.join()
        reading.await()
    }

    assertEquals(0, misses)
}
```

Imports to add: `kotlinx.coroutines.Dispatchers`, `kotlinx.coroutines.withContext` (`async`, `launch`, and `runTest`
are there). It compiles with and without the fix (a call to `isLive` from the `async` block is in a suspending
context either way).

Run it a few times without the fix and say in the lane report how often it failed; if it never does, keep it anyway
(it pins the contract that liveness is safe to ask while requests are made) and say so. The existing tests of the file
must pass unchanged.
