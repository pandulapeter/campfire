# Carry out an answered deletion question before asking the other one

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all (the missing folder half: Android, iOS, and desktop)
**Files:** `data/sync/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/data/sync/implementation/run/{SyncEngine.kt,PassListing.kt,RunDeletions.kt,SyncRun.kt,DeletionGuard.kt,CLAUDE.md}`, `data/model/src/commonMain/kotlin/com/pandulapeter/campfire/data/model/sync/SyncState.kt` (KDoc only), `data/sync/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/data/sync/implementation/{SyncRepositoryImplTest.kt,run/SyncEngineDeletionGuardTest.kt}`
**Challenged:** amended — carrying out every answer except the other side's deletions let later runs delete files nobody was asked about; only an answer about this device is now carried out ahead of a question, only where a missing folder keeps that question asked, and a second cause of the same loop is fixed

## Problem

An answer waives the guard of its own direction for one run, and `SyncEngine.synchronize` returns the other direction's
question before anything of the plan is applied. Where both are due, the two questions alternate for ever and sync stays
stuck. Nothing is deleted or lost, but the user's answer is never carried out. Two states get there, both proved:

1. **A missing folder.** Another device deleted 12 of 20 songs, and this device's `setlists` folder is missing, which always
   asks. "Delete here" or "keep and upload" stops at the setlist question; answering that stops at the songs again.
2. **An answer that shrinks what the guard counts by.** `preparePass` forgets the index entries of the files a `KEEP_*` answer
   is about, and `RunDeletions` counts the other side's deletions out of what is left. 16 of 30 songs are gone from the
   folder, and 8 others were deleted here (which alone asks nothing): `KEEP_AND_UPLOAD` then asks about "8 of 14",
   `DELETE_REMOTELY` asks about the 16 again, and the only answer that ends it deletes the 16 songs the user wants to keep.

## Fix

**1. Count by the index as it was before the answer.** `PreparedPass` gets `knownKeys`: the keys of the index less
`unreadable`, taken in `preparePass` after the too large and unstorable entries are dropped and before the two `KEEP_*` blocks.
`RunDeletions.check` adds those to `known` instead of `planningIndex.keys`. An answer then never raises a question
that an `ASK` run would not, and two questions that are both about proportions cannot be due at once: no file is missing
on both sides, so only one side can exceed half.

**2. Carry out an answer about this device where the question left is about a missing folder.** When `runDeletions.check`
answers a question, and

```kotlin
deletionPolicy.waivesLocalGuard && plan.any { it is SyncOperation.DeleteRemote && it.key.kind in missingFolders }
```

apply the plan without any `DeleteRemote` (content files included), then return the question. Every other question returns
before anything moves, as now. The filter is made from the finished plan, never before planning, since the planner's
rename and content file rules look at both sides' deletions.

- **The missing folders have to be in every index that apply reports.** `SyncIndexDocument.of` leaves `missingFolders` out, and
  `SyncRunner` puts them back only once the question is returned. A run that is stopped, killed, or failed by the network
  in between would save an index without them, and a download or a save in that folder makes it again, so the next `ASK` run
  deletes the remaining setlists from the cloud without a word (proved). Give `SyncPass` a `missingFolders` set, and have the
  snapshot in `apply` copy its ids into the document.
- That set is the question's folders in this apply, and empty in an ordinary one: remembered there, an interrupted first
  sync would ask about the next setlist deleted on purpose.
- Build the `SyncPass` once, for both cases. `SyncEngine.kt` is at 459 lines of 500.

**Do not** make it symmetrical, with an answer about the cloud carried out ahead of the question about this device. Nothing
remembers that question but the proportion, which the applied downloads and uploads dilute: with 12 of 23 files
in question and 10 new songs in the folder, the next automatic run deleted the 12 songs here while the question was still open
(proved). Leaving the new files out instead is no better: a rename is a new file and a deletion, so the old name would leave
the folder before the new one arrived. The symmetry is not needed either: the question about this device is always asked first,
so answering in the order the app asks always ends.

`DeletionGuard`'s KDoc ("a run that would empty both sides asks twice, once per run"), `SyncDeletionPolicy`'s,
`SyncOutcome.DeletionsNeedConfirmation`'s and `SyncEngine.Result.DeletionsNeedConfirmation`'s ("stopped before anything moved",
"Nothing moved"), and `run/CLAUDE.md`'s "An answer waives its own direction only" then say this.

## Tests

In `SyncRepositoryImplTest`, with `FakeLibraryFileLocalSource.missingFolders`: 20 songs and a setlist in the index, songs 1 to
12 gone from the folder, the `setlists` folder missing here. Of the four tests below, see the first three fail without the fix;
the last passes today and has to stay so.

- `ASK` moves nothing; `DELETE_LOCALLY` leaves 8 songs here, the setlist in the folder, and the setlist question open;
  `KEEP_AND_DOWNLOAD` completes with 8 songs and the setlist on both sides.
- `KEEP_AND_UPLOAD` fails with a `SyncNetworkException` on the last upload, after others were recorded; then the folder is there
  again (`missingFolders = emptySet()`) with another setlist saved in it. The next `ASK` run asks about the cloud, and the
  first setlist is still in the folder. This one fails with the fix but without `SyncPass.missingFolders`.

In `SyncEngineDeletionGuardTest`:

- The 16 and 8 of 30 songs above: `KEEP_AND_UPLOAD` completes with 22 songs on both sides.
- 12 of 20 songs gone from the folder and 10 new ones in it, and the `setlists` folder missing here. `DELETE_REMOTELY`
  moves nothing and asks about this device 12 of 21, and so does the `ASK` run after it. (This guards against the
  symmetrical version; make the setlist part of the index.)
