<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# Do not own a shared preference value this version cannot read

**Challenged:** amended — an unreadable value stays in the base on the same version (the plan as written would have asked a question there), base and fields written by one function, the per-song fields named as out of reach.

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `data/sync/implementation/.../merge/MergedFolderDocument.kt`, `MergedFolderDocumentCodec.kt`, `preferences/SyncedPreferencesCodec.kt`, `preferences/SyncedPreferencesDocument.kt`, `run/SyncEngine.kt`, `run/SyncRun.kt`, their tests, `preferences/CLAUDE.md`

**Timing:** preferences sync has not been released (no tag contains `SyncedPreferencesJoin.kt`). The index written by the
first released version decides what a later one can tell, so this must be in before that release.

## Problem

A newer version adds a value to a setting (a fourth notation, say) and a device on this version syncs. It cannot read
the value, passes it through in the document and shows its own default. The index it saves says otherwise:

```kotlin
// SyncEngine.kt:284
syncedPreferencesFields = folderDocument.ownedFields,   // every setting's path, the unreadable one's too
```

Once this device is updated it can read the value. The base holds it, the path counts as owned, and the device's own
value differs: the merge takes that for a change made here and uploads the old default over every device's choice.
`withoutFieldsNotOwnedBy` exists to prevent just this, for fields the writer did not know.

## Fix

- `MergedFolderDocumentCodec.ownedFieldsIn(base: JsonObject?): Set<String>`, by default `ownedFields`; for the
  preferences without the `SyncedSetting.path` of every setting whose value in the base is there and not `isReadable`.
- Base and fields are only ever written together. `MergedFolderDocument` gets `ownedFieldsIn(base)` in place of
  `ownedFields`, for `SyncEngine` (the completed index and both `unfinishedIndex` calls, each for the base it passes), and
  `withBase(index, base)`, which copies both into an index, for the two places `SyncRunner` replaces the base after the
  engine (`latestIndex` in `onLocalSettled`, and `completed`).
- `withoutFieldsNotOwnedBy` takes an unowned **setting** out of the base only where this version can read its value.
  Without this the fix changes the same version's behaviour: the path would be missing from its own next base, the
  setting would count as joining, and the day another device goes back to a readable value this one would ask about the
  whole category instead of following, as it does today. An unreadable value left in the base merges as now.

After the update the value is readable and not owned, so it is taken out of the base, the setting joins, and
`SyncedPreferencesJoin` asks where the values differ, which is the rule for anything a device never had an opinion on. A
downgrade and a later update go the same way. `unchangedIn` and the watch point compare the raw base, which is untouched,
and the merged document still equals the folder's, so no run uploads or asks for this.

**Not covered:** the per-song fields have the same hole (a `capo` or `tempo` past this version's range, read by a later
one, is a removal), but a path there stands for every song, and released versions already claim it. So the rule goes into
`preferences/CLAUDE.md`: a wider range of a per-song field needs a field of its own.

## Tests

- `SyncRepositoryImplTest`, beside `upgradedDevice`: two runs over a document with an unreadable value save the base with
  it and the fields without its path, upload nothing, and ask nothing; another device then writing a readable value has
  it applied here, with no question. A run cut short after `onLocalSettled` saves the same pair.
- An index whose fields lack the path of a value this version reads, differing from the device's: the category is
  undecided and nothing is uploaded over it.
- `SyncIndexDocument` is only filled differently, so no format or fixture changes.
