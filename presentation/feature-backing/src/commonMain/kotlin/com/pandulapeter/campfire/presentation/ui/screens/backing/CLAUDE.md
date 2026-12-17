<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation — ui/screens/backing

- **A main screen among the tools**, gone with Settings → Features' Backing tracks. Its state is the draft
  (`ui/backing`'s "The draft"), kept on the device; only the menu's saves write into the library.
- **Pinned**: the Visual / Text choice, then the list screens' layout of a pill (Undo, Redo, the click, the menu) and
  play and stop on the New button's spot; neither moves for the choice. Nothing else is pinned (the 360 × 640 dp
  budget).
- **Visual or Text**, one choice for the page (the device's, kept apart from the editor's), switched unfaded: the names
  alone where the row holds both whole (measured, never a breakpoint), else icons named by tooltips.
- **Visual: one page, all in sight** (the owner's, over tabs): Style and Chart scrolling together; none scrolls by
  itself.
- **Text: the whole draft in two areas** (the owner's: the key, tempo, and meter belong to the progression, not the
  style), the stored draft staying one text. While the keyboard is up only the field holding the caret is shown, the
  other folded to its heading (the 360 × 640 dp budget).
- **Text is edited as the song editor's Text pane edits a song, with the editor's own parts, never copies**. Left to
  right in every language, and in standard notation, a file's.
- **Not the editor's**: no Image or Attachment (a draft is no library file, so it has no shelf for one). The draft is
  the one history: each field's own is emptied after every change. While typing the fields are the truth, the draft
  their join, so a line never moves between them as it is typed; only a draft moved without them is split again. What
  is typed is heard once typing rests, the loop never stopping.
- **Replace…** never on a song's own pane. Progressions are moved to the draft's tonic, a minor one keeping its mode
  (tested). Charts not in the edited style's meter are listed disabled; a song mixing meters never fits. The search is
  kept across the tabs, the caret left out of it.
- **Taking a chart** replaces the draft's chart with a copy of the sections picked (no lyric or style of the song's),
  one undo step, never confirmed, heard from the next beat; **a pick never changes the time signature or the style**.
- **The menu** keeps every entry in it. Save shows in the menu only for a library style, pressable while its `*` shows
  (the owner's: else it would only repeat Save as new…, which its key still opens). Save as new…'s key is not on the
  web, whose browsers take it. Read only mode hides the three saves and leaves their keys unconsumed; New style and
  Start over change only the draft, the device's.
- **Saving**: Save writes over the library style the draft came from only where its file still holds the text it was
  taken with, else it asks; a built-in's, a song's style's, or one whose file sync deleted or renamed is Save as new…
  instead. A name a style has asks Replace, Another name, or Cancel. Save as song… leaves the draft as it is.
- **New style** keeps the chart, tempo, key, and time signature; no origin, so Save asks a name. One undo step, never
  confirmed. It plays silence (a style of the meter is never the automatic one).
- **A style per section**: the style part edits the style of the section last opened or picked, and the grid lights
  only bars playing it.
- **The style's name** heads the Style part, `*` beside it while it differs from the version picked or saved, none for
  a song's style, which has no saved version.
- **The time signature**: picks in one opening of the sheet refit the styles it opened on, so a meter browsed and put
  back loses no step.
- **The tempo and the key are the song's**, not the style's: they head the Chart part (the owner's: they belong to the
  progression, so Replace… sets them under it). The stepper moves the draft's grids and `{key}`, never relabels; the
  tempo pill has no slider or marking (the 360 × 640 dp budget); a run of steps is one undo step.
- **Every sheet the screen hosts counts itself in as an overlay**, so Escape and the browser's back close the sheet,
  never the screen behind it.
- **Every edit is handed to the player from the next beat**, the loop keeping its place.
- **The click** under a backing is the backing's own, never remembered past it: every backing ends with its clicks
  silent. It never starts a click alone, which would count the Metronome tab's tempo, not the draft's.
- **The style picker** lists only the grid's meter. A pick loads a copy, never a link. A row is marked only while the
  draft plays it unchanged and from there, so picking it again is the reset. None is refitted. The sheet keeps its
  tallest height, so no search or tab moves it, the caret left out of the search. While the style shows `*`, a pick
  or New style from the picker asks before the changes are discarded (the owner's).
- **Undo and Redo** never act while a value is typed; no snackbar, no confirmation.
- **A song's backing** is edited on the song editor's Visual pane; the retired route `song/…/backing` opens the editor
  there.
