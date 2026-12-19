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

- **Typing in long songs on the web**: letters can change places on slow computers, as they also did before 6.1.0: a
  regression of Compose 1.13, reported and reproduced there (CMP-11260, CMP-11268, CMP-11238). Not to be worked around
  any further: it waits for a Compose release that fixes it, which then lets the page's own scripts go
  (`app/web/CLAUDE.md`). What 6.1.0 does in Safari and on an iPhone is untried (`type_in_a_browser.mjs`).
- **Web start with a very large library**: 3,000 songs took 3 s more than an empty library in Chrome (5.8 s against
  2.6 s; 23 s at a quarter of the speed). Measured on 2026-12-18: listing the folder 1.2 s, reading 0.6 s, parsing
  2.8 s, building the lists under 0.2 s. Since then the chart copy of the songs holding a grid tells their notation
  from its lines (about three times faster on the JVM, some 1.5 s of the parsing by estimate), and the scan reads each
  file through the handle its listing gave (a quarter less of the read path in headless Chrome, 2026-12-19). What OPFS
  costs now is one `getFile()` and one `arrayBuffer()` per file; a worker's sync access handles (three times slower),
  `text()`, larger batches, a pool, or reads started while the names arrive (within the noise) gained nothing. Next:
  time the whole start again in Chrome and see what parsing still costs.
- Add ability to make notes / markups on music

# Improvements

- Song details -> backing playback should support pause and resume.
- **Backing as a main screen, out of Tools** (built on the pushed branch `backing-main-screen`, not landed):
  after Setlists, the Tools item keeping the Metronome, Tuner, Chords, and Scales. A phone's bar then holds five
  items of some 66 dp at 360 dp, where labels are cut even at 75 % (`NavigationLabelsTest`): "Backing" in Romanian,
  French, and Ukrainian at the default text size, some twenty labels at 1.3×. To be decided first: its own item only
  on rails, a lower `MIN_NAVIGATION_LABEL_SCALE`, a label on the selected item alone, or shorter translations.
- The Backings screen's section editor should not allow changing the backing... Or should we allow multiple styles inside a backing instead?
- **Windows: close Campfire after the Store opens for an update**: not done, because the app cannot prove that the
  Store's page opened: the Store's process and window can already exist, and asking which window is in front needs
  native calls (no JNA; FFM is a preview on JDK 21). Unknown: whether the Store's update closes the packaged Campfire
  itself (Microsoft's guidance says so; the owner saw it fail), whether the JVM started by the MSIX launcher counts as
  the package's process for that, and whether `RegisterApplicationRestart` would bring it back. Until then the Windows
  offer asks the user to close Campfire.

## Long-term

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
