<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# data/model/library

- A song's or setlist's identity (`data/CLAUDE.md`) is its file name with its extension, never a generated id.
- The extension lists (`SONG_EXTENSIONS`, `IMPORTABLE_EXTENSIONS`, `LIBRARY_BACKUP_EXTENSIONS`) **must agree with the
  import rules, the storage layer, and the three OS registrations** (Android manifest, iOS plist, desktop Gradle file).
  Importable-only types are never claimed system wide; legacy `.doc` is listed only to report it unreadable. OnSong's
  `.onsong` and ChordPro Manager's `.cpm` have no iOS system type, so on iOS they come only through the in-app picker,
  never the share extension; the other apps' backups (`LIBRARY_BACKUP_EXTENSIONS`) and OpenSong's `.osts`
  (`FOREIGN_SETLIST_EXTENSIONS`, read with the text limit) are iOS imported types, so the share extension takes them.
  OnSong's `.backup` is in no list, since other programs use the extension: it is recognised by the database in it, and
  is an iOS imported type for the share extension alone. Its `.archive` of one set is in none either, told by its bytes
  (`isBinaryPropertyList`), so on iOS it comes only through the in-app picker.
  JustChords' `.justchords` (`FOREIGN_JSON_EXTENSIONS`, read with the text limit and as JSON by its name) is one app's
  format, unlike JSON in general: an iOS imported type and document type, so iOS offers Campfire for it in Open with as
  well.
- `isSongFileName` / `isSetlistFileName` / `isStyleFileName` (and `SyncCollection.matches`) are the one answer to
  which files are the library, for the scan and both sync listings: right extension and not hidden (`._song.cho` is
  macOS's AppleDouble).
- `normalizedName` **must stay idempotent**: an exported name is normalized again on its way back in. NFC first (it
  composes non-Latin marks). Letters outside the BMP are kept as surrogate pairs, never cut; symbols, emoji, and planes
  14–16 become separators, as does a Latin letter `Accents.kt`'s `withoutAccent` table lacks, so extend the table.
- `isLibraryFileName` is the one rule for `library/files` (`LibraryCollections.FILES`): 16 to 64 lowercase hex digits of
  the content's SHA-256 and a picture's extension (`isLibraryImageName`) or an attachment's (`isLibraryAttachmentName`,
  `ATTACHMENT_EXTENSIONS`, an allow-list with nothing that runs), never normalized; anything else there is left alone.
  `isLibraryFileNamedFor` tells a file that is what its name says from a damaged one.
  `IMAGE_FILE_EXTENSIONS` are the names a picture arrives under on its own (refused formats included, `.svg` not, being
  text the folder walks would read). Only PNG and JPEG are offered to the OS, and never as its default: Android's Open
  with and Share filters, iOS's document types (`Alternate`) and share extension, the Mac's document types
  (`Alternate`). Not Windows (an MSI or MSIX association would take or nag for the default), Linux, or the web, which
  registers no file types.
- `songBaseName` is the one song naming rule (artist, dash, title; the title alone without an artist).
- `identityKey` / `isSameLibraryName` are the one rule for whether two names are one file (NFC, then
  `uppercaseChar().lowercaseChar()` per code point, matching the JVM's `equals(ignoreCase = true)`,
  `LibraryNameIdentityJvmTest`).
- `withoutCollisionSuffix` reads both the app's `_2` names and sync's ` (2)` conflict copies.

## Text

`decodeLibraryText` is how every library and incoming file becomes text, so a file reads the same however it arrived:
UTF-8; mostly-UTF-8 files have stray bytes read through a code page; otherwise Windows-1251, 1253, 1255, or 1256 only where
several words are of accented letters alone with a consonant among them, as no sung vowel is (`ScriptCodePage.kt`),
and Windows-1250 or ISO-8859-2 only where letters no Western text holds together say Hungarian, Polish, Czech, Slovak,
or Romanian (`LibraryCodePage.kt`), else Windows-1252. **A change to that rule is measured on real texts of every
language of the app and of
Scandinavian ones, whole and in excerpts of a few lines**: a Western file read wrong is worse than a short
Central European one left on 1252. A leading BOM is dropped (a mid-file one is `ChordProSplitter`'s).
