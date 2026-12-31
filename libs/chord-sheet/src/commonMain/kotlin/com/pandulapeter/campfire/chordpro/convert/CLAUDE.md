<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# chordpro/convert

**A converter change is judged by the import corpus** (`ImportCorpusTest`, a private folder of other programs'
documents named by `campfire.importCorpus`): run it before and after, and read `report.txt`. A change lands only if
no document's overall score falls, unless the commit's author names the document and the owner accepts it. A document
that shows a new problem goes into the corpus with its corrected `.cho` before the fix; a test pins the rule the fix
adds. No rule names a producer or Campfire's export.

`ChordSheetConverter` is one deterministic conversion for plain text, PDF, and Word; it knows no file format. Its
heuristics and near misses are pinned in `ChordSheetConverterTest` and its siblings.

## Principles

- **No recognized song structure means escaped prose, not a guessed song** (`ChordProLiteralText`), and a line that is
  as likely sung (a single chord, `La La La`, "Time after time") is a chord or a field only with corroborating evidence.
- `ChordSheetStructure.hasSongStructure` is the one answer to "is this text a chord sheet at all", stricter than the
  converter (a single-token row, a Markdown link, a lone `(a)` never count): the import's rule for text under an
  unknown name, where a README or a licence must stay skipped rather than become prose.
- A blank line that only spaces a page's lines out is dropped (`ChordSheetLineSpacing`) only where the page also shows
  where its stanzas end (larger gaps, headings); every gap alike keeps every one. With its chords in brackets only larger
  gaps show it, since its stanzas may be of one line each.
- A heading is made of heading words (`ChordSheetHeadingWords`, one table for every app language), numbers, and counts,
  and of a remark only where brackets, a colon, or a number mark the line. One of words also sung (`Hook`, `Coro`, `R`,
  "Final chorus") is a heading only in brackets, with a colon, with a chord row or a blank line after it and no row over
  it whose chords it could sing, or standing and cased as two sure headings of the song do (`ChordSheetSungHeadings`). A
  pre-chorus is the editor's `pre-chorus`, never a site's bridge.
