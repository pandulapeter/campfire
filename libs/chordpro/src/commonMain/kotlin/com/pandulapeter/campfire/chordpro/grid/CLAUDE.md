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
song view's `GridBars` draws from it and `ChordProGridPlayback` plays from it, so drawing and playing never disagree.

## Playing order

- **A played bar lasts one bar of the time signature, and its cells divide it evenly** (`| C . . G |` in 4/4 is three
  beats and one). The module stays meter-free: a bar counts `cells`, a consumer scales by its bar length over them, or
  takes `chordSpans` and `strokeSpans` (fractions of the bar). The backing alone shortens a bar counted a cell to the
  beat (`| G . |` in 4/4: `ui/backing`'s `shortBarsOf`).
- A chord starts on its cell; `.`, `/`, and a `%` among other cells lengthen the chord before (`/` re-strikes nothing:
  the style decides what is struck); cells before a bar's first chord, and an empty bar, hold the chord before. `C~G`
  splits its cell evenly. `N.C.` and anything before the first chord is silence; a grid where no chord sounds plays its
  bars, silent (whoever plays them decides whether a text with no chord at all plays anything).
- An empty bar, and one of a `%` or a `%%`, counts the run's most common bar length in cells, which only the drawing's
  widths and a strum row's strokes under it go by. `%` plays the last heard bar again, `%%` the last two (the empty bar
  after it being the second, on its line or, where it ends one, the next chord line's first); both are lit where the
  sign is.
- `:|` goes back to the last `|:`, else to just after the last repeat, else to the start, and repeats once. An ending
  (`|1`, `:|2`) runs to the bar closing the repeat, where one does before the next volta or `|:`; a last ending, which
  closes nothing, is its own bar, and the repeat is over after it, so an outer repeat's ending can follow an inner one's
  last. A repeat followed by endings goes round until its highest one has played. `>` is layout only.
- A trailing count (`x3`, `3x`, `(x3)`) repeats a line without repeat signs that many times, and sets the passes of a
  line's last `:|` otherwise; counts are capped at 16 and a grid at 4,096 heard bars.
- A strum row (`|S`) gives its strokes to the bars of the chord line directly above it, cell for cell; a strum bar
  longer than the bar above (and a `|s` row) runs on into the next bars of the line, never past its last
  (`GridStrumRows`). A stroke lasts its share of its cell. A bar a sign repeats keeps the strokes it was heard with
  unless its own row has some, laid over the bar it plays. A strum row with no chord line above plays nothing.
- A volta is drawn as written (`|01` is `01.`); `|0` and a number past `Int` play as no volta.

## A song's grids

- **A grid is one `{start_of_grid}` … `{end_of_grid}` environment** (`ChordProGrids.gridsOf`, `PlayableGrid`): its lines
  are gathered whatever stands among them (blank lines, comments, `{tempo}`, …), though the song view cuts it into runs
  there, so a repeat across any of them plays as one. Two environments are two grids, one with no bar (a strum row
  alone, an empty one) is not offered, and a recalled chorus adds none.
- **A grid plays in the time signature and tempo in force at its first line**; a sung play (`SongPlay.tempo`) at the
  tempo in force at its section, in its grid's time signature.
- **A heard bar is matched to a drawn one** by `environment`, `line` (the parser's, over the environment, empty ones
  not counted), and `bar` (its index on the line); no cutting into runs changes them. A recalled chorus lights too.
- **Chord names are the given song's**, never transposed here. The song view reads `%%` after a blank line, and an empty
  bar's width, per run; playing reads them per environment.

## Sung over a grid, and hidden grids

- **`ChordProPlays.playsOf` is the one heard order** (the loop, the song's screen, the chord lane): each grid not hidden
  (and each tab played, `tabs/`) at its first line, each section's `SungOver` grid again at the section's first piece, a recall of a sung chorus once
  more. A play is named by its grid's `environment` and `sung` (the directive's ordinal, null at the grid's own place);
  its `bars` (at its place the grid as written; sung, `times` of its passes, `PlayableGrid.pass`, at most 4,096) are
  what every consumer reads, never `grid.bars`. A pass is one round of `GridSectionPasses.passesOf`, a grid whose
  repeats are its own being one; `SongPlay.times` is resolved (`ChordProPlays.timesOf`): the directive's, else the
  fewest passes (1 to `MatchingGrid.MAX_TIMES`) the section's chords match, else 1, as `LyricSection.times` and the
  lighting read it. Writers write no `times` the chords imply; the editor's Auto is none.
- **`{x_campfire_over}`** (`SungOverDirectives`) belongs to the section running when read, else heads the next one
  opened (`SectionGroup`), and so does a style line read while it heads it; the first readable one counts; ignored (no
  `SungOver`, no ordinal) in a section holding a grid line. Ordinals count the directives that took effect, in file
  order. `label` (or a bare value) names; `times` is 1 to 16, null (automatic) where absent or unreadable. A name is a
  grid's label, else for an unlabelled one its section's label, else its kind (`intro`); first match, any case, trimmed;
  else, by a directive only (never a label alone), a tab's label (`GridFinder.tabsNamed`, one written for the reader,
  `LyricSection.tab`, `tabNamesOf`; `times` rounds of its heard bars, its named chords matched as a grid's, its style
  the section's, else its own, else the song's; only for a `TabPlayer`); else an ABC tune's section label or first `T:`
  (`GridFinder.tunesNamed`, only one the caller heard, `times` as a tab's, its style the section's, else the tune's
  own, else the song's; no `LyricSection` field: its bars need the engine); none plays nothing.
- **A tune's own style** is a `{x_campfire_style}` line inside its `{start_of_abc}` block (`ChordProTunes.stylesOf`,
  `withTuneStyle`, written first after the start line as a grid's, `GridSectionStyles.withStyle`), found by
  `TuneEnvironmentSpan`, numbered as the parser numbers each run (`Verbatim.tune`); a section holding a tune plays its
  sung play, grids, tabs, and tunes in line order. A directive with a colon is read inside the block, never the tune.
- **`none` is reserved** (`SungOverDirectives.isReserved`: any case, spaces, `-`, and `_` ignored). A directive naming
  it (`Value.isNone`) is readable, so it counts as the section's and blocks the binding by label below, but gives no
  `SungOver` and no ordinal. No grid is found (`gridNamesOf`, `matches`) or bound by that name, though one labelled so
  plays at its own place and `edit/ChordProProblems` marks its start line; `GridSectionLabels` writes such a label
  numbered (`None 2`), `ChordProOwnGrids` skips it, and the shared section name field refuses it.
- **A section with no directive line binds by label** (`SectionGroup.applied`, `SungOver.isImplicit`): to the first
  hidden grid whose label is its label or kind's name, ignoring case, spaces, `-`, and `_` (`bindsByLabel`); never a
  shown grid, never a section holding a grid line. Its ordinals follow every directive's, so a binding coming or going
  renumbers none. No directive is written for it unless something is picked for it or a rename would change what it
  plays (below). No backing (`withoutBacking`) writes `{x_campfire_over: none}` only where taking the directives away would leave
  the section bound, else takes them away; `withSungOver` with no name only takes them away (a removed grid's following
  sections may then bind), style lines too. The parser records sections when the text names the directive or
  `x_campfire_hidden`. A style line is no directive here.
- **`{x_campfire_hidden}`** anywhere in a grid's block hides it (`GridSectionHiding`); written after its style line.
- `ChordProSungBars` matches a section's chords to a play's changes, every pass (neighbours of one name merged on both
  sides; silence inside the grid a change), for display alone. A run the grid states more often than the lyrics is cut
  where a lyric line's first chord restates it, at the last statement opening a written row (a pass opens one) that
  leaves one for each chord after it. The grid's last change, struck after its last bar's downbeat, may go unwritten (a
  turnaround the next section writes) and is lit nowhere. Where that fails, the chords before the first one named as
  the play opens, on its line, are `pickups` and the rest must match; `pickupsHeard` places them over the previous
  play's last changes (same names in order, all in its last bar), else nowhere.
- **A run written out is folded on pick** (`GridFolds`, `ChordProGridFolds.withFoldFor`): a grid with no repeat of its
  own whose bars are one run heard several times (`PlayableGrid.folds`; no strum row, margin label past its first line,
  or trailing text) is a match for a part playing the run fewer times (`MatchingGrid.folds`, after the grids matched as
  written). Every writer taking a match folds first: the first run kept inside `|: … :|` (a count past two), each other
  part over the grid keeping its bars (`times` written where its chords no longer say them). Never a reader's rule: a
  pass stays a round of the repeat.
- `edit/ChordProProblems` marks a directive naming a grid the text does not hold, a grid whose name an earlier one
  answers to where a section is sung over it (`ChordProSungSections.problemsOf`, `SungProblems`), a section whose chords
  do not match the bars it plays (`LyricSection.isMatched`, at its directive, else its start line) and a timed grid bar
  of another cell count than most of its grid's that neither divides the `{time}` in force's beats nor is a multiple of
  them (`GridProblems`).
- `ChordProSungSections` lists the lyric sections (no grid line) and writes directives, finding a section by the
  parser's own `SectionGroup`s, never by a second walk: a new one goes after the section's start line, or before an
  unnamed paragraph's first line, a style line after it. A rename (a grid relabelled, a lyric section renamed) keeps what
  every section plays (`withPlaysKept`): one sung over a grid by its old name or bound by its old label names it as it
  is found now, and one a new label would bind that played nothing says `none`. Removing a grid removes the directives
  finding it. `gridNamesOf` names only a grid its name finds (`GridFinder`, built once per reading:
  every lookup by name is a map's).
- `ChordProOwnGrids` writes hidden grids, each uniquely named, before its first section's `SectionGroup.firstLine`:
  directives first, then grids bottom up, as a grid inserted is a section and shifts the indices after it.
  `ChordProSungSuggestions` offers each section with no backing (never a recall) the first grid it matches:
  `matchingGrids` puts the fewest passes first, since a grid played through once is the section's own part and one
  going round is a fragment of it.

## Writing: the chord lane

`ChordProGridWriter` reads and edits one grid of a text for the chord lane.

- **The lane is the written bars, never the heard ones**, named as `GridPlayedBar` names them, so the bar heard lights
  its lane bar. Repeats, voltas, counts, `%`, and `%%` stay as written, and an edit inside a repeat changes every pass.
- **Every other line and character is kept**; writing what was read changes nothing.
- **A strum row (`|S`) keeps its strokes under their bars**: its bar goes and comes with the chord bar, and cells are
  spread over the strum bar's count where they divide it (`C G` over four strokes is `C . G .`). A `|s` row is left.
- The grid's last bar is never removed: a grid with no line would renumber the ones after it.

## Writing: sections

`ChordProGridSections` reads a text's grids as the named sections of a chart and edits them.

- **A section is a standard labelled grid** (`{start_of_grid: Chorus}`). A label is written as the plain argument where
  ChordPro reads it back as the label alone (`GridShapes.isPlainLabel`), else as `label="…"`. A start line holding
  attributes keeps them, the label among them, and a bare value's shape is made a `shape` attribute (`{start_of_grid: 2
  Chorus}` relabelled `shape="2" label="Verse"`), so no relabelling or removed label drops a shape. Its style and
  hiding are lines after it; it carries its start line's selector (`GridSection.selector`, `{start_of_grid-guitar}`).
- **Passes are the grid's own signs**: `|:` on its first bar, `:|` on its last, `x3` after it past two (a one-line grid
  counted without signs reads the same). A grid writing a repeat inside it, a volta, a count on another line, or other
  text after its last bar keeps its repeats as written: no number of passes says them, and a count followed by text is
  no count to the playback. Repeat signs replace the section's outer bar lines: a final or double one given a repeat is
  a plain one once the repeat is taken off.
- **A chart grows as a chart is written**: a bar appended ends the last row until it holds four bars (or the first
  row's number, where more), then starts a row inside the section's repeat.
- **Chords half or twice as long** (`ChordProGridLengths`) rewrite each line alone, every bar line that is no plain `|`
  kept, so repeats, voltas, and counts play the same bars; half as long pairs a line's bars and keeps a pair of cells
  it cannot fold as finer cells rather than refusing. Either way and back is the text as written, a `%%` twice as long
  (written out) aside. A strum row is refused: its strokes have no other length.
- A section moves by swapping with its neighbour, what stands between them staying put, one left open getting its
  `{end_of_grid}`; a section removed takes one blank line with it; the last one is never removed.
- **A section's tempo and meter are the standard `{tempo}` and `{time}` lines directly before its start line**
  (`ChordProSectionTimings`), which Move, Duplicate, and Remove carry with it. A body line holds until the next, so
  every edit there and `withTempo` / `withTime` keep each other section in the tempo and meter it played in, writing a
  line before one that would change (`withTimingsKept`). The section opening the body has none of its own (a line there
  is the header's): its tempo and meter are the song's, and a section moved there brings its lines into the header, or
  sets the header's to what it played in (a change inside the section before it). A value the section would play anyway
  takes its line away; a song naming none gets the caller's default in its header first.
- **A new section never lands inside a song's section** (`GridSectionPlaces`): one added after a grid inside a
  `{start_of_chorus}` goes after the chorus's end, and a chart inserted at a line (`withChartInserted`, above
  `chartLineOf`, a song's first section) goes before the start of the section or grid that line stands in.

## Writing: a song's blocks

`ChordProSongBlocks` reads a song as the editor's Visual pane draws it (`SongBlock`): each section the file writes once,
found by the parser's `SectionGroup` (its first line, a heading directive included, to its `endLine`: its `{end_of_…}`,
else its last line that is neither blank nor a `{tempo}` or `{time}` line), and each `{chorus}` between sections, with
its lyric lines where they are written; an explicit lyric environment holding no line (a new song's verse) is a block of
none (`EmptyLyricEnvironments`: no `section`, no pieces; an empty grid or tab inside it is part of it), which the parser
and the song view read nothing of. A block moves by swapping with its neighbour, what stands between staying put, one
left open getting its end line, and one with no end line a blank line before a line written directly after it (or it
would run on); a copy or a recall goes after it with a blank line between; a removed one takes one blank line; Rename
rewrites an environment's start and end lines, a Campfire 3 heading's line, or puts a paragraph in an environment, and
leaves an environment handed to another program as it is (`isLyricSection`), every section playing what it did. A
recall's label is its display alone (a recall repeats the last chorus), so nothing names a section by it. A block's lead (all between it and
the block before, never the header's nor a backing style's: its `{tempo}` and `{time}`, a note, a picture) goes with
it, and every other block keeps what was in force at it, as the grids are
kept (`ChordProBlockTimings`, in force read line by line from the song's own).

## Writing: a song's sections and lines

`ChordProBlockSections` and `ChordProBlockLines` add, cut, and join lyric sections and lines for the Visual pane, each
returning a `SongBlockEdit` (the text, and the blocks or lines it added, for the caret), null where it names nothing.

- A section inserted is an empty environment (its start and end lines alone), a blank line apart from each neighbour,
  after a block's last line (before the next one's `{tempo}`), else before the first block's lead line.
- A fragment added (`withFragmentAdded`: a converted sheet, a paste) loses its header; each paragraph goes in a
  `{start_of_verse}`, an environment left open is closed, the rest is kept as written. `PastedStanzas` cleans a paste.
- A block split at a line: an environment ends before it (blank lines at the cut kept between, never doubled) and its
  end line ends the new one; a paragraph or heading is cut by the new start line, the new end after its last line.
- A block merged into the one above follows on from its last line; the timing lines between stay where they stand.
  Refused for a recall, a grid, notation, anything else between, or a paragraph that a stanza gap would end.
- Lines added first go right after a start line (all its written lines) or heading, else before a paragraph's first
  line; any other after every written line of the one before. A blank line among them is kept only inside an
  environment: in a paragraph it would end the block. A line removed goes with every written line of it; a stanza gap
  with its run of blank lines; a paragraph's or heading's only line with its block.

`SongBlock.contents` (`ChordProSongBlockContents`) names everything a block holds in order, its own start, end, heading,
sung-over, and style lines and any timing line aside: its lead's first, the last block's tail after, each of its `lines`, each comment, and a run of one kind of anything else, so the
pane draws what it cannot edit; `lines` stays as it is, its indices what every caller means by a line.
`ChordProBlockComments` writes, adds, and removes those comments, each on one line in its own directive, so its style
stays. A comment for some players (`{comment-guitar: …}`, dropped as written) is one too, its selector carried and kept
by its words; a block carries its start line's selector, which Rename keeps where the new kind takes one.

`ChordProBlockChords` copies a block's chords to another line by line (blank lines not counted), by word index and
offset in the word, so a copied chord starts over its word's letter; a place taken moves to the next free character.

## Writing: Grid from chords

`ChordProChartFromChords` reads a song's sections as they are sung (a recalled chorus again, under the recall's label
where it has one; the rest of a section a comment cut in two part of it; one with no chord left out) and the chords of
each lyric line, annotations and a chord row's marks dropped, and makes a section of a chart of each: a row per line
(`NewGridSection.rows`), packed in order into bars of the caller's beats (meter-free here, a compound meter's beats its
groups of three) and written in every bar it sounds in. A bar of chords lasting alike is a cell each (`| C G |`), any
other a cell a beat (`| C . . G |`), never fewer cells than beats with a chord held over several (the backing would
read it as a short bar). Each line starts a bar, so a chord written again on the next line stays a bar of its own.
`sectionAt` finds the section at a caret (its environment, else its paragraph) for the editor.

**How long a chord lasts is one rule, the only default** (`beatsOf`): a bar a chord, half a bar each on a line of more
than four (a beat where the bar has no half), the line's last chord then lengthened until the line fills 2, 4, or 8
bars. A line is at least two bars, as a lyric line is rarely sung over one: Bad Moon Rising's chorus (`G`, `D`,
`A G D`) charts as its hand-written grid, G and D two bars each, then A, G, and D two.

## Writing: Add backing

`ChordProAddedBacking` backs a lyric section holding chords that plays nothing, in one write: a grid already matching
its chords (`LyricSection.matchingGrids`, a name finding it, shown or hidden) is named in an `{x_campfire_over}` alone;
else a hidden grid of its chords by the rule above, labelled as asked, goes before the first section to use it
(`ChordProOwnGrids`), every other section of those chords (line breaks aside) playing nothing played over it too. A
section saying `none` (`LyricSection.isNone`) keeps it, unless it is the one asked for. No style line is written. The
label is numbered further until no other section that played nothing binds to it by its label (`SungOver.isImplicit`). A
recall plays its chorus's, so it is never asked for nor written for. `withBackingAddedEverywhere` does it to every such
section in the order sung. `LyricSection.similarGrids` are the named grids its chords come close to without matching
(`SimilarGrids`: at most a quarter of them added, dropped, or changed, over the closest passes; ties to fewer passes),
which the caller offers after the matching ones, and `withBarsOf` plays it over either kind, that section alone.

## Copying a chart

`ChordProChartCopy.chartOf` copies a song's chart out of it for the Backing screen (scanned once into
`Song.backingChart`): the key given, the timing in force at the first grid, then each grid as written after the
`{tempo}` and `{time}` lines between it and the one before, shown and naming no style, one left open closed; nothing
else of the song.

## Suggesting chords

`ChordSuggestions` lists the chords a sheet of the Visual pane or the chord lane offers first, from the blocks and grids
the caller has read already (no parse of its own): the same place in the nearest other section of the kind (same lyric
line, same chord ordinal), the followers of the chord before, the section's then the song's chords by count, the key's
own chords. The key is the caller's (`{key}`, else the one inferred), since inferring it is the presentation's.
