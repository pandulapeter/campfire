<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Roadmap

What's planned for Campfire, grouped by area.

## Bugs

- **Checks only a Mac can run before the release after 6.1.0**: live sync on two Google Drive accounts and one Dropbox
  account, the iOS simulator, Safari, the macOS desktop, and a first sync of 3,000 songs timed, for an agent on the
  owner's Mac. Plan: [mac-checks-before-6-2.md](plans/mac-checks-before-6-2.md)
- **A device that fills during a sync**: the run fetches and throws away every later download, ends as a success with
  them listed as failed, and fetches them all again next time. The plan asks for free space before each download, once
  every platform's answer is proven never too low. Plan: [sync-device-full.md](plans/sync-device-full.md)
- **Typing in long songs on the web**: letters can change places on slow computers, as they also did before 6.1.0: a
  regression of Compose 1.13, reported and reproduced there (CMP-11260, CMP-11268, CMP-11238). Not to be worked around
  any further: it waits for a Compose release that fixes it, which then lets the page's own scripts go
  (`app/web/CLAUDE.md`). What 6.1.0 does in Safari and on an iPhone is untried (`type_in_a_browser.mjs`).
- **CI's web build now and then cannot find `@js-joda/core`** (four times since 4 December 2026, on unrelated commits):
  most likely yarn's workspace linking, where the root package `Campfire` and `:app:web`'s `campfire` differ only in
  case. The fifth failure (20 December, run 50604181767) printed it: `build/wasm/node_modules` held no `@js-joda` and no
  `.yarn-integrity` at all although `:kotlinWasmNpmInstall` had run in that build, and the package names `Campfire`
  and `campfire` do collide without case. Next: rename the root npm project so the two differ by more than case, and
  see whether the install then leaves its folder.
- **A song opened right after a start can still glide into place**: where its text reaches the screen in the
  composition after the dock's first one, the page is laid out once against the dock's first guess (456 dp against
  528 dp on a phone) and its sections then glide. On `main` today; traced, not fixed, with the likely fixes in
  [sheet-music-cache.md](plans/sheet-music-cache.md) ("Open before landing", 1).
- **A lyric section written for another instrument still counts as unplayed** where song details decides whether a
  song's backing plays the whole song (`isEverySectionPlayed`), so for such a song the backing button's halo and the
  calculated length are withheld; the length's own check already drops those sections.
- **`OpfsStagedUnpackTimeTest` holds a fixed time budget** ("a staged archive of 70000 entries is unpacked within the
  budget") and failed once on a loaded machine: it should compare within its own run (`assertTakesTimeInProportion`).
- **A refused Move to song file does not say why**: with the song file held open by another program, the file and the
  adjustment are rightly kept, but the message is only "Something went wrong". While shown, the snackbar also covers the
  sheet's last row, the button to try again with included.
- **Duplicating a song's style logs "Backing style added: blank"** after "Song style duplicated":
  `BackingSession.pickHeld`'s own breadcrumb, which `duplicateSongStyle` should be able to leave out.

# Improvements

- **Starting with a large library**: every start reads and parses every song before the list shows. On the web, 3,000
  songs take 3.0–3.6 s at full speed and 8.6 s and 16.1–16.6 s at 4x and 6x CPU throttling, against 1.8, 2.8, and
  5.2 s for the demo library. The scan now counts as the loading page's progress and reads each song once; what is left
  is the choice of a summary cache (a stored file). Plan: [large-library-start.md](plans/large-library-start.md)
- **Opening very long songs on the Visual pane**: a song written as one block of 2,000 lines is composed whole, 2.4 s
  without a frame at 4x on the web; window the rows inside a part. Plan: [editor-typing-cost.md](plans/editor-typing-cost.md)
- **A first sync's downloads listing the songs folder once each**: for 3,000 songs, about 4.5 million names listed under
  the library lock. Estimated only, so nothing changes until the Mac's measured first sync shows it is worth it.
  Plan: [first-sync-listing.md](plans/first-sync-listing.md)
- The appearance / disappearance of the "Adjusted for the library" / "Adjusted for this setlist" message + button row both for the Playing
  and the Metronome bottom sheets causes UI components that are being used to move, which is bad UX. Find a better solution,
- If the Song details screen's dock only has the Metronome enabled and nothing else, there is no way to way to trigger the "Move to song file" feature
- **A song's first open without dropped frames**: a new user's first open of a demo song drops frames on a phone.
  Measure what they are lost to, do that work before the tap or off the frame, and show a loading state in the
  content area only where a slow open is foreseen. Plan: [song-first-open.md](plans/song-first-open.md)
- **Sheet music kept between opens**: a tune engraved once is read back the next time instead of engraved again.
  Written and reviewed on the branch `wip/details-settle`, not landed: its gain was never timed on a quiet machine,
  and its restart test fails on the bug above about half of the time. Plan: [sheet-music-cache.md](plans/sheet-music-cache.md)
- **A song's length from its backing, the rest**: a song with an `abc` tune gets no calculated length (its bars are
  not handed to the count: the owner's call whether a tune's length counts), auto-scroll still paces by a written
  `{duration}` only, and the import's preview does not show it.
- **The window's size and place are not remembered** between launches, on any desktop.

## Long-term

- **Notes and markups on music**: the ability to make notes and markups on a song's music.
- **External monitor support**: an audience screen (a projector, a TV, or a monitor) showing the song in big text,
  with the app as the controller. Plan: [audience-screen.md](plans/audience-screen.md)
- **Importing sheet music from MusicXML** (`.musicxml` and `.mxl`, which every notation app exports) as a song with
  its notation and, where the score has lyrics, a chord sheet of its verses; PDF sheet music stays out (it needs OMR).
  Plan: [musicxml-import.md](plans/musicxml-import.md)
- **Multi-cursor support in the editor**: multiple carets and column selection.
  Plan: [multi-caret-editor.md](plans/multi-caret-editor.md)
- **The sync engine as a library**: sync, its providers, and the storage they need moved into
  app-agnostic `:libs:sync:*` modules, so later apps (a diary, a notes app) could share it and a new provider would be
  one library module. Parked until a second app is being built.
  Plan: [sync-library-extraction.md](plans/sync-library-extraction.md)
- **An MCP server for a song's backing** (desktop only, off until switched on): the user's own assistant lists and
  reads songs, checks a text with the app's reader, and writes a backing, never a lyric line; what the `song-backing`
  skill does, without the repository. The running app serves it over the single-instance channel, and its own
  executable started with `--mcp` relays stdio to it. Starts with a spike answering `initialize` from Claude Desktop
  in the Mac App Store sandbox and from the MSIX: where the sandboxed one fails, it is not worth building.
