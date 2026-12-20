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

**Status:** not started. Written on 2026-12-20 against `main` at `bbd89aff34`, from the 86th review's live runs of the
build at `bef08fa93d`. The first step is a profile, and the only design work before it is the small step 0.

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
2. **About four OPFS calls per file where the scan makes two.** On the web, `listForScan` lists names only and keeps
   the handles. `readScan` then makes one `getFile()` and one `arrayBuffer()` per file (`OpfsBridge.kt`). The 12,344
   calls for 3,008 files mean something else reads, or stats, every song again during the start. On OPFS a `list` opens
   every file (`data/source/local/implementation/CLAUDE.md`, Performance). Candidates to check: a `fileStorage.list(SONGS)`
   at start (`loadSongFileSizes`, `LibraryFileLocalSourceImpl.loadLibraryFiles` for the pictures), and any start-time
   reader of every song's text. This is the cheapest win the profile can show.
3. **The launch screen waits for the whole library when random picks lead the list.** `LaunchState.hasLibraryToShow`
   would uncover the app at the first batch, except here:

   ```kotlin
   (songGroups.isLibraryRead || (songGroups.groups.isNotEmpty() && !(songGroups.areRandomPicksAwaited && isSongsOnTop)))
   ```

   Over 20 songs the songs list starts with five random picks (a product rule), drawn only from the whole library
   (`ui/launch/CLAUDE.md`). So with 3,000 songs and the songs list as the first screen, which is the measured case, the
   progressive hand-over of step 1 never shows anything. The whole scan stays behind the loading screen.
4. **The web's loading page cannot tell a working scan from a hang.** `index.html` offers Retry after 30 s without
   progress (`SLOW_TIMEOUT = 30000`, `checkProgress` → `showRetry(text.slow)`, whose button runs `location.reload()`).
   `noteProgress()` is called for downloaded bytes, kept files, and the app's start, never during the library scan. The
   page is released by `window.campfireReady()`, which the app calls from `onAppReady` (`CampfireWebApp.kt`,
   `dismissLoadingScreen`). On a phone slower than 4x, a 3,000-song start crosses 30 s, and Retry throws the scan away
   and starts it again from zero.

## Steps

### 0. The scan counts as progress (small, no design risk)

Expose the page's `noteProgress` (`window.campfireProgress = noteProgress` beside `campfireReady`) and have the web
shell (`CampfireWebApp.kt`) call it each time the songs' `DataState` publishes while the launch screen is up. That
needs no new plumbing below the shell. The scan already publishes after its first batch and at each doubling, so a gap
is at most a third of the scan, under 30 s for any scan shorter than about 90 s. If the profile finds scans longer than
that, publish a count per batch instead (a `StateFlow` of songs read, from the repository). A working scan then never
shows "Taking longer than usual", and a hung one still does after 30 s. Optionally, the page can show the
count ("Reading songs: 1,200 of 3,000", with grouped digits) once the scan passes a few seconds. That needs its
sentence in each language block of `index.html`. It is a display choice, to be decided while building.
Test: the Node page tests (`app/web`). A start that reports progress every few seconds for 40 s never shows the slow
message, and one that goes quiet for 30 s does.

### 1. Profile (decides everything after it)

- **Web**: a Chrome performance trace of a start with 3,008 songs at 4x, from the production build if its Wasm keeps
  function names, otherwise from the development build for shares only (its times are not the release's). Answer:
  the share of listing, `getFile`/`arrayBuffer`, `summarize` and the instrument readings, the lists' filtering, sorting,
  and grouping, and Compose's first frames. Find who makes the second pair of OPFS calls per file. Find how much of the
  parsing runs in tasks over 50 ms.
- **Desktop**: Java Flight Recorder over the release app's start with 3,000 songs, with the same questions, and the
  demo library's start for the baseline.
- The library: 3,000 songs made by cycling the demo songs under new names (a throwaway script, never committed). Where
  the private import corpus is named in `local.properties`, also the longest real songs it holds.
- Write the figures into this plan, in place of this step.

### 2. Remove repeated work (no design risk)

Whatever the profile shows being done twice per song at start (item 2 above first) is done once, at its cause, with a
counting test (below). Then measure again at 4x and 6x.

### 3. Then choose, by the figures left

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

## Recommendation

Do step 0 now: it is small and removes the one outcome that throws a start away. Then the profile and step 2. Decide
on the summary cache only if a 3,000-song start at 4x is still several seconds over the demo library's after them.

## Tests (the proportional cost the `app-review` skill asks for)

- **Counted, on any machine**: `SongLocalSourceImplTest` over a storage that counts its calls. A start of N songs reads
  each song file once and stats it at most once, so the calls per song do not grow with N (this catches item 2's double
  read). With the summary cache: a start of an unchanged library reads and parses no song, and one changed file is the
  only one read.
- **Timed in proportion**: `loadSongs` of 3,008 songs against a sixty-fourth of them, with `assertTakesTimeInProportion`
  (root `CLAUDE.md`, Tests). `:data:source:local:implementation` has no copy of the helper. Take it from
  `:libs:testing` if `plans/shared-timing-helper.md` has landed, or add a copy, which that plan then moves.
- Step 0's Node page test (above).

## Product decisions

- Whether this plan is wanted at all, since it reopens an entry closed as done (above). The yardstick is the owner's:
  this laptop at full speed, or a phone.
- The summary cache is a new stored file in the library's data folder: a data format.
- Random picks drawn from part of the library change a rule of `ui/launch` and `ui/screens/songs`.
