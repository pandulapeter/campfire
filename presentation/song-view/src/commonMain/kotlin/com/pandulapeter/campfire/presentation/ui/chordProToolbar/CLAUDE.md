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
- Two sets (`EditorShortcuts`): the song editor's, every directive; the Backing Text view's, only what a style and a
  chart are written with (the list in `EditorShortcuts`' KDoc); the caret contexts are the same in both.
- Buttons and menus **take no focus**, or the keyboard closes on every tap and the insertion lands where the caret used
  to be. The rows scroll sideways rather than wrap.
- A write that leaves a value to type (a new selection, or the caret inside braces or brackets) brings the keyboard up
  and scrolls to it, even if the user had put it away; sections, tabs, Repeat chorus, wrapping a selection, and the
  formatting buttons never do.
- Everything in braces goes on a line of its own (the only way ChordPro reads a directive); a comment around several
  selected lines makes each one a comment of its own, blank lines dropped. Image is a menu on every platform (Photos
  where there is a photo library, Files, From a link); its pictures' directives go after the line the caret is on (above
  it at a line's start) once they are kept, never splitting a line. From a link asks for an `https` address in a sheet
  (`PictureLinkSheet`) and downloads it under the progress bar, kept as a picked picture is.
- **Attachment** sits after Link (Tag, Language, Link, Attachment), only where Image is (not read only mode) and the
  Attachments switch is on. It picks one file of any type (`FilePicker.pickAttachment`), keeps it on the draft shelf
  (`EditorImages.attach`, through `AttachmentIntake`), and adds `{meta: attachment <file> <picked name>}` to the header
  once kept, through `ChordProAttachments.setAttachments` (where Link writes, one undo step); a refusal is a snackbar.
- Deliberately absent: `{new_song}` (one song per editor), `{new_page}` / `{column_break}` (Campfire flows sections into
  columns itself). `{transpose}` is offered only as **Key change**, at the caret, never in the header: one at the top
  would silently shift every chord away from what the file spells.
- Header directives don't write at the caret: `ChordProHeader` picks the line (in the row's order, never moving the
  user's own arrangement). **No button is ever disabled**: one for a directive the file already carries once (any
  spelling, anywhere) selects that line's value; Tag, Language, and Link add another. A selection is *copied* in as the
  value (one line, no braces), since it stays part of the song. Tempo and Time signature go into the header while it has
  none of their kind, else at the caret's line as a change.
- Grid offers a grid or a strum pattern: an empty `|S` row, never a ready-made pattern (the buttons write scaffolding,
  not music), added to the grid the caret is in, and Grid from chords (the chords of the section at the caret, a bar
  each and a row per line, written after it; nothing where it has none).
- **Backing** follows Grid while Backing tracks is on: Style (the song's own `{x_campfire_style}`), New style (the
  first built-in of the song's meter as a block of its own under a free name, `Folk 2`; named as the song's style only
  where it names none), Add track (to the style line at the caret, else the first; New style where there is none),
  Sung over (an empty `{x_campfire_over: }` first in the lyric section at the caret), Section's style, and Not shown in
  the song (the grid at the caret). Each selects what exists or starts the line; one with nothing to act on only logs.
- **Named section** ends the sections' group: the shared picker (`ui/sections`' `SectionPickerSheet`, the Backing
  section sheet's too) on Verse, the kind written as the environment and an optional name of the section's own as its
  label (`{start_of_verse: label="Verse 2, quiet"}`, `ChordProSectionStarts`), where the kind's button would write. The
  one-tap kind buttons stay, since most sections need no name.
- A verse, chorus, or other part never goes inside another: with nothing selected it is written after the section the
  caret is in. Around a selection it goes where the selection is.
- Chord and Annotation pressed inside brackets select what they hold, never nest.
- Tab asks what the tab is for (Any, or a fretted instrument → `{start_of_tab-<id>}`, closed by plain `{end_of_tab}`)
  and writes one empty bar in that instrument's standard tuning (Any: the player's instrument's, a guitar's for a
  fretless one), whatever the player's tuning. With a selection it only wraps it.
- Sheet music sits beside Tab and asks the same (Any, or any instrument but Other → `{start_of_abc-<id>}`). With nothing
  selected it writes `X:1`, the song's meter, `L:1/8`, and its key as root, minor, or mode in standard letters (abc2svg
  draws nothing without `X:`, fails on `K:H`, and reads `K:A-moll` as A major); with a selection it only wraps it.
- **Who it’s for** ends the first row (`EditorPlayersButton`, an icon): Any instrument or any instrument but Other
  (`ui/players`, the Visual pane's part sheet offering the same), written as ChordPro's conditional selector on the
  directive at the caret, else on the start of the section or grid it stands in (`ChordProConditionals.selectableLineAt`,
  never a tab's or a tune's start, which Tab and Sheet music ask for); a pick replaces any selector there, a negated one
  too. The caret is read only while the menu is open; with nothing to take a selector its entries are disabled.
- Chord color and Text color offer nine ChordPro colour names, the pure ones (`yellow`, `cyan`) too: the reader moves
  each to a shade that reads on the theme. Each writes `{chordcolour: <name>}` (or `{textcolour: <name>}`) before the
  selection (else an empty line) and a bare one after it, so the colour ends where the selection did.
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
- Values: a style's name (the song's styles, then Built-in: those of the meter, shown by name, written as id; in a
  section's line first one taking it out, named for the fallback: Song's style in a grid, Grid's style in a lyric
  section), a sung-over line's grid (the song's grid names, never the reserved `none`, then No backing writing it), its
  times (Automatic taking `times` off, the plain `{x_campfire_over: Name}` where only a name is left, then 1, 2, 3, 4,
  6, 8), a meter (`{time}`'s or a style's: 2/4, 3/4, 4/4, 6/8, 12/8), and a chord in brackets on a lyric line (the
  Visual pane's suggestions, in the field's notation).
- Lines: a track (its instrument's steps as the groovebox's dropdown offers them, typed over the step at the caret, then
  Bar line, Add track, and Fill), a style (Name, Time signature, Swing, Add track), a grid's start (Name, Style, Times
  played by repeat signs unless its bars write them, and the hiding toggle named for what it does), a sung-over line
  (Grid, Style, Times), a grid's rows (what they are made of), else the content row. `times` is written only when
  picked. The backing's contexts follow the Backing tracks switch; a chord, a `{time}`, and a grid's rows do not.

## Folding

- Windows whose shorter side is under 600dp open with the Shortcuts folded (shorter side, not width class: a phone on
  its side is "wide" but has the least height). On small screens and short windows they fold once when the keyboard
  appears; closing it does not restore them. The chevron stays reachable while typing.
- The chevron is there on Text alone, leaving (and coming back) animated, its gap closing with it. Above compact width
  it is labelled "Shortcuts" (a noun, so its width doesn't change as it turns).
