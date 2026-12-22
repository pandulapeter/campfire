<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# Read a deleted song's text under the lock that deletes it

**Challenged:** sound

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `data/repository/api/.../SongRepository.kt`, `data/repository/implementation/.../SongRepositoryImpl.kt`, `domain/implementation/.../songs/DeleteSongUseCaseImpl.kt`, the fakes implementing `SongRepository`, their tests

## Problem

```kotlin
// DeleteSongUseCaseImpl.kt:51
val text = songContentRepository.loadSongContent(fileName, useCache = false)?.text
if (text != null) imageRepository.keepForUndo(libraryFilesNamedBy(text))
songRepository.deleteSong(fileName)
```

The text is read outside `LibraryFileLock`, which `deleteSong` then waits for. A sync run downloading a newer version of
that song holds the lock in between: the newer file is deleted, and Undo brings the older text back, which the next run
uploads as the user's. `SetlistRepositoryImpl.deleteSetlist` reads under its lock for this reason.

## Fix

`SongRepository.deleteSong(fileName: String, onBeforeDeletion: (text: String) -> Unit): String?`: under the lock and the
`NonCancellable` it already has, read the file through `songLocalSource`, call back with its text, delete, and return the
text. The callback comes before the deletion because `keepForUndo` must hold the pictures before the list changes and a
prune can start; it only updates a `StateFlow`, so it may run under the lock. The use case passes
`{ imageRepository.keepForUndo(libraryFilesNamedBy(it)) }` and drops its `SongContentRepository`.

A file that cannot be read must still be deletable, with no Undo, as now: a read that fails gives a null text, no
callback, and a log line, and never a failed deletion. `CancellationException` is rethrown.

## Tests

`SongRepositoryImplTest`: a file replaced while the deletion waits for the lock is returned with its **new** text; an
unreadable file is deleted and returns null; the callback runs while the file is still there.
`SongReferencesTest` follows the signature.
