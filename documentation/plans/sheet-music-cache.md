<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: a per-device store of sheet music engravings

**Status:** implemented and reviewed once, not landable yet. The branch is `wip/details-settle`, rebased on `main` at
`dfeba91f82`. The last `.githooks/verify --branch` (on `e50d53fb62`) failed one UI test, which this branch adds:
`SheetMusicReopenTest` "a tune engraved before a restart is its room from the first frame its song is opened after it
and moves nothing". It fails about half of the time on a loaded Windows laptop. The cause is a layout race in song
details, not in the store (see "Open before landing", 1). Nothing has been measured that would justify landing it before
a release (see "The gate").

The branch's commits, oldest first:

1. Give the sheet music engine an identity of its bundled scripts and sources, so what it made can be kept and trusted
   across launches.
2. Keep a bounded store of the device's own sheet music engravings, outside the library, sync, and the system backup.
3. Open a song with sheet music engraved before a restart with its tunes already in place, so nothing on the page moves
   when they appear.
4. Keep only the tunes of the songs read on the device, never the editor's drafts or an exported songbook's, so neither
   pushes the songs read out of the store.
5. Read a kept sheet music engraving once on the web instead of twice, the second time byte by byte.
6. Keep a tune's engraving without listing every kept engraving's size and date on each save.
7. Close the app on time even when the disk stalls while the tunes it engraved are being kept.
8. Open a song whatever goes wrong reading its kept sheet music, and read each of its tunes from the device once.
9. Make anything that changes how a tune is engraved, the QuickJS version and the shared text helpers too, start the
   kept engravings afresh, and refuse a kept room no layout can take.
10. Read back a kept performance of a tune without a meter or a tempo instead of performing it again on every start.

A related fix found on the way already landed on `main` on its own: "Lay a song's page out against the dock it will
have, so a song opened right after a start no longer glides into place". `SongPages` takes the screen's `songTexts`
instead of collecting its own.

## What it is for, and what it does not do

When a song with an ABC tune is opened, the tune is first drawn as its text. Once abc2svg has engraved it, the staff
replaces the text and everything under it moves, by up to 944 px on a phone page. The store keeps what this device
engraved, so that a song opened again after a restart has its staff's room, and its staff, from the first frame. Nothing
on the page moves.

**It does nothing for a first open.** The owner's concern is a fresh install whose first open of a demo song drops
frames
and jumps. That open has nothing stored, so it behaves exactly as `main` does. This store is not a fix for that concern.
Their idea of a loading state in song details, only where a rendering cannot be instantaneous, is a separate roadmap
item
and needs its own plan.

## Design

- **Identity.** `AbcRenderer.identity` (`libs/abc/api`, null by default, and null stores nothing) is a SHA-256 generated
  at build time by `generateAbcRendererIdentity` in `libs/abc/implementation/build.gradle.kts`. It writes
  `AbcRendererIdentity.kt` (`ABC_RENDERER_IDENTITY`) and covers:
  - every file under `libs/abc/implementation/src` and `libs/abc/api/src` (tests excluded), the bundled abc2svg scripts
    included;
  - that build file;
  - `libs/chordpro`'s `text/*InOnePass*.kt`;
  - the catalog's QuickJS version.
  A new abc2svg, or any change there, therefore leaves every stored key unasked.
- **Keys.** Length-prefixed fields after a format version: `campfire-engraving-key/2`, `campfire-performance-key/2` and
  `campfire-notation-sketch/2` (`presentation/song-view/.../ui/notation/StoredEngraving.kt`, `StoredPerformance.kt` and
  `NotationSketches.kt`).
  - Engravings: identity, tune text, width, transposition, text size, colours and tablature, which is everything
    `render()` reads.
  - Performances: identity, transposition and tune.
  - Sketches (where a song's tunes were placed and each system's size): the app version, the tune, and a fingerprint of
    the request.
  A changed text size, width or tune is another key, so a stale entry cannot be returned.
- **Where it is stored.** `StorageDirectory.ENGRAVINGS` = `engravings/`, beside the library, never inside it.
  - Android: app files. The system backup is an allow-list that does not name it.
  - iOS: NSCachesDirectory, and `markForBackup` skips it.
  - Desktop: the data folder.
  - Web: OPFS through the same `FileStorage`.
  - `DeviceBackup` leaves it out, and sync, export and import never list it.
- **Records.** `EngravingLocalSourceImpl` names a file by the SHA-256 of its key. The file holds `len\nkey\nlen\nvalue`,
  and a read must match the very key asked for. A miss, a corrupt or cut-short record, or a storage error is silently a
  miss (logged). The separator is not NUL, because the web's `readFileTexts` takes a text holding NUL for bytes and
  reads
  it again byte by byte.
