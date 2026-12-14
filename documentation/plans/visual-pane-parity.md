<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: the song editor's Visual pane at parity with Text

**Status:** in progress. Landed on 2026-12-14: step 1 but a grid section's other contents; step 2 but a part of one
item as its head alone (it waits for step 3, which takes its row's Edit in Text away); of step 4 a note's Move up and Move
down; of step 5 Add with Note, Tab, and Sheet music at the song's end and in a lyric part's sheet (Add bars stays a
button: it is a menu of names itself); of step 6 a note's look; of step 8 a lyric part's tempo and time signature in its
sheet, with the Backing tracks off too (not yet on its head, which wants every part's timing read in one pass:
`ChordProBlockTimings.timingOf` parses the whole song for one part).
Written against the code on 2026-12-14 (c2a3c13d58), from a read of the pane's code and
renders of a song holding every kind of content, at phone width and at the default desktop window. `ui/` is the
`com.pandulapeter.campfire.presentation.ui` package, in whichever `:presentation` module holds it; `chordpro/` is
`:libs:chordpro`.

## What parity means

Two sentences, and every step below serves one of them:

- **Visual shows and edits whatever the file holds.** Nothing a song file holds is missing from the page, and nothing
  on the page sends the player to Text.
- **Visual makes whatever the Shortcuts make.** Every button and menu entry of the song editor's Shortcuts rows has a
  way on the pane (the header's are the About the song sheet's already).

What only typing makes on Text (LilyPond, SVG, a text block, `{new_page}`, a `#` line) is shown and edited on Visual,
never made there.

## What is wrong today

Found in the code and in the renders; the numbers are the steps that fix them.

- **Content the pane never shows, with no hint that it exists** (1): a note, a picture, or a directive standing between
  sections (the common `{comment: Capo 2}` under the header among them); the words, notes, tabs, and pictures of a
  section that also holds a grid; a lyric section's own `{tempo}` and `{time}`; a text block's prose; `#` lines.
- **Content it shows and cannot touch**: a line continued over several is drawn and inert, with no affordance at all
  (4); a chord row with marks has no words to type, no Delete, and no Move (4, 7); an annotation is drawn but a press on
  it opens Add chord (7); a tab, a tune, a text block, and "Other lines" offer only Edit in Text (3).
- **What only Text makes**: an annotation, a note that is italic or boxed, a note anywhere but after a typed line, a
  picture, a tab, a tune, a tempo, time signature, or key change, bold, italic, underline, colours, a chord shape
  (5 to 9).
- **Rough edges in what is there** (2): a part of one item is named twice ("Tab" over a row saying "Tab", "Sheet
  music" twice, "Chorus (repeated)" over "Chorus", "Text block" over "Other lines"); "Other lines" says nothing of
  what the lines are; a chord row's bar lines are drawn
  italic, so `|` reads as a slash and `|: Am G :|` as "/: Am G :/"; a tab's style chip says "No style" where a grid's
  says "Automatic"; with the Backing tracks off a tab keeps its play button; a part's sheet names it three ways (the
  kind chips, an Other chip, and Rename, the last two opening a second sheet over the first), and the chip showing a
  name of the player's own both marks it and opens that sheet (6).

## The design

Six rules. Each replaces several special cases of today's pane; none adds a mode.

### 1. The page is the file, in order

Every line of the song's body belongs to one part and is drawn at its place. What stands between two sections is the
**lead** of the part after it (as that part's `{tempo}` and `{time}` already are), drawn above its head and moving with
it; what follows the last part is its tail. A section holding a grid is drawn as today, its bars under the grid's own
head, and then everything else it holds as a lyric part draws its own: its lines, typed into in place, its notes, tabs,
and pictures.

### 2. Press a thing to edit it, where it is

One gesture for everything, the one a lyric line already has:

| What | A press |
|---|---|
| Words | typed in place (today) |
| A chord, an annotation, a chord row's mark | its sheet (rule 5) |
| A note | its sheet (today), with its look |
| A picture | its sheet: Replace, its size and alignment, Remove |
| A change (tempo, time signature, key, capo, colour) | its sheet: the value's own control, Remove |
| A tab, a tune, a text block, any line the pane has no drawing for | **typed in place, as written** |

**As written** is the one new control (`VisualSourceField`), and it is what makes the first sentence of parity true for
good: the item's own lines, start and end line included, become a field at their place on the page, in the editor's
monospaced font with the field's highlighting, notation, and problems in the error colour (`ui/chordProField`'s
`ChordProTextField` over those lines alone), never wrapping, scrolling sideways, kept above the touch keyboard. A tab or
a tune stays drawn under its field and follows the typing once it rests, so a fret typed is seen on the staff. Typing
ends as a line's does (a press outside, Escape, the keyboard put away). A run of typing is one undo step of the
editor's field, written as the stretch that changed, as a typed line is.

An ASCII tab and an ABC tune are text by nature, and a player who writes one knows its letters; what the pane owes them
is the drawing beside the typing and not being sent to another screen. A tab's or tune's selector stays typed (its
start line is in the field), which keeps the ruling that it is never picked.

**Lines the pane has no drawing for are shown as they are written**, faded and monospaced (`# arranged by…`,
`{new_page}`, `{define: …}`, a LilyPond block), up to three lines and a count of the rest, in place of the "Other
lines" label. A player sees what they are without knowing ChordPro, and presses to change them.

**Edit in Text goes** (`LocalEditOnText`, `EditOnText.kt`, its strings and breadcrumbs): nothing needs it. In its place
the Visual / Text toggle keeps the place: Text opens with the caret on the first line of the part at the pane's top,
and Visual comes back to the part holding the caret (`fieldLineOf` already maps the draft's lines to the field's).

### 3. One row under whatever is selected

A line pressed anywhere but on a chord is **selected**: the quiet container behind it and its actions under it. Its
words are typed where they can be; a chord row with marks is selected with no caret. So every line can be moved and
deleted, which a marked row cannot today.

The row is one line in every window, never wrapping (today's wraps under a phone's keyboard, where height is
scarcest): **Chord**, **Add**, Move up, Move down, **More**.

- **More** is a dropdown: Bold, Italic, Underline (the words selected, else the line), Text color, Chord color, New
  section from here, Delete line. Ctrl / Cmd + B, I, and U toggle too.
- **A line continued over several** is written as one line by its first edit, in that edit's undo step: the file
  reads the same, and every writer keeps working on one written line. A line only looked at keeps its breaks.

A note, a picture, and an item typed as written have Move up, Move down, and Remove in their sheet's header or beside
their field, so anything standing in the wrong place can be walked to the right one, across parts, as a line is.

### 4. One Add

**Add** is one dropdown (`ui/visual`'s `AddMenu`), the same wherever it stands: under a selected line (adding after
it), in a part's sheet (after the part, where Add section below stands), and at the song's end beside Add section
(which stays a button of its own, a section being what is added nine times in ten; Add bars moves into the menu).

Note · Picture · Tab · Sheet music · Bars (with the Backing tracks) · Tempo change · Time signature change · Key change

- Each writes what the Shortcuts' button writes (`ui/chordProToolbar`'s insertions: the tab's empty staff for the
  player's instrument, the tune's `X:` scaffold in the song's key and meter, `{transpose}` for a key change), and
  follows Who it’s for where Text's does. Where an environment cannot stand inside the part, it goes after it.
- What is added is selected at once: a note's sheet opens, a tab or tune is typed into, a change's sheet opens,
  Picture opens the picture menu (`PictureSourceMenu`: Photos, Files, From a link) and writes once the picture is kept.
  `EditorImages.insertions` writes at the field's caret today; it takes the line to write after instead, from both
  panes.
- A part with no line offers Add beside "Type the words", so a note or a picture can open a part.

### 5. Small things are picked as chords are

- **A change is a chip at the place it takes effect**: an outlined tonal pill in the flow, named for what it sets
  ("90 BPM", "3/4", "Key change · +2", "Key: G", "Text color: red", "Text color ends"). Its sheet holds the control the
  app already has for that value (`TempoStepper`, `TimeSignaturePicker`, a semitone `Stepper`, the nine colour names)
  and Remove. A colour's line is drawn in its colour.
- **A part's own tempo and time signature** stay on its head as a grid's do, and a lyric part's sheet gets the grid
  sheet's Tempo and time signature (`SectionTimingControls`, over `ChordProBlockTimings`): one control for both,
  shown with the Backing tracks off too.
- **An annotation** is a chord made of words: the lyric chord sheet's typed field takes one behind a Words chip, written
  `[*…]`; drawn ones are pressed and dragged as chords are.
- **A chord row's marks** are picked from the same sheet, on a row that has no words: a row of chips under the picker
  (`|`, `|:`, `:|`, `%`, `N.C.`, and a repeat count), written as a token of the row. A mark pressed opens the sheet on
  it, with Remove; a chord or mark dragged lands between tokens, never inside one. Removing a marked row's last chord
  removes the row.
- **A note's look** is three chips in its sheet (Plain, Italic, Box, the Comment menu's three); `{highlight}` stays as
  written until one is picked.
