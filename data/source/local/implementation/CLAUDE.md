<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :data:source:local:implementation

Skipped or unreadable files are logged to the injected `Logger`.

## `FileStorage` (the only per-platform part)

- **`MarkingFileStorage`** is the `FileStorage` everything but sync's `LibraryFileLocalSourceImpl` is given: it marks a
  song, setlist, or style written, moved, or copied to a name nothing held, before the write, so no source can forget
  to. Sync writes through `PlatformStorage`, unmarked; nothing else may take that one. Pictures and attachments are not
  marked: their names are their content, and a song naming one already keeps it.
- **Performance**: saving must not list the directory; on OPFS a listing opens every file, which would make an import
  quadratic. The one exception is sync's write over a downloaded name (`existingSpellingOf`), so a file made meanwhile
  under another spelling is not given a twin; it lists names alone, and a first sync of 3,000 songs measured no slower for
  it. The scan reads size and date with the text, oversized files never read.
- **The parsed songs are not cached between starts**: for 3,000 songs on the web at a phone's speed (6x throttling) a
  cache halved a 7.5 s start, but a library of hundreds gains well under a second, for a stored copy of every `Song`
  field that must never go stale. The cost is the parsing, about 2 ms a song there: make that cheaper instead.
- **Directories**: Android's backup rules in `:app:android` name `library/songs/`, `library/setlists/`,
  `library/styles/`, `library/notes/`, and `preferences/preferences.json` by path (never the pictures, `data/CLAUDE.md`); moving a
  directory or renaming the file means changing those XML files. iOS backs up whole directories, so the storage marks
  what `isInDeviceBackup` leaves out, after every write, move, copy, and take (the mark is a file attribute an atomic
  write drops and a rename or a copy keeps); each directory's first use in a process reconciles the marks.
- **Text**: written as UTF-8, read through `decodeLibraryText`; a fallback-read file is written back as UTF-8. On the
  web bytes cross the Wasm boundary as a one-char-per-byte string (typed array copies are per byte).