- **Layers.** `EngravingLocalSource` → `EngravingRepository` → `LoadEngravingUseCase` / `SaveEngravingUseCase` →
  `EngravingUseCases` (a state `@Factory` bundling them with the engine, carried by `SongTextUseCases`) → the shell's
  `DeviceNotation`. `DeviceNotation` holds the bare engine, the `StoredAbcRenderer`, the `NotationSketches`,
  `readFirstFrameFacts` and `awaitWrites`.
- **Who writes.** Song details alone. `SongDetailsEntry` (shell) provides the `StoredAbcRenderer` and the sketches to
  that
  screen. App-wide, `LocalAbcRenderer` is the bare engine, so the editor's problem check, the Visual pane, the editor's
  backing and the PDF write nothing.
- **Reading.** `SongTextStore.readFirstFrameFacts` runs before a text is published. It reads picture sizes, sketches and
  stored performances (`hearStoredTunesOf`), so the first composition already reserves each tune's room and has its
  plays.
  It parses each text once, never asks the engine, and wraps the notation part in a try/catch so the store can never
  keep
  a song from opening. A tune found nowhere is not asked for again until it is laid out. Painting stays on the main
  thread, out of composition.
- **Eviction.** 256 files and 8 MiB. The folder is listed once and counted in memory, and listed and pruned again
  (oldest
  `lastModified` first) only when a save crosses the bound. A deleted song's entries stay until pushed out.
- **Exit.** `AppExitController.settleSynchronizationBeforeExit` waits for the writes (`awaitDeviceWrites`) for at most
  `EXIT_DEVICE_WRITES_GRACE` = 2 s, counted in `MAX_EXIT_SETTLE_DURATION`.
- **Width changes.** `SongNotations` waits two frames before engraving a reserved tune for a new width, so a layout pass
  that is later taken back is never engraved.

## Review

A fresh reviewer read the store and wiring before items B1 to B6 were fixed. They found no path to data loss, privacy
leaks or stale pictures, and judged the identity sound. Their findings and the answers:

- **B1: everything wrote into the store.** The editor's problem check, Visual pane and backing, and the PDF export all
  wrote into the store, evicting songs and keeping drafts. Answered in commit 4: only song details stores. Test: an
  `EditorVisualTuneTest` case where opening the Visual pane keeps nothing beyond what song details kept. It was not seen
  failing first.
- **B2: NUL separator.** On the web, a NUL in a record made it read twice. Answered in commit 5: `\n` separator, key
  versions bumped to /2, and a `FileStorageContractTest` case that reads an engraving back (it runs on OPFS in
  `wasmJsBrowserTest`).
- **B3: prune on every save.** Each save listed and stat-ed the folder. Answered in commit 6 with in-memory counting;
  `EngravingLocalSourceImplTest` counts the listings.
- **B4: unbounded exit wait.** Answered in commit 7: the wait is bounded inside the exit controller. No test, because no
  commonTest builds an `AppExitController`.
- **B5: the first-frame read gated publication.** Answered in commit 8: try/catch, one parse per text, and no re-asking
  for an absent sketch (`NotationSketchRoomTest`). **Not done:** reading through the storage's batch `readTexts`.
- **B6: smaller items.** Answered in commit 9: finite, non-negative sketch sizes only (`NotationSketchesTest`), the
  wider
  identity inputs, and the `data/CLAUDE.md` note about deleted songs.
- Found by the tests afterwards: a performance of a tune without a meter or tempo never read back (commit 10, caught by
  the existing round-trip test).

**Not re-read by any reviewer:** commits 4 to 10 and the rebase onto `dfeba91f82` (one conflict, in
`SongTextStore.holdWritten`: `main`'s `beforeShown()` is kept beside the `readFirstFrameFacts` rename).

## Measurements

All of these were taken on the Windows laptop (8 cores, 32 GB), shared with three to five other Gradle builds the whole
time. Only movement in pixels is trustworthy; no timing taken there is.

- **Before the branch (`main`), the movement when a tune's staff lands.** Frame recorder on the demo-style fixture
  `campfire_tests-a_tune.cho`:
  - phone pages: 944 px at frame 8;
  - desktop pages: 412 to 432 px;
  - desktop continuous: 252 px;
  - phone continuous: 954 px.
  "House of the Rising Sun" (no tune) moves nothing.
- **Branch, reopening after a restart.** The staff's room is there from frame 3 and nothing moves (8 probe restarts,
  before the race below was understood).
- **Branch, first-ever open.** One jump, the same as `main`.
- **Not measured:** time from tap to first frame on the desktop, and the web open of a 10-tune song with a warm store,
  before and after. Every timing would have been noise under that load.

## Open before landing

