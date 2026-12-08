# Judge a run's deletions per collection too, so that grooves (or setlists) cannot dilute the deletion guard

**Kind:** bug (guard weakened; decision needed)  ·  **Severity:** medium  ·  **Platforms:** all
**Files:**
`data/sync/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/data/sync/implementation/run/DeletionGuard.kt`,
`data/sync/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/data/sync/implementation/run/RunDeletions.kt`,
`data/sync/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/data/sync/implementation/run/CLAUDE.md`,
`data/sync/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/data/sync/implementation/run/DeletionGuardTest.kt`,
`data/sync/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/data/sync/implementation/run/SyncEngineDeletionGuardTest.kt`,
`data/sync/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/data/sync/implementation/SyncSimulation.kt` (its `checkGuard` oracle),
`data/sync/implementation/CLAUDE.md` (the Collections seam line), `CLAUDE.md` (root, Sync and sharing: "a run that would
delete most of the library on either side stops and asks")

**Decision:** this changes guard semantics the owner settled in the first review ("threshold, stop and ask"). Awaiting
the owner; the recommended option is below.
**Challenged:** amended — the rule's cost in ordinary use is now stated (a device following a tidy-up or renames of five
**Decided** (owner, 2026-12-08): (A) the guard also judges each collection: more than half of one collection and at least five of its files stops and asks.
or more setlists or grooves is asked, which the plan called quiet) and pinned by a test, the still-open simulation seed
31953 is checked before and after, and the per-collection counts are said to need no gate of their own.

## Problem

The guard counts every `DOCUMENT` collection together (`DeletionGuard.check`, called from `RunDeletions.check`):

```kotlin
known += knownKeys.filter { it.kind.isDocument }.map { it.folded() }
plan.filter { it.key.kind.isDocument }.forEach { operation -> … local += … / remote += … }
return DeletionGuard.check(localDeletions = local.size, remoteDeletions = remote.size, indexSize = known.size, …)
```

and asks where

```kotlin
internal fun Int.isTooManyToDeleteOutOf(total: Int) =
    this > 0 && (this == total || (this >= MIN_DELETIONS_TO_ASK && this * 2 > total))   // MIN_DELETIONS_TO_ASK = 5
```

Grooves are a third `DOCUMENT` collection (`LibraryCollections.GROOVES`, `role = DOCUMENT`; step 8 of
`documentation/plans/backing-track.md`: "It counts in the deletion guard"), so they enlarge `total`. A library of 10
songs and 12 grooves whose `songs/` folder is **emptied** (every file deleted in the Dropbox web UI, a file manager, or
a sync client gone wrong, the folder itself left) loses 10 of 22 on one side: `10 * 2 > 22` is false and `10 != 22`, so
no question; every song is deleted on every device. The same held between songs and setlists before grooves (10 songs
and 11 setlists), and grooves make it likelier.

A **removed** folder is covered separately and stays so: `SyncEngine` asks before any remote deletion of what a
collection's missing folder held,

```kotlin
val deletesWhatMissingFoldersHeld = plan.any { it is SyncOperation.DeleteRemote && it.key.kind in missingFolders }
… isLocalFolderLost = local.none { it.key.kind.isDocument } || deletesWhatMissingFoldersHeld,
```

but only for this device's folders (a folder missing in the cloud lists as an empty one), and never for one emptied
file by file (`run/CLAUDE.md`: "the app never removes one, so a folder emptied file by file does not ask").

## Fix

**Recommended (per collection, in addition to the whole):** a side's deletions ask where they are too many of the whole
index, as now, **or** too many of any one document collection's part of it by the proportional rule alone
(`count >= MIN_DELETIONS_TO_ASK && count * 2 > collectionTotal`). The "all of it" clause stays whole-index only:
applied per collection it would ask every time someone deletes their only groove or their two setlists. So with
`MIN_DELETIONS_TO_ASK = 5`, a collection of fewer than five files never asks by itself (as a library of fewer than five
documents never asked by proportion), and tidying up a collection of fewer than five files stays quiet.

**What the rule costs, traced (the owner decides on this, not on the scenario above alone).** A run now asks where
five or more files, more than half of one collection, are gone on one side, though they are few of the library:

