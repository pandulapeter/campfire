<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation — ui/stylePicker

The style picker (`StylePickerSheet`): the built-ins, the library's styles (Yours), and the songs' styles (From
songs) of a meter, in three tabs, with a search.

- **Two vocabularies.** On the Backing screen (the groovebox) it is the Style picker: the style the draft plays is
  marked, and New style sits in the header. **In a song's context** a style is the song's own and the tabs list
  **starting points**, titled Starting point, and marking nothing (a pick is a copy that is the song's): the song
  editor's style pill and its style sheets (`StyleStartSheet`). Each leads every tab with **From scratch**
  (`ActionListItem`, `ic_add`, as the styles sheet's New style) in place of the header's button: an action, not a
  result, so it stays while a search narrows the list. A sheet closed without a pick leaves a breadcrumb.
- **A library style is renamed and deleted from its Yours row**, in every host: a three-dot menu at the row's end
  (`LibraryStyleRowMenu`, a click target of its own, the row's press still picking) with Rename style (the
  `StyleNameSheet`, refusing another library style's name and `none`) and Delete style (a `ConfirmationDialog`; songs
  keep their own copy). The question is held by the list, outside its rows, which a rename or a sync may dispose of; the
  picker stays open under it. Built-in and From songs rows have no menu, and no row has one in read only mode
  (`BackingStyles.isLibraryReadOnly`).
- **A style is browsed for**, so the search takes no caret as the sheet opens, in either vocabulary: the keyboard would
  cover the list it is opened to look over.
- **Every pill that changes a style is a `StylePill`**: the shared `PickerChip` led by the style mark (`ic_backing`)
  the Visual pane's style chips carry, so a control picking, starting, or pouring a style reads as one everywhere. Not
  the style editor's Start from… (`StyleStartControls`): it acts on the style already open, so it is a plain `PickerChip`.
