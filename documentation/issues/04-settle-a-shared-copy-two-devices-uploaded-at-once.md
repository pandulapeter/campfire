<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# Settle a shared copy two devices uploaded at once within the run

**Challenged:** amended — one more listing inside the step replaces the follow-up run and the new outcome type.

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** all, mostly with Google Drive
**Files:** `data/sync/implementation/.../shared/SharedCopySync.kt`, `SharedCopySyncTest.kt`, `shared/CLAUDE.md`

## Problem

Two devices in front of the same change build and upload the same shared copy at once. The loser gets
`RemoteWriteResult.Conflict -> return false` (`SharedCopySync.kt:273`), which `SyncRunStep.run`'s `Boolean` can only
report as the step's failure: Settings then shows that shared links could not be updated until some later run, though the
copy in the folder is right.

## Fix

Inside `SharedCopySync.synchronize`, with no change to `SyncRunStep`, the runner, or the scheduler:

- `Pass.build` notes the entry as contested on a `Conflict` instead of answering false.
- After the loop, inside the same `try` (so that a failure still writes what was done), where anything is contested:
  `folder.list()` once, and a second `Pass` over the contested entries alone, with that listing's `sharedFiles`,
  `isListingCurrent = false` (it must never mark a copy missing), and **uploading nothing**. A copy that now holds the
  bytes this device builds is settled by the existing `isCurrent` branch, which records it in the registry.
- One that holds anything else stays unsettled, and the step answers false as today. It must not be uploaded over: this
  run's index may be older than the library the other device built from. The files that differ start a run on whichever
  device lacks them, and that run rebuilds the copy.

The listing's cursor is not used: the watch point keeps the run's own. A registry edit that is contended or of a newer
version answers false as before.

**Why not a follow-up run:** it needs a new outcome type through every step, the runner, and the scheduler, and a whole
second run, to learn what one listing says. In both designs a copy Google Drive lists late or without its hash stays
reported until a later run.

## Tests

`SharedCopySyncTest`, with a folder that takes another device's upload just before this one's: the same bytes answer true,
with one upload attempt and the registry's `built` recorded; other bytes answer false and are left as they are; no
conflict makes no second listing.
