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
  (`app/web/CLAUDE.md`). Safari on a Mac and on an iPhone (simulator) keeps every letter, line break, and Backspace in
  order in a song of 2,000 lines.
- **An iPhone's suggestions and autocorrection on the web**: a suggestion tapped above the keyboard, or a word iOS
  corrects on a space, stays as it was typed, and what is typed next can land in the wrong place, inside a chord too.
  Safari gives the new word in the edit's `dataTransfer`, its `data` being null (`insertReplacementText`), and Compose
  1.13 reads only `data`; it also leaves autocorrection on in fields that switch it off. Handing Compose that text as
  `data` cured both when tried on the simulator, but it would go into `campfire-text-input`, which is ruled to grow no
  further: the owner's decision, else a report to Compose.
- **Compose 1.13.1, once it is released**: it fixes a crash on iOS where a text field loses focus with text still being
  composed, as Japanese and Chinese keyboards do (CMP-11242, met by about 1% of another app's users). Take it with the
  Skiko it names; the sibling crash on returning to the app (CMP-11241) waits for 1.14.

# Improvements

- **Starting with a large library**: every start reads and parses every song before the list shows. On the web, 3,000
  songs take 3.0–3.6 s at full speed and 8.6 s and 16.1–16.6 s at 4x and 6x CPU throttling, against 1.8, 2.8, and
  5.2 s for the demo library. The scan now counts as the loading page's progress and reads each song once; what is left
  is the choice of a summary cache (a stored file). Plan: [large-library-start.md](plans/large-library-start.md)
- **Songs past what the app handles well**: a song written as one block of 2,000 lines is composed whole on the Visual
  pane, 2.4 s without a frame at 4x on the web. Draw such a part in pieces, and where the app has a limit it cannot
  lift, say so rather than freeze.
- **A song's first open without dropped frames**: a new user's first open of a demo song drops frames on a phone.
  Measure what they are lost to, do that work before the tap or off the frame, and show a loading state in the
  content area only where a slow open is foreseen. Plan: [song-first-open.md](plans/song-first-open.md)
- **A song's length from its backing, the rest**: a song with an `abc` tune gets no calculated length (its bars are
  not handed to the count: the owner's call whether a tune's length counts). Auto-scroll keeps to a written
  `{duration}`: a backing's bars need not cover the lines sung over them (eight lines under a two-bar grid would pass
  in 4 seconds rather than 32), and its length ignores the reader's tempo, which the pace without a duration follows.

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
