<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation — ui/chart

A chord chart's controls: the chord lane, its section and bar sheets, and the edits they write, shown by the Backing
screen's chart part and the song editor's Visual pane (`ui/visual`).

- **The lane**: `%` signs and voltas stay as written. Chords are drawn in the reader's notation, written in the
  standard one.
- **A section's head is no button**: its pencil, right after the pill in a window of any width, opens its sheet.
- **A section's sheet** has nothing to save. Its name is written as typed, a run of typing one undo step, the reserved
  `none` marked and never written. The kinds' chips write the kind's name as the label in the reader's language, since
  a label is the player's words; every part keeps playing what it did (`withPlaysKept`). The shared picker stays only
  where a name is asked before anything is written. **A grid has no kind**: a kind is read back from a label that is a
  kind's name, localized or English.
- Its **Tempo and time signature** are written as the `{tempo}` and `{time}` lines before its grid (keeping every other
  section in its own); the sheet offers no style, nor a meter on the Backing screen (`ui/screens/backing`); the opening
  section's are the song's, with no reset. Half as long and Twice as long leave the tempo untouched; a refusal disables
  its pill and says why. The sheet follows a moved section.
- **An action whose result stands under its sheet closes it, and the result flashes** once the sheet has slid out
  (`SheetAftermath`, as a followed link's part does, no new animation), on the Visual pane and the Backing screen alike:
  Duplicate, Repeat bar (its section), Half and Twice as long, and a part's Repeat, Merge, Use chords of, and Add bars.
  A move keeps the sheet, the part flashing once it is closed. Such an action is pressed once: a sheet stays tappable
  while it slides out (`SectionAction`).
- **A section is dragged** as a setlist's row is but slower; the move is written on the drop, one edit.
- **One control adds a section at a place** (the owner's): `AddHereLine`, a plus on a hairline before the first
  section, between every two, and after the last, on the Visual pane and the Backing screen alike, always shown (touch
  has no hover); only the menu hung from it differs. No other Add section button. A section added before another writes
  no tempo or time signature, playing in what is in force there, every other section keeping its own; it holds the chord
  sounding there, the first the chord the lane opens on.
- **A lyric section's backing** (on the Visual pane): No backing writes `none` only where a hidden grid's label would
  bind the part otherwise. A tab offered is never folded. A tune is never marked matching: only the tune's performance could tell. Parts are numbered
  whatever the reader's setting. An edit the chart offers rather than makes is a
  `SuggestionCard`.
- **Words**: here, on the Visual pane, and in their sheets a chart is made of bars, and a section (never a "part") is
  "played over the bars of" one, never "sung" (not every section is sung); "grid" is left to Text's quick buttons, the
  reader, and the format. The code and the format keep "sung over" (`x_campfire_over`). No colour links a grid to its
  sections: text says which.
- **A grid's title** (`sectionTitleOf`) is the same on its head, its sheet, the suggestion, the "Played over" note, and
  the sung-over sheet's rows.
- **A hidden grid's head** says it is hidden (`backing_hidden_note`; `backing_hidden` stays Text's action). Its play
  chip plays the song from the first bar it is heard under a part; one heard nowhere has none. While a part played over
  it is heard, it shows that play as at a place of its own; a shown grid shows nothing then, the part showing it.
- Removing a section's last bar removes the section (never the lane's last bar).
- **A section's bars are as wide as its widest** (`laneSectionLayoutOf`), whatever rows that costs, in columns down
  its rows and lines, a line on several rows sharing its bars out evenly (two and two). No bar is ever as wide as two
  others (the owner's: it reads as twice as long, and leaves a gap or a stranded bar). Only a bar wider than a row
  shrinks its text (to ¾), then wraps it. A name is never ellipsized.
- **The bar lit is the one heard**, matched by grid, `line`, and `bar`, so a repeat lights its written bars on every
  pass.
- **A bar's sheet** has nothing to save and offers only what a grid can say: a half held is written out. More parts
  hold the chords where they started, fewer keep those starting a part.
- **The chord picker**: a suggestion picked writes and closes (a place, a chord, done); a root or quality picked writes
  and stays. A new root drops the bass, a new quality keeps it. The caret returns to the typed field only with a
  hardware keyboard, never raising a touch keyboard. A chord name drawn alone is in a left-to-right isolate, so `E♭`
  never reads `♭E` in a Hebrew interface.
- Breadcrumbs never name a section.
