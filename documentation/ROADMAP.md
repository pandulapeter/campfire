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
- Update the screenshots
- Address the points raised [here](https://github.com/pandulapeter/campfire/issues/27)
- **The song editor's Visual pane at parity with Text**: the pane shows and edits whatever the file holds (nothing
  hidden, a tab, tune, or line it has no drawing for typed in place as written, no Edit in Text) and makes whatever
  the Shortcuts make (one Add menu, changes as chips, annotations, a chord row's marks, a note's look, pictures,
  formatting). Find, selections of several lines, and a tab's notes edited on its staff stay Text's.
  Plan: [visual-pane-parity.md](plans/visual-pane-parity.md)
- **A tempo or time change no longer starts a page**
  ([#26](https://github.com/pandulapeter/campfire/issues/26)): a later `{tempo}` or `{time}` is a line where it stands,
  and in pages the click plays what most of the screen is in. Plan: [time-change-pages.md](plans/time-change-pages.md)
- [Persian support](https://github.com/pandulapeter/campfire/issues/23)
- The iOS overscroll effect causes  items to disappear
- The iOS overscroll effect looks weird with the sticky headers
- **ABC tunes played, what is left**: on the song editor's Visual pane, a tune in its loop and lane, its Edit backing
  row, and tunes offered to a lyric row to sing over; a tune's own style (an attribute on `{start_of_abc}`, a stored
  format: the owner's call). Plan: [abc-playback.md](plans/abc-playback.md)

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