- **A picture's sheet** shows it with Replace (the picture menu), the size and alignment the song view honours
  (`ui/pictures`: `width`, `scale`, `align`), a missing one's Download, and Remove. A missing picture is a row saying
  so, never nothing.
- **A chord's shape**: a Shape pill in the lyric chord sheet, opening the Chords screen's fingerings for that chord, a
  pick written as the song's `{define}` in the header as the Shortcuts' Chord shape writes it. Only if `ui/chords`
  holds a picker that can be reused whole; else this one stays Text's, and the pane's `CLAUDE.md` says so.

### 6. A name is typed where it is shown

A part's sheet, a grid's or a lyric part's, opens with its **name as its first control**: one field holding the name as
the head reads it, typed into in place and written as typing rests (one undo step per run, as a typed line), a reserved
`none` marked as the picker marks it. The kind chips stay under it as quick fills: a grid's writes the kind's name into
the field (a grid has no kind, `SectionPickerSheet`'s `isKindTheName`); a lyric part's sets its environment and clears a
label that only repeats the kind, the field's placeholder then the kind's name. The Other chip, Rename, and the second
sheet go (`SectionNames`, `VisualSectionNames`). `SectionPickerSheet` stays only where a name is asked before anything
is written: Add section's Other, Add bars, Add backing (`NewBarsNameSheet`, which offers the part's own name, the one
binding the part to its bars), and Text's Named section. A grid renamed keeps every part playing it, as Rename does today
(`withPlaysKept`).

