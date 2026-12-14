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
- **Top priority: one rule for every instrument selector, ChordPro's**
  ([issue 25](https://github.com/pandulapeter/campfire/issues/25)): a tab or sheet music written for one instrument
  (`{start_of_tab-ukulele}`) left out for everybody else by the rule every other directive follows, with no rule of
  its own moving it to the reader's instrument; a tab written for nobody in particular is still moved.
  Plan: [tab-selectors-as-conditions.md](plans/tab-selectors-as-conditions.md)
- Update the screenshots
- Address the points raised [here](https://github.com/pandulapeter/campfire/issues/27)
- Setlists should be fully collapsible folders
- **The song editor's Visual pane at parity with Text**: everything Text can do done on the song as it is drawn,
  reviewed for what is still Text's alone (lines continued over several, a chord row's marks, a block holding a grid
  and lyrics, directives, comments, tabs, and pictures).
- [Page break on time change](https://github.com/pandulapeter/campfire/issues/26)
- [Persian support](https://github.com/pandulapeter/campfire/issues/23)
- The iOS overscroll effect causes  items to disappear
- The iOS overscroll effect looks weird with the sticky headers
- **ABC tunes played**: a song's `abc` block heard at its place in the backing, its notes on a melody voice and the
  band on its chord symbols, timed by the bundled abc2svg; played from its heading, the note heard lit, and a lyric
  section sung over it with its guide melody. Plan: [abc-playback.md](plans/abc-playback.md)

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
