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

## In progress
- **The page model's retrain with Persian songs**: its corpus is ready, and the training runs on the owner's Mac, never in
  CI. Plan: [page-model-persian-retrain.md](plans/page-model-persian-retrain.md)

## Short-term

- **Typing in long songs on the web**: letters can change places on slow computers, as they also did before 6.1.0
  (Compose 1.13, CMP-11260, CMP-11268, CMP-11238, none fixed upstream yet). A larger workaround is parked on the branch
  `web-typing-after-6.1.0`: it passes in Chrome and Firefox on the desktop but scrambles words typed on Android's
  on-screen keyboard, and is untried in Safari and on an iPhone. The fix belongs to Compose, where it is reported and
  reproduced; next is a run of `main` in Safari. Plan: [web-typing-after-6.1.0.md](plans/web-typing-after-6.1.0.md)
- **Web start with a very large library**: 3,000 songs take 3 s more than an empty library in Chrome (5.8 s against
  2.6 s; 23 s at a quarter of the speed). Measured on 2026-12-18: listing the folder 1.2 s, reading 0.6 s, parsing
  2.8 s, building the lists under 0.2 s. Of the parsing, most is the chart copy of the songs holding a grid
  (`ChordProChartCopy.chartOf` parses the whole song again for its first grid's tempo and meter): read those without
  a parse first, then look at the listing (`OpfsFileStorage.listForScan`).
- **Memory of the Visual pane in very long songs**: it composes every part, so a song of 2,000 lines with backing on
  every section peaks at 465 MB on Android, near the 512 MB many phones allow an app with a large heap. Compose only the
  parts near the screen, keeping what dragging, jumps, and screen readers need of the others.
- **Open with and double-click on Windows, for names outside the system's code page** (`ő` on a Western one,
  Cyrillic, emoji): Java hands `main` a `?` or a look-alike letter in each such character's place, so Campfire can only say it could not read the
  file. Read the command line with `GetCommandLineW` and `CommandLineToArgvW` in the web view helper, at the top of
  `main`, matching the recovered arguments to `args` from the end.
- Add ability to make notes / markups on music
- **External monitor support**: an audience screen (a projector, a TV, or a monitor) showing the song in big text,
  with the app as the controller. Plan: [audience-screen.md](plans/audience-screen.md)

## Long-term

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
