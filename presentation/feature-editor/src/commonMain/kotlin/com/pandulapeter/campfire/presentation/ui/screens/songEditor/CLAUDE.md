<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation — ui/screens/songEditor

The raw ChordPro editor. **Nothing but Save ever writes the file**: the menus' sheets, transposition, Prettify, Replace,
and revert all edit the field (one undo step each). The field holds plain `\n` breaks and Save writes the file's own
(`ChordProLineBreaks`), so nothing in the editor writes a `\r`; only a file that mixes its breaks is edited as it is.

## App bar

- **The title opens the About the song sheet over the draft**, as song details' does.
- Close rather than Back. Undo and redo keys step the field's history from anywhere in the editor, not only from the
  focused field. The control row holds the transposition stepper and Visual / Text, the two controls that do not write
  at the caret, so they stay when the rest folds.
- **One pane at a time, in every window**: no Split, since Visual shows the song taking shape as it is edited. The
  editor opens on whichever pane was last picked (the device's), so the song menu has one Edit song file. **Opened from
  song details** the caret is at the line read there: Text scrolls it into view without focusing the field (no keyboard
  over a song opened to look at). After a Save, leaving takes song details to the caret's line; unsaved or discarded,
  nothing moves. **Visual is offered whatever the Backing tracks switch says** (the owner's), the backing hidden from it
  while the switch is off. The pane choice is drawn whenever the row is, so the stepper is never alone; it is the
  Backing screen's toggle, each screen's pick kept apart.
- Where the keyboard leaves under 240 dp the control row animates away; only visibility follows the keyboard, so the
  user's pane comes back. A window under 180 dp counts as one a keyboard shortened (Firefox for Android reports no inset).
- Menu: Revert last, behind a confirmation so it can't be mistapped next to Save, and undoable. **No Export or Delete**:
  those belong to the list and the viewer.
- Sheets edit a snapshot of the draft, applied as field edits. They stay up when the file leaves the library, since the
  draft remains.

## Notation

**The field is in the reader's notation, the file always in standard** (tested). Under a numbering the field is in
letters and only the Visual pane numbers: correcting a `{key}` would otherwise move every chord at Save, and a half-typed
key leaves numbers nothing to count from.

- A file opened and saved unedited is byte-for-byte unchanged.
- Field-vs-file comparisons are made in the field's notation; the stored draft is in the file's, so it survives a
  notation change.
- A chord typed in an alternative spelling is saved one way, and the save brings the field to what was written.
- **The notation is held while an editor is open** (`EditorNotation`, tested): another device's may arrive through sync,
  and the editor's Preferences have no Chords page.

## Transposition, caret, and undo

- The stepper rewrites the file text: no amount or reset. An `abc` tune moves through a `%%transpose` line.
- **Its value is song details' key chip** (`ui/components/controls/key`), so a key and a capo read alike in both. Over a
  capo the key is always the shapes', whatever the Chord names preference, since the chords written are the shapes. Where
  the row is narrow the words around the key go, never the key or the capo, and the row stays one line (tested at 360 dp
  in every language). The pill is as wide as the widest key a step reaches in the editor's notation, so that its buttons
  stand still under a finger stepping, even where that leaves the pane choice its icons rather than its names.
- Every whole-text rewrite keeps the caret and selection next to their text. A revert keeps the offset.
- Over 50,000 characters, a whole-document rewrite clears the undo history first, since each is recorded as the whole
  text twice.

## Pasting a chord sheet

- **Chords above the lyrics** are offered by a card, **asked, never done** (not after a paste either): an indented row of
  chords may be an instrumental bar. Prettify moves them too, so a closed card is never the only way. The card does not
  look past 50,000 characters.
- **An offer over the song waits, unseen, while it would leave too little of the song** (`roomUnderOffers`), the keyboard's
  room counted, and is back once there is room; its X never gives way to its words.

## The field and panes

- The field's rules are `ui/chordProField`'s.
- Scroll states live next to the `TextFieldState`, not in the panes, which are recomposed from scratch when the panes
  change places. The panes are `weight(1f)`, not `fillMaxSize()`, or a long song overflows instead of scrolling.
- Ctrl / Cmd + S is heard by the whole editor, which takes focus on open and whenever panes change, except that a field
  being typed in keeps focus across a change that still shows it (rotation).
- Who it’s for is held here for both panes, Any each time an editor opens.
- An editor opened on a selection scrolls to it once the keyboard has settled, so the first key typed replaces it.
- **Bold, Italic, and Underline toggle** (tested), line by line, since markup is read within one; only where the parser
  reads markup.
- **Problems are drawn in the error colour** half a second after typing stops, each tune engraved for its messages
  apart from the Visual pane's, so positions are the text's. The page is `AbcRenderer.TEXT_LINE_WIDTH` wide, so only the
  text breaks lines.

## Visual (`backing/`)

- The Backing screen's workbench over the field's own text. **A song's
  styles are picked and edited here alone**, song details only playing them. Each edit is written into the field as
  the stretch that changed, keeping the caret and, in a long song, the history, so the bar's Undo, Save, and the
  unsaved question are the editor's; nothing while paused, the field being the draft. A style made in the song is
  written in full; a built-in the song names by its id stays so while unchanged (`ui/backing`).
- **From `WindowSize.EXPANDED` the side panel is the style sheet**: no style sheet opens over the pane.
- **Only the song's own tempo, time signature, and capo are pinned at its top, in one row** (the owner's: the About the
  song sheet alone was too far for a tempo), folded while a touch keyboard is up. The capo opens Song defaults, since it
  can move the key with it, and is there only while the song has none (the owner's): the control row's key card names one. No New style, which would replace the song's style,
  only Remove taking one out. No key pill of the chart's: the control row's stepper is the song's key, never shown
  twice. The retired Edit backing's address opens Visual without being remembered as the player's pick.
- **The page starts with the song's title and artist**, scrolling away with it, never pinned. A press opens Edit song
  details over the draft on that field, never typed in place: one undo step, and a sort name goes with a rename. Plain
  text in read only mode.
- **The Visual / Text toggle keeps the place**: Text opens with the caret on the first line of the part at Visual's top
  (the text's start above every part), shown, not typed into; Visual comes back to the part holding the caret. A part's
  line is counted from the end (`fieldLineOf`), since a built-in style named by id is a copy in the draft's header.
- **Add backing to every section** is offered to a song with chords and no grid, never done by itself: the player came
  to edit the song. Opened from song details' backing offer it is done once, the player's own request, never in the
  address, for a song with a grid too: that offer is also for a backing that leaves sections out. An offer that comes
  while the song is edited stands at the chart's end, never at its head, where it would push the line edited away.
- **With the Backing tracks off** the pane is the chart alone, nothing playing or lit. Only hidden: the file is the same
  whichever way the switch stands.

## Playing the backing in every pane

- **One play and stop over both panes**, so it stays put as they change places; each pane's song keeps room clear at
  its bottom. M presses it on Visual, nothing on Text, whose field takes every key. It leaves while a touch keyboard is
  up, which puts the line typed into right under it; never moved elsewhere instead (chrome stays at the edges).
- **Whatever plays goes on as the panes change places** and stops only as the editor closes, the Backing tracks are
  switched off, or a style sheet opens. A step back stops it first and only a second one leaves. **Never carried into
  song details**, which plays the saved file at the reader's own pitch and tempo. Typing on Text reaches the loop once
  it rests, so a half-typed chord is never heard.
- **Both panes show what is heard, whichever started it**. What plays is read from the field in the standard notation,
  the ranges from the field's own, so every notation lights alike (tested in each).

## Unsaved text and the draft

- An untouched field follows its file (`ui/state/songText/CLAUDE.md`). Every way out goes through
  `Navigator.navigateBack`, which asks save / discard / cancel; the draft lives in the view model because that dialog
  saves it.
- **The dialog's Save leaves only after the write succeeded**: until then the editor holds the only copy, so a failed
  write keeps the editor (and a closing desktop window) open.
- A draft reopened on launch is unsaved like any other. An editor composed in a restored process waits for draft
  recovery, so a long document gets its text from the draft, not the file.

## Pictures (`state/editor/EditorImages`)

- Never in read only mode. A pick keeps draft pictures off the library; a pick the editor closed under keeps nothing.
- Save moves the draft pictures the text names into the library and writes the song under one pruning hold. The draft
  shelf is emptied once no editor is left and nothing is unsaved, not at Save, so an undo after it still finds its
  picture.

## A new song from a pasted or shared text

- Opened on `NEW_SONG_FILE_NAME`, which no file has: nothing read, written, or synced before Save. Its draft goes to
  disk at once (it is then the only copy of an iOS share).
- Always unsaved, so Close asks; Discard leaves nothing behind. **Save needs a title** (a kept placeholder is one);
  Revert is off.
- **Use the whole page** stands through typing and saving, as its card may have had no room until then; over a changed
  text it asks first and replaces all of it: never a merge of the two, which has to guess (one of them transposed, chords
  moved). Nothing of it is kept past the process.
