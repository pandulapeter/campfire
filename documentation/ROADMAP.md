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

- White Room "Chorus style" backing: why only some of the instrument tracks get lit up during playback?
- The collapsed Setlist titles should be fully clickable rows, their touch target should cover the subtitle part too,
  maybe we can use full-width ripple effects underneath
- **No empty pill with collapsible sections off** (GitHub issue #33): a section with no name keeps its header pill, without the
  chevron it is there for, once "Collapsible sections" is off (`isHeaderShown` in `SongSectionContent.kt`). Leave the
  pill out while the setting is off; read only mode keeps it while the setting is on, so that the song does not move as
  that mode is switched.
- **Typing in long songs on the web**: letters can change places on slow computers, as they also did before 6.1.0: a
  regression of Compose 1.13, reported and reproduced there (CMP-11260, CMP-11268, CMP-11238). Not to be worked around
  any further: it waits for a Compose release that fixes it, which then lets the page's own scripts go
  (`app/web/CLAUDE.md`). What 6.1.0 does in Safari and on an iPhone is untried (`type_in_a_browser.mjs`).
- **Web start with a very large library**: 3,000 songs take 3 s more than an empty library in Chrome (5.8 s against
  2.6 s; 23 s at a quarter of the speed). Measured on 2026-12-18: listing the folder 1.2 s, reading 0.6 s, parsing
  2.8 s, building the lists under 0.2 s. Of the parsing, most is the chart copy of the songs holding a grid: its
  second parse, for the first grid's tempo and meter, is gone since (a song changing neither on the way), and the one
  left tells the notation its chords are written in (`ChordProNotation.convertText`), four times the summary's walk:
  tell that from the lines, then look at the listing (`OpfsFileStorage.listForScan`).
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
- Check that deleting an image / attachment reference in text mode also removes the file
- Sheet music and tab playback: bars that have already been played should be dimmed
- **Exact chord positions from pages that mark them** (GitHub issue #33): laminor.org draws a line at every chord
  change, an empty inline `<span>` between the lyric's letters, which the page reader ignores, setting each chord by its
  name's right edge instead, a letter or so early. Where a lyric row holds as many such markers as the chord row over it
  has chords, pair them by where they are drawn, from the right, and set the chords there; otherwise place them as now.
  Goes into `chordRowOver` (`PageDrawnLinesScript.kt`) and its copy in the iOS share extension (`PageText.js`), with a
  test in `PageSnapshotScriptTest`; no rule names the site. Links and shared pages only: copied text has no markers.
  Pages that only space their chords stay as they are.
- **Bold lyrics** (GitHub issue #33): a switch beside Line spacing, off by default, drawing every song's lyrics in bold for
  reading from a distance. Display only, the song files untouched. Chords are bold already, so check that they still
  stand out by their color and place alone.
- **A release that finishes sooner** (to be discussed before anything is built): the pipeline keeps its retries and
  fallbacks, but loses hours to macOS runner shortages, repeats tests that passed, and can skip the Apple stores after
  their tests pass on a later try; a real test failure on any platform is to block every store.
  Plan: [release-pipeline.md](plans/release-pipeline.md)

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
