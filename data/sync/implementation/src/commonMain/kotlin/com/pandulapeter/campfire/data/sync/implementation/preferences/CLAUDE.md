<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# data/sync/preferences

`preferences.json`, Campfire's folder document (`merge/` settles it, by the rules there): the per-song overrides
(transposition, tempo, capo, `autoScrollSpeed`, `beatLevels`, `midi`), chord shapes (`chords`), tag colors (`tags`), MIDI
devices (`midiDevices`), and the preferences of the categories a device shares (`settings`); the last four are written only once there is something in
them, so older documents keep their bytes.

- `SyncedPreferencesCodec` is its `MergedFolderDocumentCodec`, over `SyncedPreferencesDocument` and
  `UserPreferencesRepository`: songs are the entries (keyed by `LibraryCollections.SONGS`), a failure is
  `LibrarySyncSteps.PREFERENCES`, and a newer format is a higher `version`.
- A new field joins `SyncedPreferencesDocument.OWNED_FIELDS`; an index written by 4.7.0 records none, and its base's
  fields are `OWNED_FIELDS_OF_4_7_0`.
- Chord, tag, and MIDI device entries are never dropped with a song.
- **A MIDI device always has its name, channel, and kind**: every later version writes all three, since one without them is
  what a merge left of a device removed on one side, and is dropped. A song's `midi` is readable by its shape alone
  (`SyncedMidi`), and learned messages will be a field of their own.
- **`settings`** (`SyncedSettings`, by `PreferenceCategory`): which categories a device takes part in is its own
  (`UserPreferences.preferenceSync`, never in the document), off by default since a folder may be shared with others. A
  category it does not share passes through untouched and is never applied.
- **A category is joined before it is merged** (`SyncedPreferencesJoin`): a joining device differs in all it was ever
  set to, which the merge would read as changes and write over every other device. What differs is asked about, and
  neither side touched until the answer. Switched off, or synced against no base (a new connection), it joins again.
- A setting added later joins by itself: its path in `OWNED_FIELDS` takes it out of an older version's base. So does one whose
  value there the older version could not read: the index beside the base leaves its path out (`ownedFieldsIn`).
- **A wider range of a per-song field needs a field of its own**: `OWNED_FIELDS` names such a field for every song at
  once and released versions claim it, so a value past their range, read by a later version, is a removal made here.