## Stays Text's, on purpose

- **Find, and Find and replace**: a search of the file's text, directives included; it goes on switching to Text, and
  the toggle now keeps the place.
- **Selecting, copying, or cutting several lines**, and the planned multiple carets: a part is duplicated and moved
  whole, a line one at a time.
- **Editing a tab's notes on its staff.** A fret editor (durations, techniques, bar lines, per instrument) is a
  feature of its own size, not a parity gap; typed as written with the staff drawn under it is parity. To be weighed as
  a roadmap entry of its own once this plan is done, not proposed here.
- **Making** what only typing makes on Text (above).

## Decided by the owner

On 2026-12-14, each as recommended:

1. **A part's tempo and time signature are shown whatever the Backing tracks switch says**, on its head and in its
   sheet: the dock's tempo and the metronome read them without the backing, and hiding them would be the pane's one
   remaining silent hide. This replaces `ui/visual`'s rule that takes timing off the heads and sheets with the backing
   off (rewritten in step 8); styles and everything else of the backing stay hidden then.
2. **A continued line is written as one line when edited on Visual** (rule 3), rather than every lyric writer
   (`ChordProLyricWords`, `ChordProLyricChords`, `withLineJoined`) learning to edit across the breaks, for a layout of
   the source that no reader sees.
3. **What stands between sections moves with the part after it** (rule 1), never a part of its own with a head and a
   handle. A whole-song note under the header moves with the first part when that is dragged down; its own Move up
   takes it back.

