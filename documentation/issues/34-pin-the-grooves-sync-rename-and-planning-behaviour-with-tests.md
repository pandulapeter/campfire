# Pin the grooves' sync, rename, and planning behaviour with tests, and keep the groove and setlist storage in step

**Kind:** tests  ·  **Severity:** low  ·  **Platforms:** all
**Files:**
`data/sync/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/data/sync/implementation/TwoDeviceSyncTest.kt`,
`data/source/local/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/data/source/local/implementation/source/GrooveLocalSourceImplTest.kt`,
`domain/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/domain/implementation/importing/ImportGroovesTest.kt`,
`domain/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/domain/implementation/importing/PrepareImportUseCaseImplTest.kt` (only if the unreadable-library case is easier there)
**Challenged:** amended — the last test cannot use `ImportGroovesTest`'s own `plan(...)` helper (it always passes `repository.loadGroovesIfNeeded()`); the existing groove sync case's setup is named.

Tests only. No test is `@Ignore`d: a new test that fails on a real defect means this plan fixes that defect too, in its
own commit before the test's, or stops and goes to the owner where the fix is not obvious.

Left out on purpose: the export-then-import round trip (plan 30 adds it), the rename race (plan 31), the deletion
guard (plan 32), and what the review's fixer committed (`GrooveLocalSourceImplTest`'s `a groove that cannot be read is
left out and the rest are listed`, and the numbering of the second of two same-named grooves of one import batch in
`GroovePlanner`).

## Problem

The groove collection was built on the setlist one (`GrooveLocalSourceImpl` beside `SetlistLocalSourceImpl`,
`GrooveRepositoryImpl` beside `SetlistRepositoryImpl`), and the two drifts this review found (one unreadable file
failing every groove, `BatchRead.Failed -> throw answer.cause`, and same-named batch grooves) were behaviours setlists
had and nothing pinned for grooves. Unpinned today:

- **Sync** (`TwoDeviceSyncTest` has one groove case, `a groove saved on one device reaches the other in its own folder
  and its deletion follows`, which covers create, edit, and delete only):
  - a groove renamed on one device (a rename is a delete plus a create to sync) reaching the other as one groove under
    the new name, no copy left under the old one;
  - a groove edited differently on both devices keeping both versions (the ` (2)` conflict copy), never merged;
  - a groove edited on one device and deleted on the other coming back on both (an edit beats a deletion).
- **Local source** (`GrooveLocalSourceImplTest`):
  - a rename to a name differing only by case (`Folk` to `FOLK`) moves nothing: `GrooveLocalSourceImpl.renameGroove`'s
    `if (fileName.isNamed(desired) || (storedName != null && grooveFileName(storedName) == desired)) { return saveGroove(fileName, text) }`
    keeps `folk.groove` (a move reaches every synced device as a deletion and a new file);
  - a rename onto a name another groove holds is numbered
    (`fileStorage.uniqueName(StorageDirectory.GROOVES, desired, currentName = fileName)`): renaming `Folk` to `Waltz`
    beside `waltz.groove` gives `waltz_2.groove` and leaves `waltz.groove` untouched;
  - a file over `ImportLimits.MAX_TEXT_FILE_SIZE` is left out of `loadGrooves()` (logged, the rest listed), and
    `loadGroove` of it throws `LibraryStorageException`, as a setlist's does.
- **Planning when the library's grooves cannot be read** (`PrepareImportUseCaseImpl`:
  `libraryGrooves = if (grooveFiles.isEmpty()) emptyList() else grooveRepository.loadGroovesIfNeeded().orEmpty()`):
  every incoming groove is then planned `NEW` and written with `shouldReplace = false`, so `importGroove` numbers a
  taken name rather than overwriting it. Nothing pins that an unreadable library never leads to an overwrite.