- **Asked, and was not before:** 6 of 8 setlists (or grooves) deleted on the phone, one by one, each run there seeing
  one or two (no question, as now); the tablet, opened later, sees all six gone from the folder in one run and asks
  "6 of your 250 synced files are gone from the cloud folder. Delete them here too, or keep them and upload them
  again?". The same on the phone itself where it was offline meanwhile (the other question). The same for **renames**,
  which reach sync as a deletion and a new file: 5 of 8 grooves renamed on the Backing screen ask on every other
  device, and "Keep them and upload" there brings the old names back as copies. Songs behave as they did before
  setlists and grooves stood beside them (5 of 8 songs asked then too).
- **The sentence keeps the whole library's numbers** ("6 of your 250"), which is true but does not say why it asks. A
  sentence of the collection's own ("6 of your 8 setlists") would need the collection named to the user in every
  language and by the engine, which names none; not built. If the owner finds "6 of your 250" too odd, that is the
  alternative below, not a new string.
- **Not asked (traced):** fewer than five of a collection (3 of 4 setlists; `setlists deleted one by one are deleted
  from the cloud without asking` stays); Delete library (its run starts with the answer given, and the other devices
  were already asked by the whole rule); a library moved to another service and a first sync after a reinstall (no
  index, so no deletions: a deletion is always of an index entry, so a collection's count never exceeds its part of
  the index and needs no `total > 0` gate beyond the existing `indexSize > 0`); a `grooves/` folder missing on this
  device (the missing-folder rule, unchanged) or unknown to an older version (it lists and indexes no groove, so it
  deletes none).
- **Both providers:** the guard sits above `SyncProvider`; Drive's wrong listings are taken out of the plan before the
  guard counts (`withoutDeletionsTheFolderDenies`), per collection as for the whole.

1. `RunDeletions` keeps its three sets, and passes the guard per-collection counts as well:
   `knownBy = known.groupingBy { it.kind }.eachCount()`, likewise `localBy` and `remoteBy`.
2. `DeletionGuard.check(localDeletions, remoteDeletions, indexSize, …)` gains
   `localByCollection: Map<SyncCollection, Int>`, `remoteByCollection: Map<SyncCollection, Int>`, and
   `indexSizeByCollection: Map<SyncCollection, Int>` (no defaults on the production call; give the test helper its own).
   A side is due where `count.isTooManyToDeleteOutOf(indexSize) || byCollection.any { (kind, n) -> n.isTooManyOfPart(indexSizeByCollection[kind] ?: 0) }`
   with `fun Int.isTooManyOfPart(total: Int) = this >= MIN_DELETIONS_TO_ASK && this * 2 > total`. The question keeps
   the whole side's `count` and the whole index's `total`, so `DeletionsNeedConfirmation`, `SyncOutcome`, the
   Settings sentence (`settings_sync_deletions_pending`: "%1$d of your %2$d synced files…"), and the log line are
   unchanged.
3. The engine stays collection-agnostic (no song, setlist, or groove named in `run/`), so the sync-library extraction
   is untouched: it groups by `SyncKey.kind` only.
4. The `check(plan, planningIndexSize, …)` overload is used by `DeletionGuardTest` alone (production calls go through
   `RunDeletions`): move its tests onto the count overload, or have the overload take the planning index's keys
   (`Set<SyncKey>`) so it can count per collection; do not keep a test-only overload that cannot.
5. Docs: `run/CLAUDE.md`'s Deletion guard bullet ("exceed half the index (at least `MIN_DELETIONS_TO_ASK`) or are all of
   it") gains "or exceed half of one document collection's part of it (at least `MIN_DELETIONS_TO_ASK`)", with the
   one-sentence why (a large collection beside the one emptied would hide it); `data/sync/implementation/CLAUDE.md`'s
   Collections line ("`DOCUMENT`s are counted by the deletion guard") adds "each collection on its own too"; the root
   `CLAUDE.md` rule reads "a run that would delete most of the library, or of its songs, setlists, or grooves, on either
   side stops and asks".