## Steps

Each is landed by itself and leaves the pane better than it found it; 1 to 3 give the first sentence of parity, 4 to 9
the second. Every step updates `ui/visual/CLAUDE.md` (and `ui/chart`'s, `songEditor`'s where it reaches them), its
strings in every language, and its breadcrumbs (`Visual … added`, never words or chord names).

1. **Nothing hidden.** `chordpro/grid`'s `SongBlock` takes its lead and tail lines into `contents`
   (`ChordProSongBlockContents`, which starts at the block's first line today), a comment in an environment with no
   lyric line included; a block of grids draws its other contents under its bars (`VisualSong`, `SongPart.Grids`,
   `LaneSection` reading none today) and the block writers take it (`isTypedInto` refuses a block holding a grid); a
   text block's prose is drawn (`DRAWN_KINDS`); a missing picture is a row; lines with no drawing are shown as written,
   `#` lines too. Tested in `:libs:chordpro`: every body line of a song belongs to exactly one block's lead, contents,
   or tail, over the demo library and the parser's fixtures; a part moved, duplicated, or removed takes its lead.
2. **Heads that say a thing once.** A part that is one item (a tab, a tune, a picture, a text block, a recall) is its
   head alone, the item under it, no second row; a chord row's marks are drawn upright; a tab playing the song's style
   says what a grid says; a tab's play follows the Backing tracks; a part's name is the field atop its sheet (rule 6).
   UI test: a grid's and a lyric part's name typed in its sheet land in the file, a part played over the grid still
   playing it. A tab or a tune a part is played over links both
   ways as a grid does: the part's "Played over Riff" a link to it, its head "Heard under Verse 1" (`HeadNote`).
3. **Typed as written.** `VisualSourceField` (rule 2) for tabs, tunes, text blocks, and lines with no drawing; Edit in
   Text removed; the toggle keeps the place. UI tests: a fret typed into a tab on Visual is in the file and on the
   staff; an unreadable ABC line is marked; undo takes a run back.
4. **Every line selected.** The selection without a caret, the one-line row with More, continued lines joined on their
   first edit (tested: words, a chord picked, a chord dragged, a move), Move and Remove for notes, pictures, and items
   typed as written.
5. **Add.** The menu in its three places, with Note, Tab, Sheet music, and Bars, which need no new sheet; Add bars
   leaves the song's end.
6. **Notes and pictures.** The note's look; the picture's sheet; Add → Picture, with `EditorImages` writing at a
   line; Ctrl / Cmd + Shift + I on Visual adding after the selected line.
7. **Annotations and marks** in the lyric chord sheet, with the row's token writer in `:libs:chordpro` (tested: a mark
   added, moved, and removed never turns the row into a lyric line or back).
8. **Changes.** The chips and their sheets, the lyric part's timing on its head and in its sheet, a part's timing kept
   with the Backing tracks off, Add → Tempo, Time signature, and Key change, colours drawn.
9. **Formatting.** Bold, Italic, and Underline over the typed line's selection (the Text pane's toggle on the written
   stretch `ChordProLyricWords` maps the selection to), Text color and Chord color from More, and the chord's Shape if
   its picker exists.

Done when a song holding everything the render test's song held can be written from an empty editor without the Text
pane, and opened on Visual shows every line of its file.

## Noticed, not planned

At the default desktop window (800 × 600) the style panel takes half the width and leaves the song about 385 dp, so
lyric lines wrap there that fit on a phone; and the floating play button covers the end of a line or a grid's Add bar
at the pane's bottom right. Neither is a parity gap; both are worth a look when step 2 touches the heads.
