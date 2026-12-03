<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# List a library file whose attributes cannot be read, so that sync never takes it for a deleted one

**Kind:** bug (data loss)  ·  **Severity:** high (rare trigger)  ·  **Platforms:** Android, desktop, iOS
**Challenged:** amended — iOS reads such a file as missing, so listing it changed nothing there: the read is fixed too;
an unreadable setlist, now listed, no longer fails the whole library export
**Files:** `JvmFileStorage.kt` and `FoundationFileStorage.kt` (`:data:source:local:implementation`, `storage/file`),
`FileStorage.kt` (KDoc of `list`), `JvmFileStorageTest.kt`, `SyncEngineUnreadableFileTest.kt`
(`:data:sync:implementation`), `IosFileStorageContractTest.kt`, `ExportLibraryUseCaseImpl.kt` and its test
(`:domain:implementation`), `data/source/local/implementation/CLAUDE.md`

## Problem

`JvmFileStorage.list`:

```kotlin
val attributes = try {
    Files.readAttributes(path, BasicFileAttributes::class.java)
} catch (_: IOException) {
    null
}
attributes?.takeIf { it.isRegularFile }?.let {
```

and `FoundationFileStorage.listedInfo`: `val values = resourceValuesForKeys(LISTED_KEYS, null) ?: return null`.

A file that is in the folder but whose attributes cannot be read (an I/O error, a damaged entry, a folder that can be
listed but not searched) is left out of the listing. `readLocalListing` (`data/sync`) therefore never tries the read that
would report it as unreadable, `SyncPlanner` finds it gone here and unchanged in the folder, and plans `DeleteRemote`.
A few such files stay under `DeletionGuard`, and every other device then deletes its copy. `ImageRepositoryImpl.prune`
trusts the same listing to know whether every song was read. `LibraryFileLocalSource.readLibraryFile`'s KDoc states the
rule this breaks: a file that is there and cannot be read must never be reported as missing.

iOS breaks it a second time: `FoundationFileStorage.readData` takes a failed read for a missing file where
`fileExistsAtPath` says false, which it also does for a file whose attributes cannot be read (checked on macOS: the read
fails with `NSFileReadNoPermissionError`, and `fileExistsAtPath` is false). Listed or not, the file would still be planned
as deleted.

## Fix

Keep the entry, with size 0 and date 0, unless the file is really gone:

- JVM: `NoSuchFileException` leaves the entry out, as today (a file deleted since, a dangling link). Any other
  `IOException` gives `StoredFileInfo(name, size = 0, lastModified = 0)`.
- iOS, `listedInfo`: pass an `NSError` pointer to `resourceValuesForKeys`; leave the entry out only where the error is
  `NSFileReadNoSuchFileError` (or `NSFileNoSuchFileError`), otherwise keep it the same way. Values without
  `NSURLIsDirectoryKey` keep the entry too; only one that says it is a directory is left out.
- iOS, `readData`: decide by the read's own `NSError` rather than by `fileExistsAtPath`. Null for those two errors, for
  `NSFileReadInvalidFileNameError` (a name too long for any file, null today), and for a directory; anything else throws.
  Reword its KDoc and the "Missing vs. failed" line in `CLAUDE.md`.
- `ExportLibraryUseCaseImpl`: a setlist whose `loadSetlistDocument` throws goes into `skipped`, as a song that cannot be
  read does (`CancellationException` rethrown). Today it fails the whole export, which such a setlist, left out of the
  listing until now, would start doing.
- `listForScan` and `readScan` already report such a file as `Failed`, so they do not change. The web drops only
  `NotFoundError` and does not change.

Nothing in `data/sync` changes: a song or setlist kept this way fails its read and becomes `unreadable`. A content file,
which the listing does not read, shows the hash `size:0`, reads as changed here, and its upload fails as one file's
failure or, where the bytes turn out to be readable, settles it. Do not throw from `list` instead: one bad entry would
then end every sync run and empty the setlists screen.

## Tests

- `JvmFileStorageTest`: in a directory whose permissions are `r--------` (skip where POSIX permissions are not supported,
  or where the attributes can still be read, as for root), `list` still names the file. Restore the permissions after.
- `SyncEngineUnreadableFileTest`: a content file in the index that is listed here with size 0 and whose read throws is
  neither deleted in the folder nor overwritten here.
- `IosFileStorageContractTest`: with the folder's permissions `r--------` (`platform.posix.chmod`), `readBytes` of a file
  in it throws `LibraryStorageException` rather than answering null. (`list` throws as a whole there, so only the read can
  be tested.) Restore the permissions after.
- `ExportLibraryUseCaseImplTest`: a setlist whose read throws is named as skipped and the rest is exported.
