<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :data:model

Pure Kotlin domain models, depending on kotlinx datetime and coroutines alone; stored documents and bytes never leak past their own module. The one
platform difference is `normalizedToNfc` (expect/actual); the desktop alone has `desktopDataDirectory()`, the folder the
storage and `:app:desktop` must agree on (a debug `run`'s is a sibling, `app/desktop/CLAUDE.md`).

## Songs and setlists

- `Song` is metadata read at scan time: its first `{tempo}`, `{time}`, and readable `{capo}` are there so a metronome
  paged to the next setlist song has them before its text loads; `capoChartKey` (`chordsKey`) lets lists name the
  sounding key without the text. `canUpdateFileName` is computed once per scan because every row asks.
  `backingStyles` is the style blocks a song defines (a groove file's form), read only from a file naming
  `x_campfire_start_of_groove`, so the groove picker's From songs reads no file when opened; `backingChart` is a song's
  chart (key, timing, grids), read only from a file naming a grid, for the Backing screen's From a song….
- **`Setlist.unknownFields`** (and each entry's) keep members this version does not know, so a later version's field
  survives this one's save.
- `SongLanguage.UNKNOWN` (`und`, which `:libs:chordpro` reads as no language, so no song carries it) groups songs
  declaring none. Language display names are the platform's (`:presentation`).

## Import

`ImportBudget` is the one class every platform reads incoming files through: a file the import would not look inside is
never kept (an unknown type is read only to check for a zip signature or text, flagged `isPlainTextByContent`), and an
oversized one is reported, not loaded (a text name over its limit is read only to be kept as a zip,
`ImportLimits.isReadAsText`). Archives are staged: the platforms peek at a file's head and ask `ImportBudget.take`,
whose `ImportIntake.decide` stages an archive (by name, or a zip by its bytes under any name but a picture's or a
document's) within `MAX_STAGED_ARCHIVE_SIZE`, costing the selection nothing, and reads everything else as `read` does:
the copy is an `ImportedFile.receiving` (`ReceivingArchive`) until the preparation awaits it. A recording or another binary a song could attach is staged too
(`StageCompanion`, `ImportedFile.isCompanion`), never unpacked. `ImportedFile.folder` is where a loose file lay (the
desktop, the web's dropped folder), so a song finds its own folder's file first (`songFilePathKey`). `ImportedFile.isArchive` is the one rule
for what the preparation unpacks. `ImportLimits`' KDoc holds the reasoning: memory bounds what is held, disk and time
what is staged. `ImportPlan` is computed before anything is written; in `ImportChoices`, changing the for-all choice
leaves per-row ones alone. No original file is stored with a song.

Limits: songs unpack to 24 MiB (`MAX_IMPORT_SIZE`, held in memory); an archive's pictures and attachments are staged
within `MAX_IMPORT_STAGED_SIZE`. `MAX_IMPORT_IMAGES_SIZE` (64 MiB) bounds only the pictures downloaded by address;
`MAX_ARCHIVE_SIZE` (88 MiB) is what a selection reads whole, an archive costing it nothing. An export is flagged as not importable back (`ExportedFile.isTooLargeToImport`)
past 16 GiB, `MAX_ARCHIVE_ENTRIES`, or `MAX_IMPORT_SIZE` of song text, the strings naming 16 GB. A shared link's copy
stays at 24 MiB (`MAX_SHARED_COPY_SIZE`) of songs and pictures: versions before pictures download no more, and the copy is packed in
memory. Its attachments have 50 MiB beside that (`MAX_SHARED_ATTACHMENTS_SIZE`), one that does not fit left out
(`sharedCopyAttachments`, the shared copy's rule). A picture is read only where it was chosen itself
(`IMAGE_FILE_EXTENSIONS`, within `MAX_PICKED_IMAGE_FILE_SIZE`, 40 MiB, since `:presentation` shrinks one past
`MAX_IMAGE_FILE_SIZE`); the folder walks leave pictures unread by name, and an archive reads one only for a song naming
it, within `MAX_IMAGE_FILE_SIZE`.
A file attached to a song is at most 50 MiB (`MAX_ATTACHMENT_FILE_SIZE`), never re-encoded; one the user picks to attach
is held to the decimal 50 MB the messages name (`MAX_PICKED_ATTACHMENT_SIZE`), the pickers only, so nothing a library
holds is refused anywhere.
What an import stages on disk (`imports/`) is bounded by time and disk, not memory: a received archive by
`MAX_STAGED_ARCHIVE_SIZE` and what one import unpacks by `MAX_IMPORT_STAGED_SIZE` (16 GiB each), and both by the free
space less `minFreeSpaceFor` (a quarter of what the import needs, at most 512 MiB; 32 MiB of the web's quota).
`StagedFile` exists only for a file closed whole; a refusal is a `StagingRefusedException`.
`ImportedImage.content` and `ImportPlan.SongImage.content` are an `IncomingContent`: `Bytes` in memory, or `Staged` (a
`StagedFile` the streaming unpack wrote), never read whole; `ImportedFile.staged` is an archive whose bytes are in
`imports/`. A staged file gone before Import is a `StagedFileMissingException`, thrown before anything is written.

## Other

- `AuthorizationCompletionPage` and `SystemBrowser` live here, not in `:data:source:remote:api`, so nothing above the
  repositories sees the remote contracts.
- Cover search and details lookup: only addresses are ever stored, never images; nothing of a lookup is kept.
- `share/ShareLinks` is the one grammar of shared links (the website's landing page copies its regex): it reads every
  form a platform hands over, tells a newer format (`SharedLink.FromNewerVersion`) from no link, and builds the download
  address from the validated parts, never from the link. Dropbox's links stay version 1; version 2 names its service
  (`2.gdrive.<kind>.<shareId>.<fileId>.<title>`), an unknown one read as a newer format. A link's `importKey` is what
  the import remembers, Drive's prefixed `gdrive:` so two services' ids never meet. A title's control characters read
  as spaces; its format characters, the joiners aside, are dropped.
- `hashing/Sha256` is here because both sync and local storage hash files; `Sha256.Digest` hashes one in pieces, and a
  file-sized array goes through `hashToHexYielding` on a computation dispatcher. Content names and sync fingerprints
  depend on it bit for bit.
- `JsonBounds` is the one check (depth, tokens outside strings) of outside JSON before it is parsed.
- `library/SyncCollection` (wrapped in `SyncCollections`, never a `List` injected) is how sync names a kind of file
  without knowing it; Campfire's four are `LibraryCollections`, whose ids are stored (index keys, folder paths) and
  never change. `LibrarySyncSteps` names Campfire's folder document and run step in `SyncSummary.failedSteps`.
- `SyncState.Connected` carries the last run's outcome so a failure stays on screen until replaced. `SyncSummary.failed`
  files or a failed `LibrarySyncSteps.PREFERENCES` (`havePreferencesFailed`) make a run look unfinished in Settings; a
  failed `SHARED_COPIES` never does.
