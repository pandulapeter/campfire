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
  case. The next failure's log prints what settles it ("Compile every platform").
- **A laptop with a touchscreen gets no keyboard shortcut hints on the web** (the Save tooltip among them):
  `Platform.wasmJs.kt` takes any `navigator.maxTouchPoints` above zero for a phone; asking for the primary pointer
  (`pointer: fine`) is the likely fix, each `isDesktopPlatform` use checked.
- **An import cut short by Android killing the app** says nothing on the next start, though the web says it was
  interrupted, as `ui/screens/importReport` rules for every platform; nothing is lost, and importing again skips what
  was written.
- **A tab in pasted plain text that writes its techniques in capitals** inside the staff (`B|--3H5P3--`) is not read as
  a tab and splits into pieces (`chord-sheet`'s `convert/LineKinds.kt` takes lowercase only); to be changed only with
  the import corpus at hand, checking that a technique row still never votes on the notation.
- **A reader using German notation who saves a standard song** still gets a tab's hammer-on `H` written as `B` (the
  song's chords are safe).
- **Android's media card names the tempo and meter as the artist** ("by 236 BPM · 6/8", TalkBack too): System UI shows
  the notification's text where the artist is missing, so leaving it out is not expected to help, and it reads no
  subtitle field; to be tried on a device (`CampfireMetronomeService`).

# Improvements

- **Starting with a large library**: every start reads and parses every song before the list shows. On the web, 3,000
  songs take 3.0–3.6 s at full speed and 8.6 s and 16.1–16.6 s at 4x and 6x CPU throttling, against 1.8, 2.8, and
  5.2 s for the demo library. A start slower than 30 s offers a Retry that starts it over. First the scan counts as
  progress, then a profile. Plan: [large-library-start.md](plans/large-library-start.md)
- **Typing in very long songs**: on the Visual pane a letter still reads the whole song several times, and a song
  written as one block is composed whole. Measure first, then read each text once. Plan:
  [editor-typing-cost.md](plans/editor-typing-cost.md)
- **A first sync's downloads listing the songs folder once each**: for 3,000 songs, about 4.5 million names listed under
  the library lock. Estimated only, so nothing changes until the Mac's measured first sync shows it is worth it.
  Plan: [first-sync-listing.md](plans/first-sync-listing.md)
- **One timing helper for the tests**: the cost-in-proportion helpers move from five hand-kept copies to one
  `:libs:testing` module. Plan: [shared-timing-helper.md](plans/shared-timing-helper.md)
- **Resuming a backing from Android's notification, lock screen, or headphones**: Pause there keeps the backing's place
  but ends the media session, so nothing is left to press to resume it. Keeping the session paused with a Play action
  that resumes the backing would fix it, if a paused session is wanted (`CampfireMetronomeService` has no paused state).
- **The import review lists songs in the order they arrived** (a zip's own, often "Song 10" before "Song 2"), where the
  lists sort titles with numbers by value; sorting the review by title too.
- **The pre-commit build compiles tests for the desktop JVM only**, so a common test that compiles there but not on the
  web or iOS reaches CI (`String(CharArray)` on 20 December 2026): compiling the changed modules'
  `compileTestKotlinWasmJs` in `.githooks` would catch it before the commit.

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