- **Atomic writes** on JVM (own `.campfire-<n>.tmp` per write, named without the target so a name at the length limit
  still saves) and iOS (`atomically`; a copy goes under a name of its process, by which the next process deletes a
  leftover, never by its date, which is its source's). OPFS:
  - Without `createWritable()` (Safari < 26, all iOS 18 browsers) writes go to `app/web`'s journaled `opfs-writer.js`
    worker; a failed worker fails its waiting writes and the next write starts another.
  - With it, a new file is created behind an empty `<name>.campfire-new` marker, by which recovery deletes an empty
    leftover (omitted for names within 12 bytes of Safari's 255-byte limit).
  - The journal is replayed per directory before its handle is first handed out and after a failed write. The marker,
    journal, and swap files are hidden from every listing.
  - Chrome's own swap file of a write the page did not live to finish (`<name>.crswap`) is removed at the directory's
    first use only: later, one may be a write in progress.
- **Exports** are written front to back in place, not atomically, since nothing reads one before it is closed; an
  abandoned sink removes its file. iOS writes with C's `fwrite`, whose failure is a short count, where `NSFileHandle`
  raises an exception Kotlin cannot catch.
- **Missing vs. failed**: a read returns null **only** for a file that is not there. A file that cannot be read,
  written, or deleted, or a directory that cannot be listed, throws `LibraryStorageException` everywhere, because sync
  plans a missing file as a deletion that reaches every device. For the same reason `list` keeps a file whose attributes
  cannot be read, with size 0 and date 0. iOS decides by `dataWithContentsOfFile`'s `NSError`, never by
  `fileExistsAtPath`, which is false for such a file too; the JVM catches `java.nio.file.NoSuchFileException` (not
  Kotlin's); OPFS folds only `NotFoundError` into null, and drops an entry that vanishes between listing and stat.
- Every `catch (Exception)` around a read rethrows `CancellationException` first.
- **Out of space**: a write refused for room carries `OutOfSpaceException` as its cause on every platform, so the app
  and sync say the device is full.
- **Contract**: `FileStorageContractTest` runs over every platform's storage; what only the JVM does stays in
  `JvmFileStorageTest`. `LargeFileMemoryTest` runs in a JVM capped at 128 MB.
- A move is a rename (every directory on one volume); a copy goes into a temporary name renamed over the target, so it
  is never held whole but on the web.
- **Names**: `canHoldFileName` refuses a path, nothing, a NUL, or half an emoji everywhere, and on Windows its reserved
  characters, a trailing space or dot, or a control character. **Refused, never mapped**: a mapping that failed to reverse would send a second
  copy of the song to every device. Windows device names (`con.cho`) are stored with a leading underscore and reported
  back unchanged.
- **One Unicode form on iOS**: Foundation writes names decomposed, so the storage answers every name composed
  (`listedNameOf`), and nothing above it may ask the file system for names itself. The other platforms answer the name as
  it is: Android, Linux, and OPFS hold two files under a name's two forms, and the Mac's JVM writes the form it is given.
  A document naming library files, a setlist included, is read through `listedNameOf` and never rewritten for it; what
  goes out as the document's own bytes (a shared copy) names its songs as those bytes do.
- **JVM**: reads through a `FileChannel`, not `FileInputStream`, which Windows opens without delete sharing (a scan
  would block sync's renames). Reads and writes go in 64 KiB slices: Android moves each through a direct buffer of its
  size on the Java heap, cached per thread for good. Move and delete retry where Windows says the file is held open
  (anti-virus), and the app's own moves and deletions of one name take turns, since Windows refuses a replace while
  another of the same name is under way.

## `staging/` (the import's staging folder, `IMPORTS`)

Every archive an import reads is here first. `imports/` is in no backup and no sync, and is emptied of other sessions'
names on launch.

- **Every file is named by session and request, never by anything that arrived.** Other sessions' names are deleted on
  launch, so it never races a cold start's own file. A deleted request is marked dead, so a sink still open fails and
  deletes its own file. A held unpacked file a second unpack finds gone is staged anew, never handed out again.
- `moveOut` never moves over a library file of that name (one there holds the same bytes, so the staged copy is
  deleted). A picture moved into the library is put back into the iOS backup, an attachment kept out.
- A failed write, a cancellation, the budget running out, or `abandon` delete the partial file and give its room back
  before the failure reaches the caller; a `StagedFile` exists only for a sink that closed cleanly.
- **`StagingLedger` is the one app-wide disk budget**: a reservation fits where the free space less
  `ImportLimits.minFreeSpaceFor` holds it beside what every request reserved and has not written yet. On the web a file
  still being written is charged twice its room, since browsers grow an open file's capacity by doubling and may refuse
  a write with up to half the quota left. Chrome's estimate is always usage + 10 GiB whatever the disk holds, so OPFS
  reports the space as unknown and only a `QuotaExceededError` fails the import, as a full disk.
- **The unpack**: only declarations the data could be reserve room or stage an archive; one that cannot is read as any
  other entry, so a lie never refuses an import for space. Records read and directories held count across nested
  archives. Any failure deletes what the unpack staged, never what the request held before.

## `SecretStore` (sync credentials only)

- Android: an AES-GCM key in the Android Keystore (never `security-crypto`, deprecated). An invalidated key or a failing
  tag is deleted and reads as no credentials; any other Keystore failure throws and keeps key and file.
- iOS: Keychain, `AfterFirstUnlockThisDeviceOnly` (background sync on a locked device; out of backup). Any status but
  not-found throws. The item survives uninstall, hence the first-launch forgetting.
- Desktop and web: a plain file. The sync index stays a plain file everywhere.

## `FileNames.kt`

- `uniqueName`: a name is taken where a listed file has it under any case or Unicode form, on every platform: Android,
  Linux, and OPFS tell them apart, sync and the other devices do not.
- ` (2)` is only for the second version of a file changed in two places: sync's conflict copy, whose name another device
  chose, and the one the editor's Save keeps.
- `isNamed` keeps "Update file name" from offering itself to a song that was numbered aside.
- `moveFile` writes the new file before removing the old. A new name differing only by case or Unicode form moves whole
  through a temporary name where the file system ignores that, or the deletion would remove the only copy.
  `uniqueName` and `copyForMove` must share one predicate for this.

## Sources

- Pictures and attachments: only `LibraryFiles.isLibraryFileName` names are read, listed, or deleted, on both shelves.
- Covers: prune deletes only key-shaped names: the directory also holds an in-progress temp file.
- `SongLocalSourceImpl` reads the ChordPro family but writes only `.cho`. Metadata comes from one `summarize` call;
  the leading `{transpose}` travels with the key; tags are NFC-composed and merged. An unlistable *directory* throws, so
  an unreachable library never looks empty.
- Documents: 16 MiB limit.
- **The library simulation** (`LibrarySimulationTest`) uses the app's whole graph at random, cut off by failed writes and
  restarts, and holds it to what the user was promised, never to the code. Sweep thousands of seeds by hand after a change
  to deletions, renames, or the import. What it leaves out are limits: deletions naming a deleted song whose name another
  song has since, and a deletion killed before its file went, which is both there and waiting to be restored.
- **The corpus tests** (`ImportCorpusTest`, `BackupCorpusTest`) run only with `campfire.importCorpus`, never in CI.
  `ArchiveImportTest` imports every archive twice over the app's whole graph, which must give the same plan, result, and
  files with nothing left in `imports/`; keep its CI part within a minute. `LargeArchiveImportTest` runs under a 128 MiB
  heap in its own task, out of `desktopTest` and so of the pre-commit hook, over a storage that fails a write into
  `imports/` past what the ledger reserved.

## Documents (`model/`, `mapper/`)

No document type leaves this module.

- Every field is defaulted and `null` reads as missing (`coerceInputValues`), so old or hand-edited files keep what they
  carry; fields are only added (`data/CLAUDE.md`, Stored formats).
- The preferences fall back to field-by-field reading: a bad entry costs that entry, not the map. Such a file is copied
  to `preferences.json.bad` before anything can save over it. Ranged values are clamped or dropped on read.
- A document with no `instrument` key is migrated once from the older tuner and chord keys (read, never written); one
  with an `instrument` key never reads them.
- Setlists: an invalid `tempo` / `capo` is null rather than failing the setlist; `capo` 0 is a value (removing the
  song's capo). Null tempo is omitted so untouched setlists stay byte-identical. Unknown members are written back after
  known ones. A setlist naming a song twice keeps the first mention (rows key by file name). One that does not decode,
  or whose `version` is above 1, is skipped and left alone. `decode` bounds depth and tokens before parsing.

## Other apps' libraries

Their backup extensions are in `LIBRARY_BACKUP_EXTENSIONS` (but OnSong's `.backup`, known by the database in it) so an
archive holding one is looked inside; none is an Open with type but on iOS, for the share extension. Input shapes are in
each reader's KDoc.

- **Whatever a library says it holds is imported or reported**: a reader goes over its songs and sets with
  `translatedOrUnread` (one song with `translated`), which names what no file could be made of, and one song too long to
  convert, which never costs the rest; only what was deleted there is taken out before.
- Lenient: SongbookPro's format is unpublished and writes numbers and booleans as strings.
- Header values are written only where the text does not declare them.
- Songs are named by title, numbered within the batch, which is what the setlists point at. A set's own
  transposition is carried over from OnSong alone.
- **SongbookPro's chords and key are what sounds**: a song with a capo has its chords and key moved down into the shapes
  Campfire's capo raises, unless its text declares a `{capo}` itself. A set's other capo keeps the key there, so its
  entry is transposed by the difference the other way.
- **OnSong's chords and key are what sounds** too, in an `.onsong` file's header as in its library: the same rule. A capo
  switched off there is a comment over the chords as written, as OnSong shows it.
- OnSong's `.backup`: its database alone says what the songs are, since most have a file beside it as well; an entry is
  read only for a song the database holds no text of, and the rest go unreported. A database that cannot be read, or
  whose write-ahead log cannot, refuses the archive: an older or shorter library would pass for the whole one.
- A set shared from OnSong as one file (`.archive`, `.onsongarchive`) is in no list either, `.archive` being other programs'
  too: the intake reads whole what starts as a binary property list, and `OnSongArchive` says whether it is one. Its objects
  name their fields as the database its columns, so both are read by `OnSongDatabase`.
- JSON is bounded in depth and tokens before parsing (deeper overflows the parser's stack, more builds a tree past the
  heap) and when walked. The sets of an app read only by its JSON's shape (`JsonSongs`) become no setlists. JustChords'
  `.justchords` is read as JSON by its name, never sniffed, and everything with a text in it is a song, words alone too.
- OpenSong's `.` chord rows are set over their lyric rows as marked, nothing re-guessed. An OpenSong set item the
  archive lacks points at its name within the set, with its title for the domain to find.
- OpenLyrics: the first section's language is the song and every other version follows it whole, labelled, never verse by
  verse. `verseOrder` is the order written; a chorus sung again is a `{chorus}`, any other section a comment naming it,
  never a second copy. Its `transposition` is the song's own, unlike a player's, so the chords and key are moved.
- ChordPro Manager's `{st}` is written as the artist (the program has no artist field, and its songs put the artist
  there); the template's `(title)` and `(subtitle)` are no values.
- MusicXML: one `.cho` per score. An `.mxl` is an archive like any other but for its container, whose first root file
  replaces everything else in it (the PDF and pictures are the program's own rendering). Verses are the top part's that
  sings, a printed line of lyrics each, never unrolled repeats; a system of the score is a line.
- ABC: one `.cho` per tune. A pasted or shared text never comes here: the import's plain-text branch asks the same
  sniff.

## A song is named by its header

**A file name is reproducible from its header alone** (`{artist}`, `{title}`, `{subtitle}` joining the title half) in
the editor, `importFileName`, and `ExportFileNames.kt`; `Song.canUpdateFileName` notices where that stopped being true.
