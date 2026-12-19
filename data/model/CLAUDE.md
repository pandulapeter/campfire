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

Pure Kotlin domain models, depending on kotlinx datetime and coroutines alone; stored documents and bytes never leak
past their own module. The one platform difference is `normalizedToNfc` (expect/actual); the desktop alone has
`desktopDataDirectory()`, the folder the storage and `:app:desktop` must agree on (a debug `run`'s is a sibling,
`app/desktop/CLAUDE.md`).

## Songs and setlists

- `Song` is metadata read at scan time: its first `{tempo}`, `{time}`, and readable `{capo}` are there so a metronome
  paged to the next setlist song has them before its text loads; `capoChartKey` (`chordsKey`) lets lists name the
  sounding key without the text. `canUpdateFileName` is computed once per scan because every row asks.
  `backingStyles` is the style blocks a song defines (a style file's form), read only from a file naming
  `x_campfire_start_of_style`, so the style picker's From songs reads no file when opened; `backingChart` is a song's
  chart (key, timing, grids), read only from a file naming a grid, for the Backing screen's Replace the chart.
- **`Setlist.unknownFields`** (and each entry's) keep members this version does not know, so a later version's field
  survives this one's save.
- `SongLanguage.UNKNOWN` (`und`, which `:libs:chordpro` reads as no language, so no song carries it) groups songs
  declaring none, as `Tag.NONE` (blank, which no tag can be) groups those without a tag. Language display names are the
  platform's (`:presentation`).

## Import

`ImportBudget` is the one class every platform reads incoming files through: a file the import would not look inside is
never kept (an unknown type is read only to check for a zip signature or text, flagged `isPlainTextByContent`), and an
oversized one is reported, not loaded (a text name over its limit is read only to be kept as a zip,
`ImportLimits.isReadAsText`). Archives are staged: the platforms peek at a file's head and ask `ImportBudget.take`,
whose `ImportIntake.decide` stages an archive (by name, or a zip by its bytes under any name but a picture's or a
document's) within `MAX_STAGED_ARCHIVE_SIZE`, costing the selection nothing, and reads everything else as `read` does:
the copy is an `ImportedFile.receiving` (`ReceivingArchive`) until the preparation awaits it. A recording or another
binary a song could attach is staged too (`StageCompanion`, `ImportedFile.isCompanion`), never unpacked.

`ImportedFile.folder` is where a loose file lay (the desktop, the web's dropped folder), so a song finds its own
folder's file first (`songFilePathKey`). `ImportedFile.isArchive` is the one rule for what the preparation unpacks.
`ImportPlan` is computed before anything is written; in `ImportChoices`, changing the for-all choice leaves per-row ones
alone. No original file is stored with a song.

Limits are `ImportLimits`, whose KDoc holds each one's reasoning (memory bounds what is held, disk and time what is
staged) and the strings that name them, which change with them. A picture is read only where it was chosen itself
(`IMAGE_FILE_EXTENSIONS`); the folder walks leave pictures unread by name, and an archive reads one only for a song
naming it. The pickers alone apply the picked-file limits, so nothing a library holds is refused anywhere. A shared
link's copy stays within what every version that opens links downloads, its attachments filled by
`sharedCopyAttachments`, the shared copy's rule. Staging (`imports/`) is bounded by time and by the free space less
`minFreeSpaceFor`.

`StagedFile` exists only for a file closed whole; a refusal is a `StagingRefusedException`. `ImportedImage.content` and
`ImportPlan.SongImage.content` are an `IncomingContent`: `Bytes` in memory, or `Staged` (a `StagedFile` the streaming
unpack wrote), never read whole; `ImportedFile.staged` is an archive whose bytes are in `imports/`. A staged file gone
before Import is a `StagedFileMissingException`, thrown before anything is written.

## Other

- `AuthorizationCompletionPage` and `SystemBrowser` live here, not in `:data:source:remote:api`, so nothing above the
  repositories sees the remote contracts.
- Cover search and details lookup: only addresses are ever stored, never images; nothing of a lookup is kept.
- `share/ShareLinks` is the one grammar of shared links (the website's landing page copies its regex): it reads every
  form a platform hands over, tells a newer format (`SharedLink.FromNewerVersion`) from no link, and builds the download
  address from the validated parts, never from the link. Dropbox's links stay version 1; version 2 names its service
  (`2.gdrive.<kind>.<shareId>.<fileId>.<title>`), an unknown one read as a newer format. `2.site.<kind>.<name>.<title>`
  is a zip on the website itself (`/shared/<name>.zip`), written by hand, never made by an app. A link's
  `importKey` is what the import remembers, Drive's prefixed `gdrive:`, the website's `site:`, so two places' ids never
  meet. A title's control characters read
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
