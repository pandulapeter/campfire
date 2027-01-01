<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation — ui/drawing

Strokes drawn on a song (`LyricMark`, the song file's), on the page and in the PDF; the mode and its tools are
song details'.

- **A stroke belongs to what its middle is nearest on screen**, never to the page, however far off: a line of lyrics, or the first with words of several, or a
  whole tab, grid, or block of notation as written (not the run they are drawn as). The space between belongs to them
  all, and no stroke is refused or cut for where it is, though another layout may then draw it over something else;
  comments, headings, and pictures own none of it. A picture is therefore painted under every stroke, those of the lines
  before it too. Only a page with no owner at all refuses, and says so.
- **On lyrics it hangs from a character of the words**, since text size, transposing, chords, and columns may all change
  around it. One along the words or around several (`LyricMark.reach`) is stretched and cut with them as they wrap, and one
  over several lines (`LyricMark.fall`) with the lines, of which each draws only the part level with it, computed from how
  they are laid out and never from where they are: a stroke drawn by one line would reach no other column or page (the editor's
  Visual pane, a list of single lines, draws it whole and unstretched by its first). One on
  a chord's name alone goes with the names; any other keeps its shape. **On a tab or notation it hangs from a note, on a
  grid from a bar** (`RunLayout`; from a line only where there is neither), and any stroke over two or more of them is
  stretched and cut with them. The screen, the Visual pane, and the PDF find them by the same functions (`tabRunLayout`,
  `gridRunLayout`, `notationRunLayout`): never one counting its own.
- **A stroke beside two lines keeps its height** (`SectionStrokes.markOf`), a short bracket too: a letter written by hand looks
  the same, and one stretched away from the others of its word is worse than a bracket left as it was drawn.
- **What a stroke belongs to is decided once, as the finger lifts, and never moves it**: it is drawn where it was drawn.
- **A song with a stroke shown, or drawn on, keeps every chord row** (`keepsChordRows`), those a wrapped line has no use for
  too, or a stroke would be on the words over it at another width. So a song with none moves as its tools open and as
  they close with nothing drawn: at once, before the pen can touch it, the reader kept at their line.
- **A stroke whose note is not shown is not drawn**, never moved to another: another part of a score, a tune not engraved,
  a chord hidden.
- **What is not drawn owns nothing and keeps its strokes**: a hidden grid, a folded run, a part for another instrument;
  Remove all leaves a hidden grid's and another instrument's in the file.
- **Held still, a stroke that is nearly a straight line becomes one**, its end following the pointer from then on,
  stored as an ordinary path of two points; one that is not is left as drawn, never forced into a shape.
- **The gestures are taken before the pages see them** (`drawnOn`: an ancestor of the pager, in the initial pass). Taken
  beside or under the pages, a hand resting next to a pen is a pinch that zooms the text. Two fingers are left to the
  page to zoom until a pen has drawn; from then on fingers draw nothing.
- **Saving merges, never overwrites**: strokes are written into the file as it is then (`SongDrawing.applyTo`), only
  those drawn or erased here changed, so one synced in meanwhile stays, as one a later version drew does, byte for byte.
  The app paused or closed saves too (`PendingWrites.hold`): a closing desktop window never stops, it only
  ends. **As the pen rests the song is never written**, which would set sync against an edit not downloaded yet: a copy with
  the strokes is kept beside the editor's draft (`DrawingDraft`), for a process that is killed. A web page is gone before a write started then is done, so it asks before it is left with a stroke unwritten.
- **Save never leaves**, here as in the song editor: it writes and draws on, and a write that failed can
  be saved again. **The reader's own ways out ask about unsaved strokes** (close, back, Escape); one with nobody to answer (the song gone,
  read only mode arriving) saves. What was written meanwhile for a paused app is taken out again by Discard.
- **While a song is drawn on, what else it offers rests in its place** (the dock, a setlist's songs, playback, their
  keys), so the page never moves under the pen; the steps turn its pages, never to another song.
- Colours are named in the file and drawn as the theme needs them to be read, the highlighter behind the words (over a
  grid, and a line whose chords stand on backgrounds, which would hide it). Nothing of a stroke is in the PDF's text, and
  the Drawings switch hides them there as on the page, taking the PDF's own Drawings box with it.
