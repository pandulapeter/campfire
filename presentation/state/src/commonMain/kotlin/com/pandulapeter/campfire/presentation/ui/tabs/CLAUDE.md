<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->


# :presentation — ui/tabs

Tabs follow the instrument; how a tab is moved, and which staffs get a notice, is `chordpro/tabs/CLAUDE.md`'s.

- A tab written for an instrument (`{start_of_tab-ukulele}`) is its players' alone, by ChordPro's rule for every
  selector (`chordpro/syntax/ChordProConditionals`), with no fallback to another instrument's; the families match
  (7/8/12-string → guitar, 5-string bass → bass). A tab with no selector is everybody's, moved to each instrument.
- Staff instrument: its selector, else the player's if string counts match, else bass (4–5) / guitar (6–8), unless its
  string names are another instrument's open strings (`A E C G` → ukulele).
- Keyboard and violin hide tabs with a line saying so; Other shows those with no selector as written. **No switch** for any of it, no
  "show as written" toggle, and nothing a song says of its tuning (an import's `{meta: tuning}` is only kept) moves
  its tabs: the owner's rulings, as the staff's string names are its tuning.
- Details, PDF, and the editor's Visual pane follow it; the editor's field only renames strings in the reader's notation. The Tab
  button's staff is stored in standard notation on Save.
- Sheet music's tab staves follow the same player (`abcTablature`): its strings and the capo the frets are counted
  from (`tabCapoFor`), names in the reader's notation. How abc2svg
  is made to fret them is `libs/abc/implementation/CLAUDE.md`'s.
- **Heard as written**: a tab plays on its own instrument in its own tuning, whatever the reader's (`chordpro/tabs`,
  `ui/backing`); only what is drawn follows the instrument, so the light is found through the move (`ui/songView`).
