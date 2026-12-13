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
- Fix website issues: mobile support, the PDF export screenshot should use the proper color scheme. Sync should not be combined with the Visual editor
- The demo songs should make proper use of the backing feature
- "Song's backing style" -> "Reset" sounds off when setting one up for the first time
- Backing: Swing should be hidden when it's not applicable
- House of the Rising Sun: the Visual editor should recommend the Organ Solo's bars for the Verse sections, instead of the Intro
- We should properly highlight the text when the beginning of a section's first line is sung over the last chord from the previous section 
- Update the screenshots
- **The song editor's Visual pane at parity with Text**: everything Text can do done on the song as it is drawn,
  reviewed for what is still Text's alone (lines continued over several, a chord row's marks, a block holding a grid
  and lyrics, directives, comments, tabs, and pictures).
- Editor enhancement: typing an opening bracket should automatically add the closing one after the cursor
- [Page break on time change](https://github.com/pandulapeter/campfire/issues/26)
- [Conditional directives](https://github.com/pandulapeter/campfire/issues/25)
- [Persian support](https://github.com/pandulapeter/campfire/issues/23)
- The Create a song dialog should start with the keyboard up. Review all input fields for similar behavior
- The visual editor's Pase options should all use the trained model to remove junk lines
- Pasting a song from clipboard should have a loading state
- The iOS overscroll effect causes  items to disappear
- The iOS overscroll effect looks weird with the sticky headers
- Add a shortcut to the Visual editor that halves or doubles chord durations inside a grid
- **ABC tunes played**: a song's `abc` block heard at its place in the backing, its notes on a melody voice and the
  band on its chord symbols, timed by the bundled abc2svg; played from its heading, the note heard lit, and a lyric
  section sung over it with its guide melody. Plan: [abc-playback.md](plans/abc-playback.md)
- **Tabs played**: a tab heard on its own instrument where its bars are written evenly enough to read their rhythm (a
  bar that is not stays silent), at its place in the song when its file asks, or looped by itself to practice a
  picking pattern; the note heard lit. Plan: [tab-playback.md](plans/tab-playback.md)

## Short-term

- Add ability to make notes / markups on music
- **Page corpus labels fitted to their pages again**: pages collected again after their labelling runs kept the old
  answers on new lines (TITLE on "♪", the song span on a site's toolbar, on acordesweb.com, accordiespartiti.it,
  azchords.com, and classic-country-song-lyrics.com among others). Find the pages whose text changed since their runs,
  label them again (`teacher.py`), and have `merge` refuse answers older than their page, before the next retrain.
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