**Alternative (not recommended): leave grooves out of the count only** (a `SyncCollection` flag such as
`isGuarded = false`, or `GROOVES` with a role the guard skips). Restores the pre-groove balance, but songs beside many
setlists stay exposed exactly as before, and an emptied `grooves/` folder then never asks at all. It is the smaller
change (one flag, one filter in `RunDeletions`) if the owner wants the settled rule untouched for songs and setlists.

**Effect on the simulation:** the per-collection rule asks in some runs the whole rule let through (songs beside
setlists), and the simulation answers a question with a random draw (`answers(device, direction)`), so some seeds now
play out differently. The fixed seeds (`SyncSimulationTest`: 1,000 on the fake cloud, 300 on Drive) still have to
pass; a fixed seed that now fails is a defect of the engine or of the oracle to diagnose, never a seed to swap. The
scenarios the Google Drive plan records by seed number (`documentation/plans/google-drive-sync.md`,
"Open questions, 2026-12-08": 13092, 16777, 31600, 31953, …) may no longer reproduce (plan 34 keeps grooves out of the simulation for exactly this reason; this
plan is the one shift accepted, since the guard cannot change without it). **Seed 31953 of the Dropbox-like simulation
is still open and failing** ("loses a picture", not traced further): run it before the change (it fails) and after; if
it no longer fails it is not fixed, its scenario is gone, so say so in that open question with the last commit it
reproduces at, rather than leave a seed number that passes. Then run 1 to 50,000 by hand on both clouds, and add one
line to that plan's open questions saying from which commit the recorded seeds predate this change.

## Tests

Every existing test keeps its expectation; traced:

- `DeletionGuardTest` — all of its cases use one collection (`key()` is always `LibraryCollections.SONGS`), where the
  per-collection rule equals the whole one: `four local deletions of eight go ahead`, `five local deletions of nine
  ask`, `tidying up most of a small library goes ahead`, `exactly half is not more than half`, `the whole index asks
  however small it is`, `no deletions and no index go ahead`, `the cloud folder is guarded the same way`, `an empty
  library folder asks before a single remote deletion`, `an empty library folder with nothing to delete in the cloud
  goes ahead`, `this device is asked about first`, `an answer waives the guard of its own direction only`. Its private
  `check` helper changes with step 4.
- `SyncEngineDeletionGuardTest` — the songs-only cases are unchanged. Mixed ones: `a missing setlists folder stops a run
  that would delete its few setlists from the cloud` (asks by the missing folder; still 2 of 22); `setlists deleted one
  by one are deleted from the cloud without asking` (2 of 2 setlists, under `MIN_DELETIONS_TO_ASK`: still no question);
  `a missing folder the index knows no file of asks nothing` and `a song deleted beside a missing folder whose files are
  gone from the cloud too asks nothing` (1 deletion: unchanged); `an answer about the cloud folder moves nothing while
  the question about this device is open` (12 of 20 songs, 12 of 21 overall: asks either way, same question).
- `TwoDeviceSyncTest.a device that sees most of the library deleted elsewhere asks before following`, `SyncRepositoryImplTest`,
  and `SyncRunSchedulerTest` cases: songs only, unchanged.
- `SyncSimulation.checkGuard` (the oracle) stays valid, since the guard only grows stricter; tighten it to the same
  per-collection rule so the simulation checks the new promise.

New:

- `DeletionGuardTest`: 10 songs and 12 grooves known, the 10 songs deleted locally asks (`count = 10, total = 22`), and
  remotely the same; 4 of 4 grooves beside 20 songs deleted goes ahead (under the minimum); 6 of 10 grooves beside 30
  songs asks.
- `SyncEngineDeletionGuardTest`: `an emptied songs folder beside many grooves stops and asks` — a library of 10 songs
  and 12 grooves, this device's songs gone (the folder there, empty): the run returns `DeletionsNeedConfirmation(count =
  10, total = 22, direction = REMOTE)` and the cloud still holds every song. Seen failing before the fix.
- `SyncEngineDeletionGuardTest`: `most of a small collection deleted elsewhere asks on the device that follows` — 30
  songs and 6 setlists in step, 5 of the setlists gone from the cloud: `DeletionsNeedConfirmation(count = 5, total = 36,
  direction = LOCAL)`, and the same with 4 gone goes ahead. It pins the cost above as the rule's, so nobody reads it as
  a regression later.
