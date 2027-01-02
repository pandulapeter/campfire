<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# data

What every data module shares; the folder is not a module itself.

## Library layout

Inside each platform's app-private data directory:

```
library/songs/*.cho                    one song per file; the file name is its identity
library/setlists/*.setlist.json        one setlist per file
library/styles/*.style                 one backing style the user saved per file, the style block alone; not `.cho`,
                                       which an import files as a song (5.8.2 and earlier, not knowing `.style`, still
                                       import one from a backup as a song: an unknown text name is read by its content)
library/files/<sha256 hex>.<ext>       the pictures songs show and the files they attach, named by content, deleted
                                       once no song names them
library/notes/<hash>.notes.json        what the reader put on one song for themselves (`SongNotes`), named by the song's
                                       identity; emptied, never deleted; a ` (2)` copy sync keeps is folded into it
library/note-pictures/<sha256 hex>.<ext> the pictures those show, never in `library/files/`, where a version that does not
                                       know the notes deletes what no song names
preferences/preferences.json           UserPreferences; never exported (.bad keeps the last undecodable one)
preferences/sync-credentials.json      desktop and web; Keystore (sync-credentials.bin) / Keychain on Android / iOS
preferences/sync-index.json            what sync last saw of both sides, file by file
preferences/sync-created-files.json    the songs, setlists, and styles the user put where none was, until sync sent them
                                       (`CreatedLibraryFiles`); only beside an index, in no backup either: a restored
                                       device meets every file for the first time
preferences/sync-credentials-forget-pending
preferences/sync-arriving-from-move    the last connection ended in a move: the next one takes its folder's note as read
preferences/sync-left-move-notes       the ids of the moved library notes this device left, withdrawn where it returns
preferences/shared-links.json          the account's shared links as last read (the mirror)
preferences/shared-links-journal.json  renames and deletions of shared items not yet applied to that list
preferences/editor-draft.json          the editor's unsaved text, and strokes drawn and not saved; survives process death
preferences/song-on-screen.txt         when a song was last on screen and its address, for a start soon after
                                       (`ui/launch`); gone once it is left
preferences/backing-draft.cho          the Backing screen's draft, plain ChordPro, written once an edit holds still
                                       (.bad keeps the last one that could not be read)
preferences/backing-draft-origin.json  where that draft's styles came from (a built-in's id, or a library style's file
                                       name and the text it held; the song's and each section's), its tracks' volumes, and its chart as last taken,
                                       written with the draft
editor-draft-images/<sha256 hex>.<ext> pictures the draft names that no saved song holds yet; moved in by Save
deleted/<id>.json                      a song or setlist deleted on this device, whole, restorable for 30 days; never
                                       exported, synced, or backed up; the pictures and attachments it names wait on
                                       the shelf above
covers/<sha256 of the address>         cover copies; never exported or synced, deleted once unreferenced
exports/<name>                         an archive or PDF written before it is saved or shared, emptied on launch (iOS: Caches)
imports/<name>                         an archive being imported and the pictures and attachments it unpacks to, named by
                                       session and content, never backed up; another session's emptied on launch (iOS:
                                       Library/Application Support)
followed/<link key>.zip                the shared copy of a link the user follows, read in place and replaced whole
                                       (`<link key>.next.zip` waits while it is on screen); never part of the library, never
                                       exported, synced, or backed up (iOS: Library/Application Support)
widget/snapshot.json                   Android: what the home screen widgets show, rewritten on every change, never
                                       backed up (iOS: Widget/ in the App Group's container)
widget/covers/<sha256 hex>.jpg         thumbnails of the covers the snapshot names (by address), deleted once unnamed
instance.lock / instance.endpoint      desktop only: single-instance guard
window.properties                      desktop only: where the window was left; never synced or exported
campfire.log / campfire.log.1          desktop only, here (the other platforms keep it elsewhere, ui/platform)
```

The Android/iOS system backup copies `library/` (its songs, setlists, styles, and notes; Android without the pictures
of `library/files/` and `library/note-pictures/`, whose photos would pass its 25 MB cap; iOS without the attachments there) and `preferences.json` — never the sync
credentials, the sync index and its marks, the shared links mirror and journal, the editor draft and its pictures, the
song on screen, the Backing screen's draft, the microphone answer (Android), the iOS share inbox, the widgets' snapshot
and covers, `covers/`, `exports/`, `imports/`, or `followed/`
(`app/android/src/main/res/xml`; on iOS a device-bound Keychain item, the iOS storage's allow-list (`DeviceBackup.kt`),
and the share inbox's own exclusion). A first run forgets any credentials it finds, since the iOS Keychain outlives an
uninstall.

## Stored formats

- A stored document (setlist, preferences, synced preferences, sync index, shared links, credentials) only gains
  fields: a rename or retype is a new key, the old one still read; a change older versions cannot pass through bumps
  the document's `version`, which they refuse, telling the user to update. A change older versions can carry but not show
  names its feature instead, in a setlist's `requires` or a song's `{x_campfire_requires: …}`: they keep the file usable and
  say that an update shows the rest (`SetlistDocumentFormat`, `ChordProRequirements`; the feature joins `KNOWN_FEATURES`
  with the code that reads it, and is written only in files that use it). Prefer that to a bump, and neither for a field
  that losing sight of harms nothing. A change to one comes with an `upgrade-<version>` fixture of the file as
  the code before it writes it (from a worktree at the last tag, never regenerated) and a test reading it.
- The backing format in songs and `.style` files (`documentation/BACKING_FORMAT.md`) has the same rule: each released
  version's files are frozen as fixtures (`:libs:chordpro`'s `backing/format/BackingFormatV1`), never edited, and
  `BackingFormatTest` reads every version's and checks that a write changing nothing, or one step, changes no other byte.
  So has the drawing format (`documentation/DRAWING_FORMAT.md`, `DrawingFormatV1`, `DrawingFormatTest`).

## Files and names

- The file name is a song's and setlist's identity. Nothing is overwritten implicitly: a collision gets `_2`, `_3`…
  (`FileNames.kt`).
- Every name the app writes is normalized by `LibraryFiles.normalizedName`: NFC first, lowercase words joined by
  underscores, Latin accents folded, other scripts kept, ≤120 UTF-8 bytes per half, `artist-title.cho`; apostrophes
  dropped, `&`/`+` spelled out, credits filed under `ft`. The rule must stay idempotent.
- Whether two names are one file is always `LibraryFiles.identityKey` / `isSameLibraryName` (NFC + case fold). A name
  differing only by case or Unicode form is kept as is: nothing is migrated, and only **Update file name** (or a new
  setlist title) renames.
