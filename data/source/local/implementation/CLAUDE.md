<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :data:source:local:implementation

Skipped or unreadable files are logged to the injected `Logger`.

## `FileStorage` (the only per-platform part)

- **Performance**: saving must not list the directory (`listNames`, `info`); on OPFS a listing opens every file, which
  made an import quadratic. The one exception is sync's write over a downloaded name: `existingSpellingOf` lists names
  once where the exact name is missing, so a file made meanwhile under another spelling is not given a twin.
  `readTexts` is one browser call per batch on OPFS. The scan uses `listForScan` / `readScan` (size and date read with
  the text, oversized files reported and never read).
- **Directories**: Android's backup rules in `:app:android` name `library/songs/`, `library/setlists/`,
  `library/grooves/`, and `preferences/preferences.json` by path (never `library/files/`, whose photos would pass the
  25 MB quota); moving a directory or renaming the file means changing those XML files. iOS backs up whole
  directories, so `FoundationFileStorage` marks what the allow-list `isInDeviceBackup`
  (`storage/file/DeviceBackup.kt`) leaves out, and no writer does: `covers/`, `editor-draft-images/`, and `imports/`
  as folders; in `library/files/` and `preferences/` each file after every write, move, copy, take, and sink opened
  (the mark is a file attribute an atomic write drops and a rename or a copy keeps). Each directory's first use in a
  process reconciles what is there: a folder made earlier is marked, and every file of those two whose mark is wrong
  is set right (one listing per launch).
- **Text**: written as UTF-8, read through `decodeLibraryText`; a fallback-read file is written back as UTF-8. The web
  decodes valid NUL-free UTF-8 with `TextDecoder`; bytes cross the Wasm boundary as a one-char-per-byte string (typed
  array copies are per byte).
- **Atomic writes** on JVM (own `.campfire-<n>.tmp` per write, named without the target so a name at the length limit
  still saves; flushed, then moved) and iOS (`atomically`). OPFS:
  - Without `createWritable()` (Safari < 26, all iOS 18 browsers) writes go to `app/web`'s journaled `opfs-writer.js`
    worker; a failed worker fails its waiting writes and the next write starts another.
  - With it, a new file is created behind an empty `<name>.campfire-new` marker, removed on close, by which recovery
    deletes an empty leftover (omitted for names within 12 bytes of Safari's 255-byte limit).
  - The journal is replayed per directory before its handle is first handed out and after a failed write.
    `.campfire-tmp`, `.campfire-commit`, and `.campfire-new` files are hidden from every listing.
- **Exports** (`EXPORTS`, `openSink`): written front to back in place, not atomically, since nothing reads one before it
  is closed; an abandoned sink removes its file. JVM a buffered stream, iOS C's `fwrite` (whose failure is a short
  count, where `NSFileHandle` raises an exception Kotlin cannot catch) into the caches directory, OPFS a writable stream
  or the worker's sync access handle. `pathOf` is the platform's path for the shells: absolute, on the web from the
  OPFS root.
