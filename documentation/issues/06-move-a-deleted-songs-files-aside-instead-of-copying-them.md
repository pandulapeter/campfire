<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# Move a deleted song's files aside instead of copying them

**Challenged:** amended — the shelf remembers a file before its move, and a failed move is retried through `mayHaveStrays`.

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** all but the web gain the room
**Files:** `data/source/local/api/.../ImageLocalSource.kt`, `data/source/local/implementation/.../source/ImageLocalSourceImpl.kt`, `data/repository/implementation/.../ImageRepositoryImpl.kt`, `FakeImageLocalSource.kt`, their tests

## Problem

What a deleted song or the open editor may need for an Undo is copied to the draft shelf before it is pruned
(`ImageRepositoryImpl.kt:469-478`). On a full device the copy throws, the whole prune ends in its `recovering`, and
nothing is deleted, not even files nobody holds. Deleting songs is what a user does to make room, and until a restart it
frees nothing, not even the files no Undo needs. A 50 MB attachment is also written a second time for no reason.

## Fix

- `ImageLocalSource.moveImage(from, name, to)`, over `FileStorage.moveInto`: a rename, needing no room. On the web it is
  still a copy and a deletion.
- The prune first deletes the files nothing holds, then moves the held ones, each recovering on its own (rethrowing
  `CancellationException`): one that cannot be moved stays in the library, is logged by class name, and leaves
  `mayHaveStrays` true, so that the next finished read tries again. Never delete it instead: Undo would bring back a song
  without its picture.
- `prunedToDraft` takes the name **before** the move: a move can fail with the file already on the shelf (iOS marking it
  for the backup after the rename, the web deleting the original after the copy), and `clearDraftImages` would then delete
  the only copy.
- A file the draft shelf has already is deleted from the library as now.

What a deleted song named still takes its space on the draft shelf until the next launch, as designed.

The log line and `_changes` count only what left the library.

## Tests

`ImageRepositoryImplTest`: with a fake whose move of one name throws, the unheld files and the other held one are gone,
that one is still in the library, and a second finished read of the same songs moves it; one whose move throws after the
file arrived survives `clearDraftImages`. A held picture is readable from the draft shelf
after the prune. `FileStorageContractTest` covers `moveInto` already.
