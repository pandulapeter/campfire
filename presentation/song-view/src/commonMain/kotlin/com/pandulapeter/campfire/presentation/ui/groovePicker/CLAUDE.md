<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation — ui/groovePicker

The groove picker (`GroovePickerSheet`): the built-ins, the library's grooves (Yours), and the songs' styles (From songs)
of a meter, in three tabs, with a search.

- **Two vocabularies.** On the Backing screen (the groovebox) it is the Style picker: the groove the draft plays is
  marked, and New groove sits in the header. **In a song's context** a groove is the song's own and the tabs list
  **starting points**, titled Starting point, the song named under it where the sheet is about one song (song details'),
  and marking nothing (a pick is a copy that is the song's): the song editor's style pill and song details' sheets
  (`GrooveStartSheet`). Each leads every tab with **From scratch** (`ActionListItem`, `ic_add`, as the grooves sheet's
  New groove) in place of the header's button: an action, not a result, so it stays while a search narrows the list. A
  sheet closed without a pick leaves a breadcrumb.
- **A groove is browsed for**, so the search takes no caret as the sheet opens, in either vocabulary: the keyboard would
  cover the list it is opened to look over.
