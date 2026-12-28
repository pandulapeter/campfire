<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# grid

A grid's bars, as written and as heard. **`ChordProGridBars` is the one reading of where a bar begins and ends**: the
song view draws from it and `ChordProGridPlayback` plays from it, so drawing and playing never disagree.

## Playing order

- **A played bar lasts one bar of the time signature, and its cells divide it evenly** (`| C . . G |` in 4/4 is three
  beats and one). The module stays meter-free: a consumer scales by its bar length. Only the backing shortens a bar
  counted a cell to the beat (`GridShortBars`, which its engine and a song's length both count by).
- `.`, `/`, and a `%` among other cells lengthen the chord before (`/` re-strikes nothing: the style decides what is
  struck). `N.C.` and anything before the first chord is silence; a grid where no chord sounds plays its bars, silent
  (whoever plays them decides whether a text with no chord at all plays anything).
- An empty bar, `%`, and `%%` count the run's most common bar length. `%` plays the last heard bar again, `%%` the last
  two; both are lit where the sign is. The song view reads `%%` after a blank line, and an empty bar's width, per
  run; playing reads them per environment.
- `:|` goes back to the last `|:`, else to just after the last repeat, else to the start, and repeats once. A last
  ending, which closes nothing, is its own bar, so an outer repeat's ending can follow an inner one's last. A repeat
  followed by endings goes round until its highest one has played. `>` is layout only.
- Counts (`x3`, `3x`, `(x3)`) are capped at 16 and a grid at 4,096 heard bars.
- A strum row (`|S`) gives its strokes to the chord line directly above it, cell for cell, running on into the next bars
  of the line, never past its last. A bar a sign repeats keeps the strokes it was heard with unless its own row has
  some. A strum row with no chord line above plays nothing.
- `|0` and a volta number past `Int` play as no volta.

## A song's grids

- **A grid is one `{start_of_grid}` … `{end_of_grid}` environment**: its lines are gathered whatever stands among them,
  though the song view cuts it into runs there, so a repeat across any of them plays as one. One with no bar is not
  offered, and a recalled chorus adds none.
- **A grid plays in the time signature and tempo in force at its first line**; a grid sung over plays at the tempo and
  in the time signature in force at its section (a tab or a tune sung over, in its own), and **in the key its words are
  drawn in** (`SongPlay.keyChanges`): after a `{transpose}`, inside the section too, and for a recalled chorus the one in
  force at the recall. A hidden grid's time signature is its first singing part's, read and set there
  (`ChordProSectionTimings`), so no tool shows it in another than it is heard in.
- **A heard bar is matched to a drawn one** by `environment`, `line`, and `bar`; no cutting into runs changes them.
- **Chord names are the given song's**: `playsOf` moves none, only the player does (`SongPlay.inKeyHeard`).
- **A song's length by its backing** (`ChordProBackingLength`) is the plays once through at the file's own tempos and
  meters (never an override, never the count-in), only where the backing plays every section its reader sees
  (`isEverySectionPlayed`, the one rule, which song details' invitation reads too); it is shown where the file writes no
  `{duration}`, never written into one. Tabs count where the file plays them. **A song with
  an ABC tune has none**: the bars read here count a tune with pickups inside its repeats half as long again as its
  engine plays it, and the engine is never run for a list.

## Sung over a grid, and hidden grids

- **`ChordProPlays.playsOf` is the one heard order** (the loop, the song's screen, the chord lane). Every consumer reads
  a play's `bars`, never `grid.bars`. `times` is resolved as the directive's, else the fewest passes the section's chords
  match, else 1; writers write no `times` the chords imply; the editor's Auto is none.
- **`{x_campfire_over}`** belongs to the section running when read, else heads the next one opened; the first readable
  one counts; ignored in a section holding a grid line. Ordinals count the directives that took effect, in file order. A
  name finds a grid's label, else an unlabelled one's section label, else its kind; first match, any case, trimmed; then,
  by a directive only (never a label alone), a tab's label, then an ABC tune's.
- **A tune's instrument** is `{x_campfire_tune: instrument="organ"}` inside its block (`TuneInstrumentLines`), a style
  track's melodic instrument. The vibraphone, the default, is written by no line, so it never changes.
- **A tune's own style** is a style line inside its `{start_of_abc}` block. A directive with a colon is read inside the
  block, never the tune.
- **`none` is reserved** (any case, spaces, `-`, and `_` ignored). A directive naming it is readable, so it counts as the
  section's and blocks the binding by label, but gives no `SungOver` and no ordinal. No grid is found or bound by that
  name, though one labelled so plays at its own place and is marked a problem; writers number such a label (`None 2`),
  and the shared section name field refuses it.
- **A section with no directive line binds by label** to the first hidden grid whose label is its label or kind's name;
  never a shown grid, never a section holding a grid line. Its ordinals follow every directive's, so a binding coming or
  going renumbers none. No directive is written for it unless something is picked for it or a rename would change what
  it plays. No backing writes `{x_campfire_over: none}` only where taking the directives away would leave the section
  bound. A style line is no directive here.
- **`{x_campfire_hidden}`** anywhere in a grid's block hides it; written after its style line.
- **Matching a section's chords to a play is for display alone.** The grid's last change, struck after its last bar's
  downbeat, may go unwritten (a turnaround the next section writes) and is lit nowhere; chords before the first one named
  as the play opens are pickups, heard over the previous play's last bar, else nowhere.
- **A run written out is folded on pick**: a grid with no repeat of its own whose bars are one run heard several times
  matches a part playing it fewer times, and every writer taking such a match folds it into `|: … :|` first, each other
  part keeping its bars. Never a reader's rule: a pass stays a round of the repeat.
- Sections are found by the parser's own `SectionGroup`s, never by a second walk. **A rename keeps what every section
  plays** (`withPlaysKept`): one a new label would bind that played nothing says `none`, and says it no longer once the
  label binds nothing. Removing a grid removes the directives finding it. Every lookup by name is a map's
  (`GridFinder`, built once per reading).
- Hidden grids are written directives first, then grids bottom up, as a grid inserted shifts the indices after it.
  Suggestions put the fewest passes first, since a grid played through once is the section's own part and one going
  round is a fragment of it; among equals, the one of the section's name, then one playing its chords
  whole, then the one nearest its length at the song's own bars per line, never at an assumed pace (`GridFit`).

## Writing: the chord lane

- **The lane is the written bars, never the heard ones**, so the bar heard lights its lane bar. Repeats, voltas, counts,
  `%`, and `%%` stay as written, and an edit inside a repeat changes every pass.
- **Every other line and character is kept**, but for the line breaks of the edited line's run (below); writing what
  was read changes nothing.
- **A strum row keeps its strokes under their bars**. A `|s` row is left.
- The grid's last bar is never removed: a grid with no line would renumber the ones after it.

## Writing: sections

- **A section is a standard labelled grid** (`{start_of_grid: Chorus}`), the plain argument only where ChordPro reads it
  back as the label alone, else `label="…"`; no relabelling or removed label drops a shape or another attribute.
- **Passes are the grid's own signs**. A grid writing a repeat inside it, a volta, a count on another line, or text after
  its last bar keeps its repeats as written: no number of passes says them, and a count followed by text is no count to
  the playback.
- **A chart grows as a chart is written**: Add bar fills the last line to the row's count before starting another.
- **Chords half or twice as long** keep every bar line that is no plain `|`, so repeats, voltas, and counts play the
  same bars; either way and back is the text as written (a `%%` aside). A strum row is refused: its strokes have no
  other length.
- A section moves by swapping with its neighbour, what stands between them staying put; the last one is never removed.
- **A section's tempo and meter are the `{tempo}` and `{time}` lines directly before its start line**, which Move,
  Duplicate, and Remove carry with it; every edit keeps each other section in the tempo and meter it played in. The
  section opening the body has none of its own (a line there is the header's). A value the section would play anyway
  takes its line away. A value the parser cannot read (`{tempo: Moderato}`), in the header or the body, is none: no
  section edit copies, restores, or removes it.
- **A new section never lands inside a song's section** (`GridSectionPlaces`).

## Writing: where lines break

- **Four bars to a written line** (`ChordProGridRowBreaks`), or the measures a shape names (`8x4`), never by the time
  signature; filled from the top of each run, its last line holding the rest; a grid so written is kept byte for byte.
  Never joined or split: a line with a margin label, text or a count after its bars, a chord line with a strum row under
  it and that row, and one missing an outer bar line. Two bar lines making no one (`||` and `|:`) stay a break.
- **Every writer shares it**: a new section, Chart from chords, and Add backing (each sung line starting a bar, never a
  line); a bar added or removed, Half and Twice as long, and a fold break the lines from the edited one to its run's end,
  the lines above kept. The editor's Prettify breaks every grid, never `ChordProPrettifier`: an import, a paste, and a
  draft keep their source's breaks.

## Writing: a song's blocks, sections, and lines

- A block (`ChordProSongBlocks`) is found by the parser's `SectionGroup`. An empty lyric environment (a new song's
  verse) is a block of none, which the parser and the song view read nothing of. What a song of no section and no recall
  holds (a picture imported as a song, a note) is one loose block, never one beside another: it is the lead or tail of
  the first section added. A block with no end line gets a blank
  line before a line written directly after it (or it would run on). Rename leaves an environment handed to another
  program as it is, every section playing what it did. A recall's label is its display alone, so nothing names a
  section by it.
- **A block's lead moves with it** (its `{tempo}` and `{time}`, a note, a picture, never the header's nor a backing
  style's), and every other block keeps what was in force at it.
- A blank line among added lines is kept only inside an environment: in a paragraph it would end the block. A merge is
  refused for a recall, a grid, notation, anything else between, or a paragraph that a stanza gap would end.
- `SongBlock.lines` stays as it is, its indices what every caller means by a line. A comment is written on one line in
  its own directive, so its style stays; a selector is kept.
- Chords copied between lines are placed by word index and offset in the word.

## Writing: Grid from chords

- **A chord written back into a text is named as that text names it**, for Grid from chords and Add backing alike: the
  standard `B` of a German `H` would be read there as a B flat. Where the standard name is written, the whole text is
  put in the standard notation first (the Backing screen's Visual side, a chart copied out of a song).
- Bars are meter-free here (a compound meter's beats its groups of three). Never fewer cells than beats with a chord
  held over several: the backing would read it as a short bar. Each line starts a bar.
- **How long a chord lasts is one rule, the only default** (`beatsOf`): a bar a chord, half a bar each on a line of more
  than four, the line's last chord lengthened until the line fills 2, 4, or 8 bars. A line is at least two bars, as a
  lyric line is rarely sung over one: Bad Moon Rising's chorus charts as its hand-written grid.

## Writing: Add backing

- One write: a grid already matching the section's chords is named alone; else a new hidden grid of them, every other
  section of those chords playing nothing played over it too. A section saying `none` keeps it, unless it is the one
  asked for. No style line is written. The label is numbered until no other section binds to it by label. A recall
  plays its chorus's, so it is never asked for.
- **New bars** (`withNewBars`) is the one exception to reuse: a new hidden grid of the section's chords for that section
  alone, whatever it plays and whatever matches it; what it played stays in the song, its style line stays, its `times`
  goes.

## Suggesting chords

`ChordSuggestions` uses the blocks and grids the caller has read already (no parse of its own). The key is the
caller's, since inferring it is the presentation's.
