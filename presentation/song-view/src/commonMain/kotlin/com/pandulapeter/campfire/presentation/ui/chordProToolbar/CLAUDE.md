<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation — ui/chordProToolbar

The Shortcuts rows over a ChordPro text field: the song editor's (`ui/screens/songEditor`) and the Backing screen's Text
side's (`ui/workbench`), kept here so that both write with the same buttons.

## The Shortcuts rows

- A button or menu entry for every directive `ChordProParser` understands and the app shows, in two rows about as long
  as each other: the second holds what goes into nearly every line (chords, formatting, sections in song order), the
  first what a song needs now and then. What is reached for less often goes into a menu rather than lengthen its row.
  Sheet music is named like the reader's section, not for its notation.
- Buttons and menus **take no focus**, or the keyboard closes on every tap and the insertion lands where the caret used
  to be. The rows scroll sideways rather than wrap.
- A write that leaves a value to type (a new selection, or the caret inside braces or brackets) brings the keyboard up
  and scrolls to it, even if the user had put it away; sections, tabs, Repeat chorus, wrapping a selection, and the
  formatting buttons never do.
- Everything in braces goes on a line of its own (the only way ChordPro reads a directive); a comment around several
  selected lines makes each one a comment of its own, blank lines dropped. A picture's directive goes after the caret's
  line once the picture is kept, never splitting a line.
- **Attachment** shows only where Image is (not read only mode) and the Attachments switch is on; its
  `{meta: attachment …}` is written into the header only once the file is kept.
- Deliberately absent: `{new_song}` (one song per editor), `{new_page}` / `{column_break}` (Campfire flows sections into
  columns itself). `{transpose}` is offered only as **Key change**, at the caret, never in the header: one at the top
  would silently shift every chord away from what the file spells.
- Header directives don't write at the caret: `ChordProHeader` picks the line (in the row's order, never moving the
  user's own arrangement). **No button is ever disabled**: one for a directive the file already carries once (any
  spelling, anywhere) selects that line's value; Tag, Language, and Link add another. A selection is *copied* in as the
  value (one line, no braces), since it stays part of the song. Tempo and Time signature go into the header while it has
  none of their kind, else at the caret's line as a change.
- A strum pattern is an empty `|S` row, never a ready-made pattern (the buttons write scaffolding, not music).
- **Backing** shows only while Backing tracks is on. New style names the new style as the song's only where the song
  names none. Each button selects what exists or starts the line.
- **Named section** sits beside the one-tap kind buttons, which stay, since most sections need no name.
- A verse, chorus, or other part never goes inside another: with nothing selected it is written after the section the
  caret is in. Around a selection it goes where the selection is.
- Chord and Annotation pressed inside brackets select what they hold, never nest.
- Tab writes one empty bar in standard tuning (the player's instrument's, a guitar's for a fretless one), whatever the
  player's tuning; Sheet music sits beside it and, with nothing selected, writes `X:1`, the song's meter, `L:1/8`, and
  its key as root, minor, or mode in standard letters (abc2svg draws nothing without `X:`, fails on `K:H`, and reads
  `K:A-moll` as A major). With a selection either only wraps it.
- **Who it’s for** is the editor's writing mode, held by the editor for both panes, never stored (Any each time it
  opens). Set, the button shows the instrument's name (no colour of its own). It rewrites nothing: only what the rows
  start afterwards is written for it; header directives, markup, a key change, and colours never follow it.
- Chord color and Text color offer the pure names (`yellow`, `cyan`) too: the reader moves each to a shade that reads
  on the theme. A bare directive after the selection ends the colour where the selection did.
- Chord shape asks which instrument (every one with shapes, no Any, the twelve-string a guitar) and writes a `{define}`
  into the header, **always the standard-tuning shape** (ChordPro gives a definition no tuning): the player's choice,
  else the app's first, frets selected; or moves to an existing line's frets. With the caret in no chord it writes a
  placeholder C, name selected (a line to edit teaches the syntax).

## The second row follows the caret (`EditorCaretContext`)

- **A line's buttons name its parts; with the caret inside a part, the row lists its values.** A value or a step picked
  is written there and the caret moves past it; a part named is selected, or added (quoted, other attributes kept in
  order) and selected, the keyboard brought up. Every write is the stretch that changed (`ChangedStretch`), one undo
  step. Worked out off the main thread (`rememberCaretContext`), once typing rests (a caret moved at once,
  `caretContextsOf`, tested): typing a chord into a long song would parse it per key; the row crossfades only when the
  kind changes, a label (not a button) naming it, and the content row keeps its scroll.
- A built-in style is shown by name and written as its id. A sung-over line never offers the reserved `none` as a
  grid's name (No backing writes it). `times` is written only when picked. The backing's contexts follow the Backing
  tracks switch; a chord, a `{time}`, and a grid's rows do not.

## Folding

- Windows whose shorter side is under 600dp open with the Shortcuts folded (shorter side, not width class: a phone on
  its side is "wide" but has the least height). On small screens and short windows they fold once when the keyboard
  appears; closing it does not restore them. The chevron stays reachable while typing.
- The chevron is there on Text alone, leaving (and coming back) animated, its gap closing with it. Above compact width
  it is labelled "Shortcuts" (a noun, so its width doesn't change as it turns).