1. **The restart UI test's race.** Seen in about half of the runs, 4 of 5 in some batches. On the open after a restart,
   the song's text can reach the screen in the very next composition after the dock's first one. In that frame, the
   page's `BoxWithConstraints` (`SongDetailsPage`) recomposes its content with the constraints of the previous layout:
   `maxHeight` 456 dp, against the dock's first all-rows guess of 120 dp. It then gets 528 dp in that frame's layout
   pass,
   once the dock has snapped to 48 dp.

   Traced and confirmed: `SongDockState` and `DockRowsBox` are already at 48 dp in that composition, and
   `PagesAbovePreviewBar`'s constraints say 456 and then 528. The settled height and grid decided in the 456 pass are
   replaced in the 528 pass, and the sections glide (gap 610 → 414 px over 22 frames). A `println` inside
   `SectionGlides.follow` makes the race vanish (0 of 5 failures), so trace with a lighter touch.

   Tried and not kept:
   - making `DockDp.snapped` a snapshot state;
   - clearing it only for its own target.
   Neither changed the failure rate measurably.

   Likely fixes to evaluate:
   - Have the page ignore the composition pass whose constraints predate the dock snap. For example, decide
     `SettledViewport`'s first height in the layout pass rather than at `remember` time.
   - Or have `SectionGlides` take the previous grid only from a pass that was placed.

   This race exists on `main` too, wherever a song's text arrives right after the dock's first composition (the glide
   after a cold start). The branch's test only exposes it.
2. Batch reads (`loadEngravings(keys)` over `FileStorage.readTexts`) through source, repository and use case, for
   `readFirstFrameFacts`. On OPFS, each tune is now one `getFile()` per key.
3. Show B1's test failing on a revert of commit 4 (swap `deviceNotation.engine` back to the stored renderer in
   `CampfireApp`), then restore.
4. B4 has no test. Add one only if the exit controller gets a commonTest harness. Otherwise leave it.
5. The unrelated `OpfsStagedUnpackTimeTest` ("a staged archive of 70000 entries is unpacked within the budget") failed
   once in `wasmJsBrowserTest` under load. Check it on a quiet machine. It is a time budget, not this branch.

## The gate

Land the store only if a warm open is measurably no slower than `main`, and the restart test passes ten times in a row.

- **Fixture.** A song with ten ABC tunes, for example ten copies of the tune in
  `tools/screenshots/src/test/resources/songs/campfire_tests-a_tune.cho` with different `X:` and one bar changed each,
  so
  they are distinct keys. Put it in the web dev server's library by import.
- **Web.**
  1. On a quiet Mac, run `./gradlew :app:web:wasmJsBrowserDevelopmentRun` once on `main` and once on the branch.
  2. In Chrome, open the song once (to fill the store), reload the page, and open the song again.
  3. Record a Performance trace from the tap to the first frame that shows the song's title and the first staff (or its
     reserved room).
  4. Repeat five times per build and compare the medians.
  The branch must be within noise of `main` on that open, and its later frames must show no layout shift (the
  Performance panel's Layout Shift track is empty after the first frame).
- **Desktop.** Tap to first frame for the same song after a restart, `main` against the branch: the median of five, with
  the `platform-verification` skill's desktop timing recipe.
- **Restart test.** Run `./gradlew :tools:screenshots:test --tests "*SheetMusicReopenTest*"` ten times. All ten pass.

## Mac-only checks

- **iOS and web build of the generated identity.** `./gradlew :libs:abc:implementation:compileKotlinIosSimulatorArm64
  :libs:abc:implementation:compileKotlinWasmJs :app:ios:linkDebugFrameworkIosSimulatorArm64` succeeds, and
  `libs/abc/implementation/build/generated/abcIdentity/kotlin/.../AbcRendererIdentity.kt` holds a 64-character hex
  string.
- **iOS Caches.**
  1. Build and run the debug app on a simulator, open a song with a tune, then send the app to the background.
  2. `xcrun simctl get_app_container booted com.pandulapeter.campfire.debug data` shows `Library/Caches/.../engravings/`
     with files, and none under Documents.
  3. Delete that folder while the app is suspended and bring the app back. Opening the song works and engraves again;
     nothing crashes.
  4. Relaunch: the reopened song's staff is in place from the first frame.
- **Safari and Chrome on the Mac.** The web gate above in both. In Safari, check that OPFS `getFile().lastModified`
  orders
  the files by write, because the prune relies on it. A save past 256 files removes the oldest written, which you can
  see
  in the Web Inspector's storage view after a scripted run of 260 saves.
- **OPFS storage contract.** `./gradlew :data:source:local:implementation:wasmJsBrowserTest --continue` passes
  `FileStorageContractTest`, including "keeps the engravings in a folder of their own that no other listing sees" and
  "reads back an engraving stored with its key whatever lines the key and the engraving hold". Also
  `./gradlew iosSimulatorArm64Test --continue` for the same contract on iOS.

## How to land

1. `git rebase main` on `wip/details-settle`, rename or move it to the session's worktree branch, and resolve
   `SongTextStore` and the `CampfireViewModel` / `CampfireApp` wiring if `main` moved there.
2. Because a generated source and several modules changed, run `./gradlew clean`, then every target's compile, then
   `desktopTest` and `:tools:screenshots:test`.
3. `.githooks/verify --branch`.
4. Land by fast-forward, and remove this plan and its roadmap entry in the landing commit.