**On the shared abstraction (finding 4 of the review, dropped):** after normalizing names, the two local sources share
only their skeletons (the listing filtered by name and size cap, the batch read, the one-file read with its cap, the
rename's `isNamed`/`uniqueName`/`moveFile` shape, the import's `uniqueName`, the sizes, the delete; about 35 lines of
112), and differ in substance everywhere else: a setlist is JSON decoded with a per-file catch, dated and written back
by `loadSetlist` (`toDatedModel`), deduplicated on save, and renamed from its model's title; a groove is text kept byte
for byte, named by its first style, and renamed from the stored file's style. The repositories already share
`LibraryListRepository`; what is left (`writing`, `refresh`, the deletions, `adoptImported`) is about 30 lines. The
import planners share nothing of substance (`ImportPlanner.planSetlists` follows song references; `GroovePlanner`
compares styles). A parameterized "library document collection" would cost more to read than the copy, so the copy
stays, and the tests above pin the behaviours the two must share.

## Fix

Add the tests below. Each is expected to pass on the code as it stands (after plans 30 and 31, if they land first);
one that fails is a defect to fix first, in its own commit.

## Tests

- `TwoDeviceSyncTest` (beside the existing groove case, with its `SyncKey(kind = LibraryCollections.GROOVES, …)` keys
  and `devicesInStep()`):
  - `a renamed groove arrives on the other device as one groove`: A has `folk.groove` synced to B; A deletes it and
    writes the same bytes with the style renamed as `waltz.groove`; A then B sync: both hold `waltz.groove` alone, the
    cloud too (`assertEverywhere`, `assertConverges`), modelled on `a renamed song arrives on the other device as one
    song`.
  - (Setup: put the groove in the start with `devicesInStep(extra = mapOf(groove to bytes))`, and expect `sharedContents() + (...)` in `assertEverywhere`, as the existing case does.)
  - `a groove edited differently on both devices gets one conflict copy everywhere`: modelled on the setlist's `a
    setlist edited differently on both devices gets a conflict copy rather than a merge`; both versions kept, one under
    `folk.groove`, the other under `folk (2).groove`, on both devices.
  - `an edit on one device beats a deletion of the same groove on the other`: modelled on the song's case of that name;
    the edited groove is back on both.
- `GrooveLocalSourceImplTest`:
  - `a rename that only changes case moves nothing`: create `Folk`, rename with the text of `FOLK`: the file is still
    `folk.groove`, holding the new text, and the listing is that one file.
  - `a rename onto a taken name is numbered and leaves the other groove alone`.
  - `a groove past the text limit is left out of the list and refused alone`: write a file of
    `MAX_TEXT_FILE_SIZE + 1` bytes beside a small groove (the in-memory storage holds it; keep the size check honest by
    writing that many bytes once).
- `ImportGroovesTest`: `an import whose library grooves could not be read numbers a taken name rather than replacing it`:
  plan by calling `GroovePlanner.plan(files, emptyList(), repository::parseGroove) {}` directly (the file's `plan(...)` helper
  reads the repository's grooves, so it cannot say "unreadable"), with `libraryGrooves = emptyList()` (what `.orEmpty()` gives for an unreadable library) against a repository
  already holding a different `folk_strum.groove`; write; the library holds both, the incoming one as
  `folk_strum_2.groove`, the old one byte for byte.

**`SyncSimulationTest`: grooves are not added (recommended).** The simulation draws every choice from one `Random(seed)`
(`SyncSimulation.newName`: `if (random.nextInt(4) == 0) SETLISTS else SONGS`, and `save` draws pictures only for songs),
so any new draw for a groove shifts every later draw, and every seed then plays another scenario: the seeds the Google
Drive plan records by number (`documentation/plans/google-drive-sync.md`, 13092, 16777, 31600, 31953 among them, after
the fix in f6f512872 had already shifted them once) would stop reproducing. A separate `Random` for groove choices
does not avoid it either, since a groove picked in place of a song or setlist skips the main stream's draws for that
save. And grooves add nothing the simulation does not already exercise: to the engine they are a `DOCUMENT` collection
with no references and no conflict policy, which is setlists minus their day policy. If the owner wants them anyway:
a constructor flag `withGrooves` (default false), on only in a new test class with its own seed list, so the recorded
seeds keep their scenarios.