- **Missing vs. failed**: a read returns null **only** for a file that is not there. A file that cannot be read,
  written, or deleted, or a directory that cannot be listed, throws `LibraryStorageException` everywhere, because sync
  plans a missing file as a deletion that reaches every device. For the same reason `list` keeps a file whose attributes
  cannot be read, with size 0 and date 0. iOS decides by `dataWithContentsOfFile`'s `NSError`, never by
  `fileExistsAtPath`, which is false for such a file too (a directory under the name is missing, as in a listing); the
  JVM catches `java.nio.file.NoSuchFileException` (not Kotlin's) and wraps other `IOException`s; OPFS folds only
  `NotFoundError` into null, and drops an entry that vanishes between listing and stat (sync deletes while the live
  rescan lists).
- Every `catch (Exception)` around a read rethrows `CancellationException` first.
- **Out of space**: a write refused for room carries `OutOfSpaceException` (`:data:model`) as its cause, told by the
  message on the JVM (`ENOSPC`, Windows' wording; `JvmOutOfSpace.kt`), Cocoa's or POSIX's error on iOS, and
  `QuotaExceededError` on the web, so the app and sync say the device is full.
- **Contract**: `FileStorageContractTest` (`commonTest`), run on the desktop over `JvmFileStorage`, on the iOS
  simulator over `FoundationFileStorage` (`iosSimulatorArm64Test`, CI's `compile-ios` job), and in headless Chrome over
  `OpfsFileStorage` under a folder of its own per test (`wasmJsBrowserTest`, with the rest of the module's tests, CI's
  `test-web` job); what only the JVM does stays in `JvmFileStorageTest`. `LargeFileMemoryTest` exports two 50 MiB attachments and
  copies a 50 MiB draft file in a JVM capped at 128 MB (`largeFileMemoryTest`, which `desktopTest` depends on).
- **Random reads, moves, copies, free space** (`openSource`, `moveInto`, `copyInto`, `availableSpace`): a `FileSource`
  reads at 64-bit positions (JVM `FileChannel` opened `READ` only, iOS `pread`, the web slices of one `File` snapshot);
  a move is a rename (JVM `ATOMIC_MOVE`, iOS `rename`, every directory on one volume), on the web a read, a `writeBytes`,
  and a delete; a copy is the system's into a temporary name renamed over the target, so it is never held whole but on
  the web, and carries the original's backup mark on iOS, which the storage then sets as `isInDeviceBackup` says. `IMPORTS` holds what an import receives (see `staging/`); iOS marks its folder out of the backup. Kotlin/Native refuses a comma in a test name and Android's DEX an ASCII apostrophe too, which `check_test_names.py` checks.
- **Names**: `canHoldFileName` refuses a path or nothing (`/`, `\`, `.`, `..`) everywhere, and on Windows `? : * " < >
  |`, a trailing space or dot, or a control character. Refused, never mapped: a mapping that failed to reverse would
  send a second copy of the song to every device. Windows device names (`con.cho`) are stored with a leading underscore
  and reported back unchanged.
- **JVM**: removes its own temp files older than an hour on first touching a directory. Reads through a `FileChannel`,
  not `FileInputStream`, which Windows opens without delete sharing (a scan would block sync's renames). Channel reads
  and sink writes go in 64 KiB slices (`JVM_IO_SLICE_SIZE`): Android moves each through a direct buffer of its size on
  the Java heap, cached per thread for good.
  Move and delete retry three times where Windows says the file is held open (anti-virus), and the app's own moves and
  deletions of one name take turns, since Windows refuses a replace while another of the same name is under way.

## `staging/` (the import's staging folder, `IMPORTS`)

Every archive an import reads is here first: received by the intake or a download, or staged from memory by
`ImportWork` where one arrived read whole. `imports/` is in no backup (Android's rules are an allow-list naming none of
it; iOS marks the folder) and no sync, and is emptied of other sessions' names on launch.

- `ImportStaging` (`@Single`, one per process: its random 16-hex-digit `session`) names every file by session and
  request, never by anything that arrived: `<session>-<request>-<n>.zip` for an archive,
  `<session>-<request>-<sha256>.<ext>` for an unpacked file (written as `<n>.part`, renamed once hashed; a second entry
  of the same content is not kept twice), the extension one of `ATTACHMENT_EXTENSIONS` or `.bin`. `deleteOtherSessions` (on
  launch: `ClearImportStagingUseCase`, from `ImportWork`'s `init`, once per process) deletes every name without this
  session's prefix, so it never races a cold start's own file; `deleteRequest` a request's, partial ones included, and marks it
  dead so a sink still open fails and deletes its own file; `deleteRequestsOf` the requests a settled import's files
  came from. A held unpacked file a second unpack finds gone is staged anew, never handed out again.
- `moveOut` (`ImageLocalSourceImpl.moveStagedFile`) puts an unpacked file into the library by `moveInto` (a rename; on
  the web the atomic `writeBytes`), never over a file of that name (one there holds the same bytes, so the staged copy
  is deleted), and gives its room back; where it went is remembered (`locate`) until its request is deleted, so the next
  name a plan brings it under is copied from there. A picture moved into the library is put back into the iOS backup,
  an attachment kept out. `holdsContent` compares sizes, then the two
  files 64 KiB at a time (`FileSource.holdsBytes`, `holdsSameBytesAs`).
- `StagingSink`: room in the ledger before every write, SHA-256 over exactly the bytes written. A write that fails, a
  cancellation, the budget running out, or `abandon` delete the partial file and give its room back before the failure
  reaches the caller; a `StagedFile` exists only for a sink that closed cleanly. A received archive may instead `take` a
  platform's own file whole (`FileStorage.takeInto`: the web's `File`, copied in JavaScript; an iOS path, moved), its
  room taken first and its size read back for the ledger.
- `StagingLedger` is the one app-wide disk budget: a reservation fits where `availableSpace` less
  `ImportLimits.minFreeSpaceFor` (`FileStorage.isSpaceAQuota` on the web) holds it beside what every request reserved
  and has not written yet (written bytes are already gone from the free space). Reservations are measured one at a
  time. On the web (`isSpaceAQuota`) a file still being written is charged twice its room, since browsers grow an open
  file's capacity by doubling and may refuse a write with up to half the quota left; a closed file holds its size
  (`onFinished`, `release`). Chrome's estimate is always usage + 10 GiB whatever the disk holds (enforced quota
  unchanged), so `OpfsFileStorage` reports that figure as unknown (`availableSpace` null) and the ledger refuses nothing
  up front there: only a `QuotaExceededError` fails the import, as a full disk. `StagingRefusedException.NoSpace` carries
  `OutOfSpaceException` as its cause; `TooLarge` is a passed `MAX_STAGED_ARCHIVE_SIZE` or `MAX_IMPORT_STAGED_SIZE`.
- `StreamingArchiveUnpack` (`source/`) walks the staged file: song texts into memory within the songs' budget; nested
  archives above the last level staged (not charged to it), walked, deleted; the pictures and attachments songs name
  reserved from declared sizes, then staged, what no file took given back once the walks end (`releaseUnused`), however
  they end. A text-named entry that turns out a zip is unpacked from memory, and one held in memory declaring 2 GiB or
  more is not wanted. Only declarations the data could be (`canProduceDeclaredSize`) reserve room or stage an archive;
  one that cannot is read as any other entry, so a lie never refuses an import for space. A song naming an
  archive gets it re-read as its file. Records read and
  directories held count across nested archives (`ZipDirectory.recordCount`, `centralDirectorySize`); one past either
  is reported unread. Any other failure deletes what the unpack staged, never what the request held before.

## `SecretStore` (sync credentials only)

- `AndroidSecretStore`: AES-GCM key in the Android Keystore (never `security-crypto`, deprecated). An invalidated key or
  a failing tag is deleted and reads as no credentials. Any other Keystore failure throws `LibraryStorageException` and
  keeps key and file (the launch reports `ConnectionFailed` with a storage reason).
- `IosSecretStore`: Keychain, `AfterFirstUnlockThisDeviceOnly` (background sync on a locked device; out of backup);
  older items are migrated on read. Any status but not-found throws. The item survives uninstall, hence the first-launch
  forgetting.
- Desktop and web: a plain file (`FileSecretStore`); `SyncCredentialsLocalSourceImpl` migrates an older version's plain
  file into the store. The sync index stays a plain file everywhere.

## `FileNames.kt`

- `uniqueName`: a name is taken where a listed file has it under any case or Unicode form (`identityKey`), on every
  platform: Android, Linux, and OPFS tell them apart, sync and the other devices do not. One listing per call, none
  where the caller passes the keys it holds (the import); a name it lacks is still asked of `exists`, which knows the
  file system's own folding.
- ` (2)` (`arrivingCollisionSuffix`) is only for sync's conflict copy, whose name another device chose.
- `isNamed` keeps "Update file name" from offering itself to a song that was numbered aside.
- `moveFile` writes the new file before removing the old; `copyForMove` is its first half, for a song's rename, whose
  references follow before the old file goes. A new name differing only by case or Unicode form is not numbered where
  the file system ignores that (macOS both, Windows case) and moves whole through a temporary name, or the deletion
  would remove the only copy. `uniqueName` and `copyForMove` must share one predicate for this.

## Sources

- `ImageLocalSourceImpl`: reads, lists, and deletes only `LibraryFiles.isLibraryFileName` names (pictures and
  attachments), on both shelves (`library/files`, and the draft's `editor-draft-images`).
- `CoverArtLocalSourceImpl`: prune deletes only key-shaped names (64 lowercase hex): the directory also holds an
  in-progress temp file.
- `SongLocalSourceImpl` reads the ChordPro family but writes only `.cho`, `importFileName` included. Metadata comes from
  one `:libs:chordpro` `summarize` call (a file with `{key}` and `{capo}` is also parsed whole for
  `SongKeys.capoChartKeyOf`); the leading `{transpose}` travels with the key; tags are NFC-composed and merged. The scan
  publishes in batches. Unreadable or oversized files are skipped; an unlistable *directory* throws, so an unreachable
  library never looks empty.
- Documents: 16 MiB limit. `ImportCorpusTest` (desktop) scores the import (documents cropped by the shipped plain page
  model, `page-model.bin`, as the app crops them) against the private corpus that `campfire.importCorpus` names, writing its report into
  the corpus's `.runs/`; blank skips it.
- `ArchiveImportTest` (desktop) imports archives as the app does, each staged into an empty library of its own
  over the app's whole data and domain graph (`ImportApp`), twice, which must give the same plan, result, and
  library files, with no failure and nothing left in `imports/`; a ZIP64 archive must import as its twin without it
  (`Zip64Twin`). Its archives: every one the unpack tests hand `ArchiveUnpacks` (recorded by running those tests),
  libraries and backups built there, the real writers' ZIP64 archives, seeded mutants, and under
  `campfire.importCorpus` the corpus's archives and its folders packed. Keep the CI part within a minute.
- `BackupCorpusTest` (desktop, only with `campfire.importCorpus`) imports every file of the corpus's `backups/` as a
  pick would: each song and set `BackupListing` reads from it (SongbookPro, OpenSong, JustChords) is planned or reported
  (a SongbookPro or OpenSong set only planned, with as many entries as distinct songs it names), and an export of the
  library imports into an identical one; its report goes to the corpus's `.runs/backups.txt`.
- `LargeArchiveImportTest` (desktop, its own task `largeArchiveImportTest` under a 128 MiB heap, out of `desktopTest`
  and so of the pre-commit hook; a step of CI's tests) imports archives generated on the fly through the same graph
  (`importGraph`) over `MeteredFileStorage`, which fails a write into `imports/` past what the ledger reserved: the
  largest of `campfire.largeArchiveTest`'s size (600m in CI, 5g by hand), 70,000 and `MAX_ARCHIVE_ENTRIES` entries, a
  library export at the edge of `ExportLibraryUseCase.MEMORY_BUDGET` ending in a 50 MiB attachment that deflates, an
  export round trip past 65,535 files, cancellations, a filling
  disk, `NO_SPACE`'s amount, a killed write, a staged file gone. `OpfsStagedUnpackTimeTest` (`wasmJsBrowserTest`) holds a staged 70,000-entry unpack in headless Chrome to five
  minutes (`gradle/karma.config.d` lifts mocha's two seconds).

## Documents (`model/`, `mapper/`)

No document type leaves this module.

- Every field is defaulted and `null` reads as missing (`coerceInputValues`), so old or hand-edited files keep what they
  carry; fields are only added (`data/CLAUDE.md`, Stored formats).
- `UserPreferencesDocumentFormat` falls back to field-by-field reading: a bad entry costs that entry, not the map. Such
  a file is copied to `preferences.json.bad` before anything can save over it. Text size, metronome volume and tempo,
  tuner reference pitch, the tools' capo, the backing's count-in, and stored tempos and capos are clamped or dropped to range on read.
- A document with no `instrument` key is migrated once from the older tuner and chord keys (read, never written); one
  with an `instrument` key (even unknown, read as guitar with its tunings kept) never reads them.
- Setlists: invalid `tempo` / `capo` → null rather than failing the setlist; `capo` 0 is a value (removing the song's
  capo). Null tempo is omitted so untouched setlists stay byte-identical. A bad `date` costs only the date. Unknown
  members are written back after known ones; the old `priority` is declared so it is read and dropped. A setlist naming
  a song twice keeps the first mention, also in what a save returns (rows key by file name). One that does not decode is
  skipped and left alone, as is one whose `version` is a number above 1 (nothing writes the key yet). `decode` refuses a
  document past 64 levels or a 100,000-token budget before parsing.

## Other apps' libraries

`.sbpbackup`, `.sbp`, `.osb`, `.osbs`, and `.ossb` are in `LibraryFiles.LIBRARY_BACKUP_EXTENSIONS` so an archive
holding one is looked inside; none is an Open with type but on iOS, for the share extension.

`backup/SongbookProBackup` translates `dataFile.txt` (a version line plus one JSON document, read up to
`ImportLimits.MAX_IMPORT_SIZE`) into songs and setlists, then the ordinary import:

- Lenient: the format is unpublished and writes numbers and booleans as strings.
- Header values (folders as tags) are written only where the text does not declare them, flattened to one line with
  braces turned into parentheses.
- Songs are named by title, numbered within the batch, which is what the setlists point at. A set's per-song capo is
  kept where it differs; transpositions are not carried over.
- SongbookPro's chords and key are what sounds, its capo showing the chords moved down ("Am (Gm)"); a song with a capo
  has its chords and key moved down by it into the shapes Campfire's capo raises, unless its text declares a `{capo}`
  itself. Its keys after the twelve majors are their relative minors (12 is F#m).
- A backup whose document cannot be read is reported as one unread `dataFile.txt`; the rest of the archive is dropped
  unreported.

`backup/JsonSongs`, `OpenSongSong`, `OnSongFile`, and `ChordProManagerFile` turn another app's document into `.cho`
songs, in an archive after the SongbookPro check and loose through `songsIn`; input shapes are in their KDoc. JSON is
bounded to the text limit, 64 levels and a token budget before parsing (`ShallowJson` through `JsonBounds`: deeper
overflows the parser's stack, more builds a tree past the heap), and 32 levels and 200,000 nodes when walked. All
write headers and batch names through `ForeignSongHeader`; only OpenSong's sets become setlists. JustChords'
`.justchords` (`FOREIGN_JSON_EXTENSIONS`) is read as JSON by its name, loose or in an archive, never sniffed; its
playlists are not read. Beyond the KDoc:

- OpenSong: named as it came; section tags become environments or comments; `.` chord rows are set over their lyric rows
  as marked (`ChordSheetConverter.setChordRows`, nothing re-guessed); a block with no chord row is
  `ChordSheetLyrics.escaped`.
- OpenSong sets (`OpenSongSet`, told by the root element of a file's head): in an archive holding one
  (`OpenSongArchive`, after the SongbookPro check, the same in both unpacks), every OpenSong song gets a batch name of
  its own (two "River Song"s in two folders) and each set item points at one by folder and name, then name, then title,
  an `.ossb`'s `Evening__River Song.ost` matching `Hymns/Evening/` from the innermost folder. An item the archive lacks
  (and every item of a set picked alone) points at its name within the set, numbered apart, with its title in
  `ImportedFile.setlistSongTitles` for the domain to find. Items that are no songs are one skipped line per set
  (`<set>: <items>`), after the archive's files and before its unread entries.
- OnSong (text-like bytes only): named by its base name; a first chord row means no header unless it is the file's own
  name; a third bare line ends the header; the body is cut at its directive lines (`ForeignSongBody`), a tab's or a
  grid's lines kept as they stand, each paragraph with inline chords kept and every stretch of the others converted
  together, or escaped.
- ChordPro Manager's `.cpm` (text-like bytes only): ChordPro read as OnSong's body is, named by its base name, its
  page layout directives dropped and its `{st}` written as the artist (the program has no artist field, and its songs
  put the artist there); the template's `(title)` and `(subtitle)` are no values, so `Default.cpm` is titled by its
  name.
- ABC (`backup/AbcFile`): an `.abc` (text-like bytes only) or a sniffed text `AbcText.isAbc` accepts, which
  `ChordSheetStructure` would otherwise skip, is one `.cho` per tune, named by its title within the batch, titled by the
  file's name where it has no `T:`. A pasted or shared text (a `.txt`) never comes here: the import's plain-text branch
  asks the same sniff.

## A song is named by its header

**A file name is reproducible from its header alone** (`{artist}`, `{title}`, `{subtitle}` joining the title half) in
the editor, `importFileName`, and `ExportFileNames.kt`; `Song.canUpdateFileName` notices where that stopped being true.
