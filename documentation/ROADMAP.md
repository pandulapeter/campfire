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

- **Step grid of a style whose tracks differ in length**: the grid lights bar `barIntoSection mod grid.bars`, the
  longest track's pattern, so where the lengths do not divide each other (2 bars and 3 bars) a shorter track's row
  lights a cell of another bar than the one playing. Fixing it changes how long the grid is.
- The collapsed Setlist titles should be fully clickable rows, their touch target should cover the subtitle part too,
  maybe we can use full-width ripple effects underneath
- **Typing in long songs on the web**: letters can change places on slow computers, as they also did before 6.1.0: a
  regression of Compose 1.13, reported and reproduced there (CMP-11260, CMP-11268, CMP-11238). Not to be worked around
  any further: it waits for a Compose release that fixes it, which then lets the page's own scripts go
  (`app/web/CLAUDE.md`). What 6.1.0 does in Safari and on an iPhone is untried (`type_in_a_browser.mjs`).
- **Web start with a very large library**: 3,000 songs took 3 s more than an empty library in Chrome (5.8 s against
  2.6 s; 23 s at a quarter of the speed). Measured on 2026-12-18: listing the folder 1.2 s, reading 0.6 s, parsing
  2.8 s, building the lists under 0.2 s. Since then the chart copy of the songs holding a grid tells their notation
  from its lines (about three times faster on the JVM, some 1.5 s of the parsing by estimate, not measured again in
  Chrome). What is left is OPFS itself: in headless Chrome 3,000 small files list in 0.4 to 0.5 s and read in 2.4 s,
  the listing already one call with no work per entry. Next: the read path (`readScan`), and starting the reads while
  the names still arrive, which changes the `listForScan` / `readScan` contract and the scan's progress.
- **Memory of the Visual pane in very long songs**: it composes every part, so a song of 2,000 lines with backing on
  every section peaks at 465 MB on Android, near the 512 MB many phones allow an app with a large heap. Compose only the
  parts near the screen, keeping what dragging, jumps, and screen readers need of the others.
- Add ability to make notes / markups on music

# Improvements

- Add a master Play / Stop (Pause?) button to the Song details screen that controls the backing. Mixing the metronome's Play /
  Stop button with this functionality is misleading.
- Main navigation improvement: move Backings to the top-level, out of Tools
- Text mode should be removed from the Backings screen: all functionality should be reachable using the visual mode only
- Allow Backing charts to change tempo and time signature more than once
- Backing screen: the "Replace the chart" button's ellipsis should be removed
- The Backings screen's section editor should not allow changing the backing... Or should we allow multiple styles inside a backing instead?
- Backings screen, Chart region: the "Add section" button should look more like the visual editor's
- Add a way to change the style's time signature in the visual editor
- **Mac App Store update link opens the browser**: on macOS the update offer and the rating link hand
  `https://apps.apple.com/app/id6815160850` to `Desktop.browse`, so a default browser other than Safari shows the web
  page and needs one more press. Open `macappstore://apps.apple.com/app/id6815160850` through `/usr/bin/open`, waiting
  (bounded) for its exit status, and fall back to the https page when it is not zero, like `MicrosoftStoreLink.kt` on
  Windows. Needs a check on a Mac, in the sandboxed store build, that `open` both opens the App Store on the product
  page and reports an unknown scheme with a non-zero exit; and whether the App Store's update quits a running Campfire
  by itself, or the offer needs the Windows wording (`isClosingBeforeUpdateAsked`).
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
