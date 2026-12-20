<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: starting with a large library without reading every song first

**Status:** steps 0 to 2 done on 2026-12-20 (branch `perf`, from `main` at `3d5318cea3`): the scan counts as the loading
page's progress, and the profile found no repeated work to remove. What is left is the choice of step 3, by the figures
below.

**This reopens a closed entry.** A roadmap entry "Web start with a very large library" was removed on 2026-12-19
(`5ca9599007`, "measured at under a second for 3,000 songs"), after `3bd76a816f` read each song through the file handle
its listing gave. The build measured below already holds both commits. The measurements disagree because they measure
different things. At full speed on a fast laptop, 3,000 songs now cost 1.2 to 1.8 s more than the demo library, which
is close to that entry's figure. At a phone's speed (Chrome's 4x and 6x CPU throttling) they cost 5.8 and 11 s more,
and every start pays it. Whether phone-speed starts are worth this plan is the owner's first decision (see "Product
decisions").

## Measured

**Web** (the production build of `bef08fa93d`, headless Chrome on a Windows 11 laptop with 8 logical cores and Intel
Arc graphics, served from localhost; navigation to the loading screen gone, which is when the list is shown; two runs
each; the OPFS calls counted by wrapping `getFile`, `Blob.arrayBuffer`, and `text`):

| Library | CPU | Loading screen gone (ms) | OPFS reads | Last read (ms) | Long tasks / longest / sum (ms) |
|---|---|---|---|---|---|
| 3,008 songs | 1x | 3,581 / 3,052 | 12,344 | 3,019 / 2,518 | 5 / 251 / 567; 2 / 75 / 127 |
| 3,008 songs | 4x | 8,563 / 8,610 | 12,344 | 7,329 / 7,615 | 16 / 370 / 2,063; 15 / 375 / 2,184 |
| 3,008 songs | 6x | 16,126 / 16,577 | 12,344 | 14,569 / 15,037 | 29 / 827 / 5,176; 32 / 792 / 5,130 |
| demo (about 40) and 8 long songs | 1x / 4x / 6x | 1,808 / 2,799 / 5,229 | 352 | | |
| 3,008, phone page 360 × 640 | 4x | 18,524 cold, 13,188 warm | | | |
| the same, the machine under load | 4x | 64,711, "Taking longer than usual" at 32,150 | | | |

That is about 0.4 ms a song at 1x and 3.7 ms a song at 6x, on every start, with nothing shown meanwhile. The last read
ends 0.1 to 1.5 s before the list shows.

**Again on 2026-12-20** (the production build of the `perf` branch, the same laptop, **every core busy with other
builds throughout**, so the times are high and only comparable within a row; 3,000 songs cycled from the screenshot
library, covers blocked):

| Library | CPU | Loading screen gone (ms) | `getFile` / `arrayBuffer` | Long tasks / longest / sum (ms) |
|---|---|---|---|---|
| 3,000 songs | 1x | 8,096 | 3,001 / 3,000 | 14 / 369 / 1,555 |
| 3,000 songs | 6x, without / with step 0 | 13,308, 15,100 / 12,791, 18,630 | 3,001 / 3,000 | 20 to 24 / up to 1,345 |
| 12,000 songs | 20x, without step 0 | 62,428, "Taking longer than usual" at 31,928 | 12,001 / 12,000 | 142 / 4,834 / 31,632 |
| 12,000 songs | 20x, with step 0 | 38,174, no message | 12,001 / 12,000 | 56 / 995 / 10,358 |

- **One `getFile()` and one `arrayBuffer()` per song**, all from the scan (`readFileScans`), with the songs' covers or
  without; the 12,344 calls counted above are not reproduced on this build, and no commit between touched the reading.
  Item 2 of "The start, as read" is therefore not a cost; nothing else lists or reads the songs folder at start.
- A CPU profile of the 1x start: 5.2 s of its 8.6 s idle (waiting on OPFS and on the busy machine), 0.6 s in the
  browser's own work; the production Wasm keeps no function names, so the parse's share needs the development build.

**Desktop** (the release app of `bef08fa93d`, the same laptop, 3,000 songs, nothing else running; "Started in" from the
app's log / the list drawn and settled, in ms from launching the process): 3,578 / 4,738, 3,162 / 4,235, and
4,448 / 5,715. Memory after the start: 0.42 to 0.45 GB. No figure was taken for the demo library.

**Earlier** (the removed entry, 2026-12-18, before `3bd76a816f` and the faster chart reading): 3,000 songs took 5.8 s
against 2.6 s for an empty library in Chrome. Listing the folder took 1.2 s, reading 0.6 s, parsing 2.8 s, and building
the lists under 0.2 s. A worker's sync access handles (three times slower), `text()`, larger batches, a pool, and reads
started while the names arrive gained nothing.

## The start, as read

1. **Every process start reads the whole library.** `SongRepositoryImpl.loadDataFromLocalSource` calls
   `songLocalSource.loadSongs(known = currentState.data.orEmpty(), …)`, and at start `known` is empty, so
   `SongLocalSourceImpl.loadSongs` lists the folder and reads every file:

   ```kotlin
   if (known.isEmpty()) {
       readSongs(fileStorage.listForScan(StorageDirectory.SONGS).filter { LibraryFiles.isSongFileName(it.name) }, onProgress)
   } else {
       // a rescan: files whose size and date match the known song are not read again
       val (unchanged, changed) = files.partition { file -> knownByName[file.name]?.isReadFrom(file) == true }
   ```

   `readSongs` reads 64 files a batch (`BATCH_SIZE`), with one batch read ahead while the previous one is parsed. It
   parses each file with `ChordProParser.summarize`, plus the per-instrument readings of a song that has conditionals
   (`SongMappers.toSong`), and hands the list on after the first batch and then each time the list has doubled. It runs
   on `Dispatchers.Default`, which on Kotlin/Wasm is the page's only thread, so parsing competes with drawing. The long
   tasks above (up to 827 ms at 6x) are that.
2. **Two OPFS calls per file** (`getFile()` and `arrayBuffer()`, from `readScan`), counted again on 2026-12-20; the
   "about four" of the first count is not reproduced (above).
3. **The launch screen waits for the whole library when random picks lead the list.** `LaunchState.hasLibraryToShow`
   would uncover the app at the first batch, except here:

   ```kotlin
   (songGroups.isLibraryRead || (songGroups.groups.isNotEmpty() && !(songGroups.areRandomPicksAwaited && isSongsOnTop)))
   ```

   Over 20 songs the songs list starts with five random picks (a product rule), drawn only from the whole library
   (`ui/launch/CLAUDE.md`). So with 3,000 songs and the songs list as the first screen, which is the measured case, the
   progressive hand-over of step 1 never shows anything. The whole scan stays behind the loading screen.
4. **The web's loading page takes each part of the scan as progress** (`window.campfireProgress`, called by
   `CampfireWebApp.kt` at each hand-over until the app is on screen), so a working scan is never offered Retry; the
   hand-overs double, so a gap is at most a third of the scan, under the 30 s `SLOW_TIMEOUT` for scans under about 90 s.

## Steps

### Then choose, by the figures left

- **A summary cache of the library**, the only design that makes an unchanged library's start cost nothing per song
  beyond its listing. Each song file's name, size, and date are kept with the `Song` the scan made of it, in one file
  the app writes at rest after the library changes. At start the list is built from it at once. The listing then reads
  and parses only the files whose size or date differ, and the rescan path of `loadSongs(known = …)` already does
  exactly this within a process (`Song.isReadFrom`: size and date, a date of 0 meaning a storage that cannot tell, which
  is always read). Its costs:
  - **A new stored file**, which `data/CLAUDE.md` governs. It needs a line in the library layout, never exported,
    synced, or in a device backup. It also needs a ruling on whether it is a document (only gaining fields, with
    `upgrade-<version>` fixtures) or a cache thrown away whole whenever its version is not the writer's, which is the
    cheaper choice and must be written down as such.
  - **It serializes `Song`**, including `instrumentReadings` (nested songs), `backingStyles`, and `backingChart`. Every
    new `Song` field must then be added to it or it goes stale. With a whole-cache version bump on any change, that is
    one constant to raise.
  - **Its size and decode time**: roughly 1 to 2 KB a song, so 3 to 6 MB for 3,000, decoded on the web's one thread.
    It must be measured against the parsing it saves, or it may win nothing.
  - **Correctness**: a size-and-date key is what the in-process rescan already trusts. "Content decides what changed,
    never a clock" is sync's rule between devices (`data/sync/implementation`), and it is unaffected: sync still hashes
    content, and its writes change the date. A key by content hash would need every file read, so it would save only
    the parse. On OPFS even the size and date cost a `getFile()` per file (the 1.2 s "listing" of 2026-12-18), so the
    cache saves the `arrayBuffer()` and the parse, not the listing.
  - **A stale entry is wrong data on screen** until the listing replaces it. So the listing must finish before the
    loading screen goes, or a corrected title would arrive under the user, against "data arriving is made right at
    its source" (`presentation/CLAUDE.md`).
- **Random picks from part of the library**: uncovering the list at the first batch with picks drawn from what has
  been read. Cheap in code (`LaunchState`, `SongGroups`), but it changes what the picks mean, and it is the owner's
  call. With a summary cache it is not needed, since the whole library is known at once.
- **Rejected**: a lazy list of names filled in later (a song is named by its header, so the list cannot be sorted or
  titled before its file is read); parsing in a Web Worker (Kotlin/Wasm would need a second instance of the whole app
  module, and the previous entry found the worker's sync access handles three times slower).

## Tests (the proportional cost the `app-review` skill asks for)

- **Counted, on any machine**, with the summary cache: a start of an unchanged library reads and parses no song, and one
  changed file is the only one read (`SongLocalSourceImplTest` over a storage that counts its calls).
- **Timed in proportion**: `loadSongs` of 3,008 songs against a sixty-fourth of them, with `assertTakesTimeInProportion`
  (root `CLAUDE.md`, Tests), from `:libs:testing` as a `commonTest` dependency.

## Product decisions

- Whether this plan is wanted at all, since it reopens an entry closed as done (above). The yardstick is the owner's:
  this laptop at full speed, or a phone.
- The summary cache is a new stored file in the library's data folder: a data format.
- Random picks drawn from part of the library change a rule of `ui/launch` and `ui/screens/songs`.
