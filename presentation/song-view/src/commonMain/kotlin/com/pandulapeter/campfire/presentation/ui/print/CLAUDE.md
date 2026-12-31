<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->


# :presentation — ui/print

The PDF pipeline behind the export screen (`ui/screens/export` has the formats and options). The import reads
Campfire's PDFs back, so much here exists to keep the text layer importable.

### Source

- Read once, when the screen opens; a missing file keeps its slot. Chords are collected whether or not diagrams are
  asked for, and so are their degrees and the scales named by numbered and unnumbered sections, so toggling re-lays out
  rather than re-reads. Scale texts are worded by the screen, since the layout
  cannot read resources.

### Layout

- `layoutPrintDocument` is **pure**: PDF points, measured by a function it is handed, so tests measure with arithmetic.
- Rows are never split; a heading stays with the first segment that prints anything, a lyric line with its chords, a
  tab system whole. A segment that fits a column is kept whole, except sheet music, which flows a staff system at a
  time. A verbatim run (LilyPond, an ABC tune that did not render) prints preformatted, only with
  `showSheetMusic`, and never `isSelectable` (read back, ABC's `"G"` and `[CEG]` would be chords).
- An `abc` run prints engraved, a row per staff system, for the column width right before each layout, which waits
  for them. Engravings are kept per width (the last two), so a step that keeps the width engraves nothing. A score of
  several parts prints the reader's part where their instrument has one, and whole otherwise: the PDF has no picker.
  Never in the text layer; a tune that does not render prints as its text.
- Sections and runs are grouped by the screen's own `joinCutSections` and `groupIntoRuns`: a chorus is one unit under
  one bar, a break the one cut the PDF keeps. A section whose lines the options all hide keeps its label, as on screen
  (but one of notation alone, which goes whole); an unnamed verse is "Verse", an unnamed paragraph has none.
- A row with markup prints as one text with spans, laid out once so right-to-left lines keep their order. A line with
  any bold wraps measured in bold, so no bold word passes the column. **Bold is written into the text layer regular**:
  read back, a bold chord-name word would become a chord. Likewise a tab run's bold chord line.
- **A lyric's wrapped rows start at the column's edge**, not set in as on screen: the import tells columns, sections, and
  wrapped lines apart by the edge rows share, and read set-in ones back scrambled.
- **Line spacing** (`PrintSettings.lineSpacing`, the export screen's own, never the reader's) scales a lyric row's chord
  and lyric lines alike, never the gaps between sections; the import reads its tightest and widest back
  (`PdfRoundTripTest`).
- **Chord distance** (`PrintSettings.chordDistance`, the export screen's own) makes a row taller by what it adds, so a
  chord stays nearer its words than the line above, and the import still reads it back.
- **Chord change lines** (`PrintSettings.showChordChangeLines`, unticked at first, the export screen's own) are rules
  beside each chord as on screen, so never in the text layer the import reads.
- **Chords inline** (`PrintInlineChords`) are the screen's own text (`inlineChordText`), laid out as a line with no chords.
  Their brackets are always in the text layer, which is how the import tells them; under backgrounds they are only not
  drawn (`PrintText.hidden`).
- **Chord backgrounds** are light gray under black names, never the screen's solid colour: black boxes cost ink and copy
  badly.
- **Bold lyrics** are markup over the whole line, never a bold style, for the text layer's sake (above).
- A chorus bar is a rule per row, so it continues across columns and pages. Wrapping never breaks inside a grapheme
  cluster.
- **Not `isSelectable`**, since read back they'd be chords or a lyric: diagram names, the instrument/tuning line above
  diagrams (printed unless guitar or keyboard in standard tuning), and the suggested scales.
- Padding under wide chords is written as no-break spaces and the words' own spaces as spaces, so the import leaves
  the padding out (and drops the direction marks closing in a piece read against its line).
- Tablature is engraved as on screen, none of it selectable; each line reaches the text layer as the file has it, an
  invisible monospaced text sized to the columns on the string's baseline, so it reads back as a tab.
- Grids are drawn as on screen, their names unselectable; each line reaches the text layer once, as ChordPro writes it, an invisible monospaced text. A
  line taller than a column is cut between its rows, as a tab's system is. A hidden grid prints nothing, and a section
  of nothing else neither its label, as on screen.
- The playing row **follows the reader's settings as the screen does**: transposition, capo, and tempo are the
  setlist's, else the reader's, else the file's. Key (the inferred one where the file names none), transposition, and
  non-zero capo with `showKey` ("2 (Em shapes)" where chords are named by the shapes, whose key the import reads back as
  the song's; "2 (chords as they sound)" otherwise, read back as the shapes over the same capo; diagrams drawn above the
  printed capo); tempo and time with `showTempo`, which also prints later changes. **Values are three spaces apart**, so
  the importer reads them back one by one. A value too wide for its row wraps.
- **A picture** is a row of its own, fitted to the column's width and height, so never cut; one a song starts with to
  the height its heading leaves, so a tall one never leaves the heading alone on a page. One the library lacks prints
  the placeholder's sentence, never selectable (read back it would be a lyric). One within a line, and a drawing, are
  never in the text layer either.
- `showOverviewDetails` is read as `showMetadata` from a file older than it.

### Direction

- **A song's texts are set in its direction**, the running order's in none. A right-to-left song is laid out from the
  right: texts end at the column's right edge, columns fill from the right (a song turning the direction starts a page
  when there are columns), the chorus is indented and barred on the right, diagrams listed from the right.
- A right-to-left text other than a lyric starts its layout's width before its edge, never its advance: the layout is a
  whole number of points wide with its glyphs at its right, so set by advance a text ends up to a point past the edge,
  and a boxed comment's text less than its 5 points in, by which the import finds the box.
- Music keeps reading left to right: tab, grids, preformatted runs, and engraved tunes move to the right edge as one
  block; degrees and chord names are never set right to left.
- A right-to-left lyric row takes its chords' anchors from the renderer's layout, as the screen finds them; every other
  row is measured by its widths. An overflowing chord starts the next chord line at the row's start, in a chords-only
  row marked as a continuation.
- A right-to-left row is laid out again while a chord would land off its edge (past the margin or into the chord
  before), the missing room added as marked padding on the chord's side: the import reads chords by the exact edge
  they hang from, and a moved one lands a letter or a word off.
- "Key: Am" is put together by a string (`print_label_value`), which a language may space or order otherwise. In a
  right-to-left app language each is wrapped in a right-to-left isolate, so it reads in its language's order inside a row
  set in the song's direction; the three spaces stay outside, and the isolates never reach the text layer. So is each
  line of the app's other words (a missing picture's sentence, a scale, a tuning, a setlist's date).
  In any other app language a right-to-left song's row of them is wrapped whole: values set apart one by one would swap.
- **A wrapped text is cut before it is laid out**, a paragraph a row, so `readAsCut` marks each piece to read as it does in
  the whole line. In a lyric and a comment with markup, whose offsets chords, pictures, and spans point into, the mark
  takes the place of the space at the cut (`readAsCutInPlace`), never a place of its own.

### Renderer

- The file is the preview at 216 dpi, same fonts.
- **The layout measures the advance a text is drawn with**
  (`PrintRenderer.width`), never the layout's size, rounded up to a whole point: each padding space's rounding adds up,
  and a chord after a padded lyric would hang a letter late.
- Every text style takes `withUnroundedAdvances`: a point is a pixel here, and the web and Android otherwise round letters'
  advances to whole ones, seen as gaps inside words.
- Export reuses one bitmap, read back in bands, checking cancellation between them. Text layouts and the notation
  systems a page draws (painted one system at a time, never a whole tune) are cached by page (the 8 drawn last), never
  by text or tune: a frame's pages always fit, while a frame drawing more texts than a per-text bound misses every one.
- Pictures are decoded at the size drawn: a file's page decodes its own before it is drawn, the preview in the
  background, the last 12 kept.

### Writer

- Each page a 4-bit gray image (16 levels print text and lines like 256), a page holding a picture 8-bit (sixteen band
  a photo), and only one with strokes drawn on it in color, its pictures still gray; compressed by `:data:formats`' `Deflater` (pure Kotlin: no platform offers common code a compressor; the zip
  writer uses it too), wrapped as zlib by `deflateZlib`, which also packs the share link's QR PNG.
- Invisible text (`3 Tr`) at the shaped rectangles, with tiny glyphless Type 3 fonts and ToUnicode maps, so exports are
  searchable, copyable, and reimportable without OCR. Runs on one baseline, font, and size share one `TJ` with explicit
  advances, or PDFium reads dense columns as vertical text. Fonts keep bold and monospace classification for import and
  split after 255 clusters.
- A run holding any RTL cluster is wrapped in a `/Span` with `ActualText`, since readers ordering by position would read
  it backwards; the importer honours it.
- No font programs are embedded, so visible glyphs match the preview.
- Written into the export's file (`ExportSink`) as each page is finished, every offset counted from what was flushed:
  the writer holds one page, never the document.