- **A song that heads or numbers any verse heads every part**, so a section runs to the next heading; one that heads
  none names only the paragraph under each heading (going on over a staff, or a lyric keeping the section's own look). A
  numbered verse ends at its blank line unless choruses are headed on a line of their own. A chorus labelled on its
  first line of words (`Ref.: Sing it out`, `ChordSheetChorusLabels`) is never a recall, and ends at the first blank
  line, numbered line (`(1)` only where it numbers a verse, else it is the chorus's alternative ending), or heading,
  going on over a blank line only in a sheet spaced apart line by line (where a stanza set otherwise, a number, or a
  verse's heading then follows, none of these a sign where the chorus opens the song) or to a stanza in its own bold or
  italic; where nothing shows its end the label stays text, since a chorus running over the next verse is worse than
  none. Rows of chords alone after a section's last words are outside it. A section naming its stanza alone, but for a
  numbered verse, a labelled chorus, and one of a single line, goes on over a blank line where the next stanza opens
  with one of its lines again.
- A chorus heading is a recall where nothing is under it, where it asks for a repeat, where it closes a verse in a song
  that heads and numbers none (right under it, apart from words with no chords of their own), or where it stands
  otherwise than the heading of the first chorus written (`ChordSheetChorusCalls`), but never over a line of that chorus.
- A line drawn with marks alone (`----`, never a staff's string) parts like a blank line, and is kept only where it stands
  between two. So does one mark alone (`*`), but a dash or a bar line only with no line of a single word or chord beside
  it, where it is sung or a grid's.
- **Columns are a monospace display's** (`ChordSheetColumns`); a chord pointing into a cluster is set before it.
  `clean` keeps a joiner only after a character of a script that uses one (emoji sequences,
  half forms, Persian), never after a European letter or a space; a right-to-left span's characters are judged with the
  same neighbours. A chord drawn over the last 30% of a glyph half an em wide or more in a script written in syllables
  (an Indic syllable, a CJK character; never a Latin, Greek, Cyrillic, Armenian, or Georgian letter, which proportional
  type also draws that wide) is the next glyph's, as the eye reads it; over any other one only a rounding before the
  next glyph is.
- A row's columns are read only in text laid out in characters, and only where they were kept. A row of three or more
  chords one space apart over a much longer lyric, set in or not, and any row of several in a typed song (never a
  document's, placed by an indent or a position) with three such rows or more, none keeping a gap of two or set in past
  its lyric (`ChordSheetRowColumns`), is written above its lyric, over a right-to-left one the last name first, which is
  the order its columns would have played it in. The first of the two stays where it stands if
  it is set in and its last chord reaches the lyric's last word, never over a right-to-left lyric.
- In a song with its chords over the words a line ends in chords only behind a gap no words leave
  (`ChordSheetChordsBehind`): behind an ordinary space they are sung (`who I Am`, `Mr. B`).
- In typed text only, chords one a line are one row where no lyric is under them (`ChordSheetStacks`). Over a
  lyric the last stays on its syllable, since a lyric cut into pieces, each under its chord, looks the same.
- A song whose rows are all bare letters plays them only as a sheet full of them, one coming back as in no index
  (`ChordSheetLoneChords.isSheet`).
- **A chord row that opens with a bar line is a grid**, over a lyric too: its chords are counted by bars (and beats),
  so it stays a one-row grid above its lyric. `||:` / `:||` are written as ChordPro's `|:` / `:|`, which it would
  otherwise read as chords.
- Over a lyric, the bar lines and repeat counts of any other chord row are dropped, but `N.C.` stays where it stands,
  and a count closing the row is written after the lyric, one brace over several lines at its own line alone. A
  `\` among a row's chords is a strum mark, dropped. A row of chord names (or playing marks, `PM`) against a tab staff
  is a line of the tab, kept as it stands in its columns against the strings, and so is every row of marks between the two
  (`ChordSheetStaffRows`); a row of chords under a staff is played after it. A staff is told by its block
  (`ChordSheetStaves`), never by one more pattern for how a site names a string.
- **Signs round chords and a song's own spelling of them are rewritten before anything else reads the song**
  (`ChordSheetLooseRows`, `ChordSheetSpellings`, `ChordSheetRomanChords`), never read by a rule of their own further on.
  A word nothing reads stays at its place as a remark (`[*riff]`) only where the row's chords outweigh it and the song has
  rows over its lyrics (`outweighsDoubts`), and says nothing of the sheet; a word less here is never answered with a
  pattern for it. Names run together (`DMCA`) prove nothing, and in small or spelled
  names are read only by the spelling the song or its book shows, where only Latin ones no word is typed as (`sim7LA`)
  count. A chord in brackets
  behind each chord (`C(G)`) is dropped where it is the song in a second key, one distance away throughout; any other
  stays in its brackets (`[(G)]`). `Bm7(5-)` is written `Bm7(b5)` here, the shared grammar staying as it is, since a `/`
  or a sign after a number there would be read as a bass or an alteration. Chords joined by arrows pointing left (`Am <-
  C`) stay text: their order alone would say the opposite. A minus set a space behind its name (`FA# -`) is a minor only
  in a song whose rows set no dash between two names, and behind a letter (`G -`, as likely a chord held) only where a
  minus is stuck to another name of the song too (`A-`); a `-7` or `+7` that joins the chord before it stays as a note.
- A header line is cut at its gaps only until the first line that holds chords, a book's title anywhere, before the
  chords, the capo, or the figures far behind it (`ChordSheetHeaderParts`): a first row in small Latin names is no chord
  row by itself yet, and cut up it would be a lone chord a line.
- **A web page with chords in brackets among its words is converted only where it is mixed** (`isMixed`): a chord row, a
  tab, or a heading beside them, and no directive. Its bracketed chords stay as they are. One with none, and no
  directives but page breaks and the header over its first chords, is the chord sheet it looks like (`sheetOf`). A pasted
  or opened file of either text stays byte for byte.
- Over a tab, a heading naming no section (`Intro`, `Solo`) opens one of its kind, until the next heading or lyric; a
  label naming none (`Part 1 of 2`) is the tab's own. A note in parentheses on a line of its own right over a staff
  (`(let ring)`) is a comment there, not a lyric ending that section; one over a lyric is a backing vocal.

- **A sheet is converted whole, so its length is bounded by what that holds in memory** (`ChordSheetLimits`), counted
  in words and lines rather than bytes: a longer one is refused before it is laid out, and every caller says so.
- `convert` hands ChordPro back untouched, a document only where it writes directives: one with chords in brackets among
  its words is a book like any other, split and converted, its brackets kept (`ChordSheetInlineBrackets`). Only the
  import of a plain text file reads the plain lines naming its song (`withPlainHeader`), and only where a labelled line
  stands right under them: a lone first line may be a lyric, and of two names no label follows either may be the artist,
  so those stay in the song.
- A regex asked of every word or line stands behind a plain test for a character it cannot match without (a digit, a
  colon, a sign; never a letter where case is ignored): on Android each question costs a native matcher, matched or not.

## Words any sheet may print

- The playing details row (read from the same labels as `strings.xml`, in every language the app prints), a sounding
  capo (`print_capo_sounding`: imported as the capo chart, chords moved down, tab frets kept) and a capo's shapes' key
  (`song_details_capo_shapes`, written as `{key}`) are read from any sheet by the words Campfire's export prints them
  in; change both sides together. The importer's `ChordSheetText.clean` drops the word joiner from any text.
- A row holding right-to-left text arrives as one span in reading order over its glyphs (`ChordSheet.Span.pieces`), and
  its chords are set by the glyphs' edges, within an em of the lyric (`ChordSheetBidiAnchors`).

## Other producers

- **A plain text whose letters mostly read from the right is laid out as a right-to-left display shows it**
  (`ChordSheetPlainText`), unless the page it was read from says which side its columns are counted from
  (`ChordSheet.ofPlainText`'s `direction`): every line flush right, its chord rows aligned visually, not logically, so
  read by index their chords would land in the opposite order. A chord row exactly as long as the lyric under it was
  padded by a page that sets its rows left to right, so its spaces stay where they were typed; so do every chord row's
  where two or more end in spaces and none starts with one (laminor.org, copied). A staff and the chords over it are
  read from the left there too, as they were typed. On a page said to count from the left, a line mostly of
  right-to-left words under a chord row is laid out as that display draws it, in any other text by its letters' order.
- A book of five pages or more is cut by the types that open songs all through it (`ChordSheetTitleTypes`) and by the
  numbers it counts them by, five of its songs at least playing chords, or forty titles: a web page's own headings do as
  much. Between a number and the next one no other title of that type opens a song. Where nothing else tells its songs,
  numbers alone in the margin beside each one's first line do. Contents naming the first line of five pages or more,
  twice as many as that type opens, name its songs too. Any other document is cut by a title type that stands out, else
  by a contents page. A type that stands out only from small print around the song (a consent box) opens no song past a
  page's first line. A page half of whose lines name other songs' titles is a list of them (`ChordSheetContents`), no
  song, nor is a cover on the first page or an imprint before the first title. A chapter's name (over the columns,
  larger than the titles and over one, or on a page of its own that holds no stanza) and a header over a page's first
  title, larger than it, on three pages, or in a type most of them have there, are no song and no lyric of the one before. **No song is left out silently**: whatever else stands there, words without chords or a
  preface, stays a part of its own to untick.
- **A song short of evidence is read as its book is** (`ChordSheetWriting`): Latin or spelled-out names, a small name
  for a minor, a minus for one, chords printed behind the words of each line (`ChordSheetChordsBehind`), the width of a
  column its lines wrap at and whether they open with a capital (`ChordSheetWrappedLines`). What the song shows itself
  comes first, and one line of one syllable stays sung.
- **A `B` is the German B flat only where the song's chords lean to flats** and its book calls the natural note `H`, or
  its own key is out of tune with a natural one (`ChordSheetFlatB`), or where it spells flats out (`Es`, `As`), or its
  page names both notes in its own scale (the caller's to say, since the crop leaves that out) and its chords neither
  lean to sharps nor fit a key with a natural one better: such a page's songs are typed either way. The lean alone is
  mostly wrong in songs without an `H`, and neither a language nor the way minors are written says it. A bass on `B` is
  flat only under a chord holding that note (`Gm7/B`, never `C/B`).
- **Then each song is cropped**, but for a book's (cut by its titles' type, its numbers, or five page tops its contents
  name, which the model, trained on one song a page, reads mostly as clutter, scored song by song too), by the page
  model's scores of the whole document's lines (`pageScores`, read through `ChordSheetPageLines`, the one mapping the
  model was trained on: **change it only with a retrain**), held to the model's crop rule on its own lines, so the
  contents page still splits. A book never asks for the scores, which cost seconds (`convertInSteps`).
  Above the song a line with a 2% chance of being the title or artist is kept (the header
  the converter reads; below it such a line is a printed page's running header). A chord row straight after the song is
  kept (the model reads a lone closing chord as a page number). A song the model sees none in is converted whole.
  `METADATA` lines are kept, so the rules below find a key or capo the clutter around it hid.
- A section set apart by look (`ChordSheetLook`: bold, italic, or inset) ends where the lyrics return to the verses'
  look, not only at the next heading; with no heading, a run of bold or italic lyrics is a chorus. An inset alone is
  not one (a second column or a bridge starts further in too), and a run right under the title is the header's (a
  credit, an album).
- Chord shapes listed one a line, or several and nothing else, or in a table with a row a string, become `{define}` lines
  (`ChordSheetDefinitions`). Of a chord listed both plain and starred (`G/B`, `G/B*`) only the plain line is: the star is
  dropped where the chord is played and the app reads no starred name, so no name defines the starred shape without
  mislabelling one. It goes, with the list's label (`Chords used:`), where every other line of the list became a
  definition; otherwise it stays text. One of several on a line or in a table that no name can define is a comment
  instead, since its line is gone. A staff strummed once a chord looks like a table: under a heading, among the song's
  chords, or coming back to a chord it is a tab.
- The ChordPro program's plain text (`ChordProTextExport`): `-- Start of verse` / `-- End of verse` markers, a `-- Title:`
  line, and a literal `{chorus}` recall, which would otherwise make it pass for ChordPro, are read as headings, the title,
  and a recall.
- What the ChordPro app prints is read back too: margin section labels only where every other line of their column
  starts right of them, so a lyric against the left edge keeps its first word.
- A page whose chords lose their places on copy, leaving each on a row of its own and its spoken name in the lyric
  (`(C sharp minor)These`), is set back into chord rows over the lyric by `ChordSheetSpelledChords`, only where every
  spoken name's root is the next chord's. A page whose names are a line each, the lyric cut into pieces between them
  (an offscreen web view's `innerText`), has its pieces joined first, up to the row's last chord and the piece after it.
- **Garbled text is repaired in one step before anything reads it** (`PageTextRepair`, a cropped page's alone; bars and
  controls of another encoding in `clean`, any text's), never by a rule of a later reader, and never in ChordPro. The page
  model reads the page as it came.
- Genius's injected `You might also like` and closing `12Embed` are left out of a song (never of prose).
- **A chord site's details and chrome** (`ChordSheetSiteDetails`, by labels and words in every app language, never a
  site's name): a details block whose labels the copy glued onto the values before them (`Tuning: E A D G B EKey: G`) is
  cut back into a row, and one whose last label's value fell onto the next line (`…Capo:` over `2nd fret`) gets it back
  where that line is only a value of the field's shape. Values that are the site's (difficulty, a transcriber's credit)
  and whole lines that are its controls or calls to action (`Autoscroll`, `1,234 views`) are left out only before the
  first chord row, after the last, or alone between blank lines: between two lyrics they are as likely sung. `Author:`
  alone stays (`Autor:` and its like name who wrote the song), and goes only glued into a row beside a site's value
  (`52Difficulty:`). A list of the chords the song plays, one a line or on its label's (`ChordSheetChordList`), goes
  only corroborated: three or more, each once, all played in the song (before it, of four or more, three in four),
  outside it and under no heading, with a short label right above it naming chords in an app language. After the song an
  unlabelled one names most of what is played, or it is the last bars. Any detail past the header but a closing
  composer's credit stays.
- **One reader of a line heading a page** (`PageHeading`) serves the converter, the crop, and the browser's title. A
  word that is an ordinary one too (`text`, `letra`) names the page's kind only beside another or before "the song";
  `by` names the artist only after the kind or a quoted title; `de` and its like never do. A Persian heading opening
  with "chords" needs no "song" after it. What only the rest of the page settles is `PageTitleWitness`'s and
  `PageTitleOrder`'s (of `A - B` the side that is sung, or that the browser's title names alone, is the title; a side of
  one word needs both signs), never a guess here.
- A page's lines the model calls details (`Rendered.isDetail`) are read wherever they stand, by labels and sentences too
  ordinary for any other line, and a comment where nothing reads them, never sung nor lost. A row of values with no
  labels gives no key: it is the recording's, and disagreed with the chords on half of the pages read; a key on a line
  of its own is the song's. A document or a paste has no such marks, and keeps the rules above; there a bare `3/4` is
  no time signature, since it may count the page.
- **A line read as a detail by its place** (`ChordSheetDetailFields`) fills a field once the song is converted, only one
  it leaves empty, never as a line reworded for the header's reader, which would look for a title to go with it.
- A right-to-left row whose words are spaced with no-break spaces too (no plain space between two words) keeps them:
  there only a run a chord before it reaches into, past the letter before it by more than a rounding, is padding
  (`withoutBidiPadding`); in a row spaced with plain spaces every such run inside a word is. A right-to-left row is never
  read as the wrapped rest of the one above (`ChordSheetWrappedLines`), which is measured from the left and by capitals.
- **Verse is never joined for filling its column**: its longest line leaves no room behind it either, so a row is the
  rest of the one above only where something else says so (`ChordSheetWrappedLines`). Verse opening its lines small in a
  book that does stays as printed, wrapped lines among it.
- **Documented limits**: `Artist - Title` is read artist first, since both orders are common on the web, and so is
  `Artist: Title`, but only on a page's heading whose own browser title holds both, a label being as likely (a category,
  `PageCategory`, is on neither side the artist), and two bare lines title first; a title ending in a page word with no
  credit after it (`Three Chords`) loses that word, and a title alone once more between blank lines right under the
  header is left out, sung or not.
- Under the title of a plain text, a line longer than it is the artist only where its capitals show a name
  (`ChordSheetArtistLine`): a lyric taken for the artist would leave the song, which is worse than an artist missed, so
  a line in a script without case, in capitals only, or of one word stays in the song. So does one opening with "by"
  and no name ("By the rivers of Babylon"), and, a blank line below the title, "By" with a capital unless metadata
  follows ("By Galway Bay"): there only "by John Smith" over lines that start with capitals is the credit.
- A title far above the song, over many details or a wide gap, is not guessed: the file's name or a label is right more often.

## Entry points

- `convertFragment` converts what is pasted into the editor: the body only, no title or credit guessed and metadata
  lines kept as text, since the song it goes into has its own header. Only a paste with a chord row or a bracketed
  heading (`[Verse]`, which ChordPro would read as a chord) is converted; in the editor's panes also lyrics
  whose stanza opens with a heading naming a sung part with words under it (`readsHeadingsAlone`), never another app's song body, whose words
  are its own. A bare one right over its words is as likely sung, and stays a lyric unless another heading of the paste
  is sure (`ChordSheetNamedLyrics`): then every one opening a stanza is a heading and ends the part before it.
- `setChordRows` sets the rows a format marks itself as they are marked, guessing nothing (OpenSong); `guessesTitle`
  off is for a caller that has the title from another app's field.
