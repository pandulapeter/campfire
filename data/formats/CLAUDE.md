<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :data:formats

Pure-Kotlin PDF and Word text extractors, MusicXML reader, zip reader/writer, SQLite table reader, image header
reader, and binary property list reader, on no third-party library (only `kotlinx.coroutines`) and no module but `:data:model`, `:libs:chordpro`, and `:libs:chord-sheet` (a document is
extracted into its `ChordSheet`): no `FileStorage`, no Koin, no network. Public is only what
`:data:source:local:implementation` uses, the `Deflater` `:presentation` compresses PDFs and PNGs with, and the
`ImageFormats` it tells a picture to shrink or convert by. Documents are read locally, never rendered, uploaded, or
kept.

## `document/`

- Images are never decoded. A font program is opened only for its own encoding, and only where the PDF gives the font
  neither a `ToUnicode` map nor a named encoding: what the PDF says wins, and glyphs it leaves unmapped stay out. The
  programs have a budget of their own, past which they say nothing, so that they never cost a book that reads without them. A program that
  only numbers its glyphs (`G24`) says nothing, and its text stays unreadable: guessing the letters from a shift would be a
  rule for one producer. `DocxTextExtractor` opens only `word/document.xml` and `word/styles.xml`;
  the XML parser passes over a DOCTYPE naming an external DTD (every MusicXML file has one; it is never fetched) and
  refuses one with declarations of its own, whose entities could grow without bound. Deleted text and external parts are left out.
- **Every limit bounds untrusted input; keep them all**, including the per-document work budget (re-reading a shared
  form or contents stream is paid for), the font-table-entry budget (shared `/W` and `/Differences` arrays and CMaps
  paid for each time), and the syntax budget every object parse of a document shares, the recovery scan's included.
  Bridging spaces are charged to the text budget, so a tiny monospace font cannot pad a page to hundreds of megabytes. A
  budget running out is `PdfLimitException`, not a malformed object.
- Damage is local: a malformed page, font, or form costs only itself, and a page that cannot be read, or not all of
  it, is named to the user (`ChordSheet.Page.isUnread`), with the text it still has kept. An object a whole file does
  not hold is null by the specification and loses nothing, but one of a file cut short was there; the document fails
  only when more than half its glyphs or pages do. Budgets, a broken page tree, and over 2,000 pages fail it whole (a
  songbook silently losing its tail is worse than one reported unreadable).
- An encrypted PDF is a `ProtectedDocumentException`, one that opens without a password included (its permissions are not
  read): never decrypted, so that the import can advise an unprotected copy.
