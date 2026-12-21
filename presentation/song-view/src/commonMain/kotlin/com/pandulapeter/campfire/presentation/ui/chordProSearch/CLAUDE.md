<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation — ui/chordProSearch

Find and replace in a ChordPro text field: the song editor's (`ui/screens/songEditor`).

- Ctrl / Cmd + F and + R open it and switch modes; on the web the shell keeps the browser's find bar and reload from
  both while the editor is on top. F3 and Shift + F3 step to the next
  and previous match anywhere in the sheet (in the editor they open Find), Enter and Shift + Enter from the query, in
  both modes.
- `EditorSearchSheet` is not a `DialogType`, so it counts itself into `OverlayState`: Escape and the browser's Back
  close it before leaving the editor. Its state is saved with the field.
- A search over the Visual pane switches to Text. The current match is the first at or after the field's selection
  (wrapping); reaching a match selects it, so typing searches on from it, and a query with no match left collapses that
  selection to its start, so nothing looks found and a letter taken back finds the same match. A one-line selection opens as the query, also
  from a menu, whose popup takes the focus and so collapses the field's selection first (`keepsSelectionForSearch`, on
  the song editor's field). The query opens selected, and the replacement whenever the sheet turns to replacing, so the
  first key typed replaces what an earlier search left. Case-insensitive unless Match case, never overlapping. Replace
  all is one edit.
- The current match is revealed in the strip above the sheet, again when the strip settles at another height, debounced
  so the slide doesn't scroll per frame. While open, the field gains the covered height as room after its last line,
  shrunk only once the text has scrolled back above it, so closing slides rather than jumps.
