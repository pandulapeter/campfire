<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation — ui/screens/songEditor/toolbar

The editor's Shortcuts rows and its control row.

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
  selected lines makes each one a comment of its own, blank lines dropped. Image is a menu on every
  platform (Photos where there is a photo library, Files, From a link); its pictures' directives go after the line the
  caret is on (above it at a line's start) once they are kept, never splitting a line. From a link asks for an `https`
  address in a sheet (`PictureLinkSheet`) and downloads it under the progress bar, kept as a picked picture is.
- **Attachment** sits after Link (Tag, Language, Link, Attachment), only where Image is (not read only mode) and the Attachments
  switch is on. It picks one file of any type (`FilePicker.pickAttachment`), keeps it on the draft shelf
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
- Grid offers a grid or a strum pattern: an empty `|S` row, never a ready-made pattern (the buttons write scaffolding, not
  music), added to the grid the caret is in. Its menu also holds Chart from chords (the chords of the section at the caret, a
  bar each and a row per line, written after it; nothing where it has none) and Backing style (the first built-in of
  the song's meter as a style of its own; where the song names one, the caret put on that line; gone with Backing tracks). **In a grid the second row holds what its rows are made of** (strokes in a
  strum row), since brackets and markup mean nothing there.
- **Named section** ends the sections' group: the shared picker (`ui/sections`' `SectionPickerSheet`, the Backing
  section sheet's too) on Verse, the kind written as the environment and an optional name of the section's own as its
  label (`{start_of_verse: label="Verse 2, quiet"}`, `ChordProSectionStarts`), where the kind's button would write.
  The one-tap kind buttons stay, since most sections need no name.
- A verse, chorus, or other part never goes inside another: with nothing selected it is written after the section the
  caret is in. Around a selection it goes where the selection is.
- Chord and Annotation pressed inside brackets select what they hold, never nest.
- Tab asks what the tab is for (Any, or a fretted instrument → `{start_of_tab-<id>}`, closed by plain `{end_of_tab}`)
  and writes one empty bar in that instrument's standard tuning (Any: the player's instrument's, a guitar's for a
  fretless one), whatever the player's tuning. With a selection it only wraps it.
- Sheet music sits beside Tab and asks the same (Any, or any instrument but Other → `{start_of_abc-<id>}`). With
  nothing selected it writes `X:1`, the song's meter, `L:1/8`, and its key as root, minor, or mode in
  standard letters (abc2svg draws nothing without `X:`, fails on `K:H`, and reads `K:A-moll` as A major); with a
  selection it only wraps it.
- Chord color and Text color offer nine ChordPro colour names, the pure ones (`yellow`, `cyan`) too: the reader moves
  each to a shade that reads on the theme. Each writes `{chordcolour: <name>}` (or `{textcolour: <name>}`) before the
  selection (else an empty line) and a bare one after it, so the colour ends where the selection did.
- Chord shape asks which instrument (every one with shapes, no Any, the twelve-string a guitar) and writes a `{define}`
  into the header, **always the standard-tuning shape** (ChordPro gives a definition no tuning): the player's choice,
  else the app's first, frets selected; or moves to an existing line's frets. With the caret in no chord it writes a
  placeholder C, name selected (a line to edit teaches the syntax). The preview's Chords section shows every definition,
  each on its own instrument, whatever the switches.

## Folding

- Windows whose shorter side is under 600dp open with the Shortcuts folded (shorter side, not width class: a phone on
  its side is "wide" but has the least height). On small screens and short windows they fold once when the keyboard
  appears; closing it does not restore them. The chevron stays reachable while typing.
- The chevron is there on Text alone, leaving (and coming back) animated, its gap closing with it. Above compact width
  it is labelled "Shortcuts" (a noun, so its width doesn't change as it turns).