- Engraved music (more glyphs in a notation program's font than others) is a `SheetMusicException`, so that the import can
  advise exporting MusicXML instead: every program draws its notes differently, so they are not read from a PDF.
- A song drawn as pictures under a header of text (a site's export) is unreadable too: where images are placed, never
  what they hold, is counted. A logo, a cover, or a few rows of chord diagram pictures stay far below the bound.
- Must stay linear: `PdfStreamEnds` finds every `endstream` once per file; at most 1 KiB of whitespace is walked past a
  declared `/Length`.
- Columns: a gutter is **found at every half point, not sampled** (a dense layout leaves less than a word's gap); a side
  holding less than a fifth of the text, its blanks counted, is a column only where no line crosses the gutter and its
  lines follow each other (credits at the right margin do not), and a lyric beside the gap in its chord row is none, nor
  are the chords printed right of their words, level with them or not: read as a column, they land under the page's last
  song. A table printed beside a song (a strumming pattern) is read in its rows, and a page with many music signs across
  its whole width. A line of the page's margins never hides a gutter. A page whose letters mostly read from the right is
  read from its right column.
- Text drawn wholly outside its clip (the page's crop box to start with, then the box around each `W` outline and a
  form's `/BBox`) is not on the page, and is left out before anything is read from it: a page set into another draws all of
  itself again there. Text the edge only cuts into is kept whole, by the glyphs drawn one after another in one clip.
- Running lines are judged on margins laid out across the whole width, never by the columns: a short last page can read
  as columns and cut its header apart. One runs on half of the pages, or over a stretch of them, which keeps the first
  of a line naming it (a chapter, a song over its pages). A number in a running line is the same on every page or counts
  the pages, so a heading opening two pages (`Verse 2`, `Verse 6`) stays, and so does one counting the pages in type
  larger than theirs, no other such line under it, in one word that names no page (`Psalm 7`, a song a page); a page count is never a bare `1/2`, which a
  time signature also reads as. A page number is known above the margin too where the lowest lines of half the pages
  count them, and a header or footer in a wide margin where half of the pages share its baseline and few differ in its
  words: names that do (a song a page) are titles, and chords or a call for the chorus end the songs there.
- On one baseline, glyphs all set in monospace and glyphs set in none, four ems apart or more, are two lines (a page's
  button printed level with a sheet typed in monospace), each read in the column's direction, a monospace chord row
  last, so nothing stands between it and its lyric; a chord row's gaps and a proportional line stay whole.
- Chord diagrams are left out before the lines are set; chord names alone stay (a small chord row over its lyric). A
  one-mark row joins a run (a barre's position) but does not make one, so a page number under a small chord-only outro
  does not take it along. A small chord row over a count row of bare digits is still taken for a diagram: nothing in the
  glyphs tells it from one.
- A blank line's step is measured on a quantile above the median, since a chord row sits closer to its lyric than to the
  lyric before it; Chrome sets an Indic script's every line over two ems apart. A line drawn of spaces alone is blank
  only where the lines around it leave room for one, and a step is measured past the chord rows printed beside it.
- An `ActualText` over glyphs on one baseline replaces them (how Campfire's export carries right-to-left runs in logical
  order); the glyphs stay as its `pieces` where they spell its text in order, so the converter still knows where each
  character is drawn. One spanning several baselines (a hyphenated word) is ignored. Glyphs mapped to nothing count
  inside one (Chrome spells Indic clusters only there), so a cluster is neither lost nor read with a space before it.
- Other producers draw right-to-left text glyph by glyph from the left, so such a line is reordered; a line with an
  `ActualText` is left alone. A mirrored bracket is read as drawn (ReportLab) or as meant (Chrome), whichever pairs the
  line's brackets.
- Page, operator, and work yields keep the web build responsive.

## `zip/`

Exists because no multiplatform zip library covers wasmJs. Reads STORED and DEFLATE (one decoder, after `puff.c`),
ZIP64 included; encrypted or otherwise compressed entries are left out.

- **`ZipWriter` deflates each entry where that makes it smaller, else stores it** (decided by trying, never by name),
  with `Deflater`'s fixed Huffman codes. Every Campfire version reads both. The output depends on the entries alone,
  since a shared copy is rebuilt from the library's files and must come out as the same bytes. An archive is smaller
  than what it unpacks to, so whether an import would take an export is judged by its entries' sizes
  (`ExportedFile.unpackedSize`).
- **ZIP64 is written only past what the 32-bit format holds**, so an archive within it is byte for byte what it was
  before (the tests' digests). An archive merely ending past 4 GiB needs them too, or the reader takes it for a wrapped
  one. The tests lower the limits through `write`'s internal overload, never production's.
- **The writer streams**: it holds one entry and the central directory's names and offsets, never the archive (no data
  descriptors). An entry over 1 MiB is tried on its first 64 KiB before it is deflated (`LargeFileMemoryTest`, in a
  128 MB JVM, is the proof); entries up to 1 MiB come out bit for bit as before.
- **Declared sizes are only a first guess.** Entries are judged by name and declared size before inflating
  (`EntryPolicy`), or under an uninformative name by a 512-byte peek (`Sniff`); a declined peek costs no budget. The
  caller's import budget is charged before an entry is read; inflation stops at the declared size. Each entry's
  compressed bytes are charged once, and may not add up to more than the archive holds (zip bombs pointing many entries
  at the same bytes). The buffer starts at no more than 1 MiB whatever the directory claims.
- **A declared size the data cannot be is a damaged entry** (`ZipDirectory.canProduceDeclaredSize`): a stored entry is
  its compressed bytes, and no deflate stream inflates past `MAX_DEFLATE_RATIO` (1032, two bits per 258-byte match;
  zlib's best over zeros stays under it, `DeflateRatioJvmTest`). The walk charges such an entry (`onCharged`) and leaves
  it out unreadable without asking for a sink, so nothing is set aside for a lie.
- **One reader**, a walk that never holds an archive or an entry whole unless its sink does. The caps are refused
  before anything is allocated, and every sum of declared numbers goes through `checkedSum`. A directory says what it
  cost of both caps, so a caller can carry what is left of them across nested archives.
- **ZIP64 follows what real writers write** (`RealWriterArchives`' KDoc says what each wrote). The ZIP64 record's values
  win over stale 32-bit ones; only the end record's own disk fields are checked (Explorer and OneDrive write wrong ones
  in the others). An end record needing ZIP64 without a record is damaged; one needing none reads without ZIP64 however
  broken its ZIP64 record. A central header's marker without its `0x0001` value leaves the entry out; local headers'
  ZIP64 fields and data descriptors are never read. A ZIP64 entry's data ends before the central directory. A 64-bit
  value with its top bit set is refused, and per-entry caps and the budget apply to 64-bit sizes unchanged.
- **A file past 4 GiB with no ZIP64 locator is `WrappedArchiveException`**, a public `ZipException` a caller tells apart
  from a damaged archive: its tool wrapped every size and offset around, so it is refused, never recovered.
- `ZipDirectory.walk` reads an entry of any 64-bit size into its sink; `ZipReader.read(source)`, which holds entries in
  memory, leaves out one of 2 GiB or more.
- **The inflater**: the PDF reader runs it without suspending (no `runBlocking` on the web), where a real suspension is
  an `AssertionError`, never a damaged PDF; zlib is the `desktopTest` oracle. A sink is ended exactly once: `close`, or
  `abandon` on any failure or cancellation.
- A directory going on past its declared count is walked to its end, never as far as the count, since the rest would go
  unreported: a count short by a multiple of 65,536 wrapped around (no ZIP64) and reads, any other is damaged.
- An unreadable entry is left out and reported by name (the module's one print), an encrypted one as `ENCRYPTED`; only
  an unwalkable archive is a `ZipException`, one past its caller's caps an `ArchiveLimitException`.
- Entry names are UTF-8 where flagged or valid (macOS does not flag), else code page 437. A backslash is a separator too
  (Windows PowerShell 5.1).

## `sqlite/`

- For other apps' libraries only: tables read front to back, never a query, an index, or a write.
- Damage fails the table whole, never the row. The write-ahead log beside a database is part of it: without it the rows
  are those of its last checkpoint.

## `plist/`

For OnSong's shared sets only: Apple's binary property list and the objects `NSKeyedArchiver` writes in one, read when asked
for. Objects may overlap and be named any number of times, so each is read once and all of them within a budget.

## `image/`

Layout reserves a picture's room before decoding it, so `ImageInfo.of` reads only the header, never past a file's first
64 KiB (a JPEG frame header behind more metadata is not read). The size is as displayed: JPEG EXIF orientation 5–8
swaps the sides. A side over 32,768 is refused, so a lying header cannot reserve a huge box, and so is a picture over 25
megapixels (`MAX_PIXELS`, `isOverPixelLimit` telling it apart): Skia (desktop, iOS, web) decodes a whole picture before
scaling it, and a megabyte of flat PNG can claim a gigabyte decoded. Every size the app draws by comes from here.
A header says nothing of a file cut short, and no platform's decoder fails on one (it draws blank, or in part), so
`ImageData.isCutOff` decides by structure: such a picture has no size (`LibraryImages.shownSizeOf`), so it is shown as
missing. A JPEG or GIF with some of its data is never refused, since many are written without their end mark.

`ImageLocation` cuts a photo's GPS data by overwriting it in place, never moving a byte: the orientation shares its
directory, and the offsets of the maker's own notes cannot be rewritten.

## Tests

End-to-end document goldens live in `:data:source:local:implementation`. An extraction change is judged by the same
import corpus as a converter change (`chordpro/convert/CLAUDE.md`).

The `*FuzzTest`s damage valid documents and archives from fixed seeds (`zip/Mutator`): a reader may refuse one only with
an `Exception` (a `ZipException` for the zip reader), never an `Error`, nor read past its budget; raise the counts to
explore, never in a commit. A hang a hostile layout causes is tested as the root `CLAUDE.md` says (the inputs built
before the clock starts); a budget, by sixteen times the hostile repetitions against a count already past it
(`assertTakesTimeCapped`); a refusal, against a benign twin of the same size (`assertTakesTimeLikeItsTwin`). A `runTest`
doing so takes `TIMED_TEST_TIMEOUT`. Archives past 4 GiB are read through `SparseZipSource` (headers at their offsets,
zeroes between), so CI never writes gigabytes.
