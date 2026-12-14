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
- **The CLAUDE.md files hold rulings only**: no doc edit for what a change builds (its KDoc says it), a note after any
  edit that leaves one longer, and one cut of the 57 files past their budget to rulings, invariants, and constraints,
  each cut checked for lost rules.
  Plan: [claude-md-rulings-only.md](plans/claude-md-rulings-only.md)
- Update the screenshots
- **Chord change lines**: a line marking each chord change in the lyrics, as in the screenshot of
  [#27](https://github.com/pandulapeter/campfire/issues/27) (most useful in songs written from the right), behind a
  switch in the Song preferences.
- **The song editor's Visual pane at parity with Text**, what is left: a section holding a grid drawing and editing its
  other contents, a part of one item as its head alone, tabs, tunes, and lines with no drawing typed in place as written
  (Edit in Text gone, the toggle keeping the place), every line selected with the one-line row and More, Add under a
  selected line, pictures (Add → Picture, their sheet), annotations and a chord row's marks, changes as
  chips (Add → Tempo, Time signature, and Key change, colours drawn), a lyric part's timing on its head, and formatting.
  Plan: [visual-pane-parity.md](plans/visual-pane-parity.md)
- [Persian support](https://github.com/pandulapeter/campfire/issues/23)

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
