<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :libs:chordpro

The ChordPro format and the reading of ABC tunes into it (chord sheets are converted by `:libs:chord-sheet`). **No
dependencies at all**, not even Koin: stateless `object`s called directly. Everything is pure and tested in
`commonTest`; rules pinned by a test are not repeated here.

**Where ChordPro reads a line as meaning something, Campfire reads it the same way, never against the standard; where
ChordPro rejects one (a warning, an ignored line, nothing read), Campfire may take what the writer clearly meant and
mark the line as a problem in the editor (`edit/ChordProProblems`) so it can be fixed.** Writers write what ChordPro
reads.

## Rules that span the module

- **The dialect is defined once, in `syntax/`.** `ChordProLineScanner` is the one walk over lines; only
  `ChordProLyricEdits` (in `edit/`: the lyric edits the summary and the editor's caches carry their answers
  across) and `ChordProPrettifier` keep their own. A line ending in a backslash goes on in the next: what reads a song
  reads joined lines, what edits its text scans them as written, never putting anything between the halves of one nor taking a later half for a
  line of its own (`directivesOn`, `lineAfter`, `ChordProLyricMarks.ownLineOffset`). `MetadataKind` describes every metadata directive
  once, in header order, for every reader.
- **Whitespace is `Char.isWhitespace`, never regex `\s`**: the platforms' regex engines disagree, and pasted charts are
  full of non-breaking spaces.
- **`text/findAllInOnePass` is every module's `findAll`** in code Android runs (`.github/scripts/check_regexes.py`
  fails a `findAll` there; the `code-style` skill says why), and `replaceInOnePass` its `replace` with a lambda wherever
  the text may be long.
- **Text edits keep every other byte**: every edit changes the text, never the model, since it is written straight back
  to the user's file; only a placed row of bracketed chords moves its spaces, so each bracket keeps its column.
  `ChordProLines.joinLines` keeps the file's line separator and trailing line break.
  A new edit is added to `LineBreakEditsTest`, which tries each on songs of Windows line breaks.
- **A song is read with its first `MAX_TAGS` tags and `MAX_LANGUAGES` languages**; the file keeps the rest, and no edit
  drops them: `ChordProTags.addTag` scans the lines, and a language edit starts from `ChordProLanguages.declaredIn`,
  never from the parsed list.
- **A directive is added after the last of its kind, else into the header in `metadataOrder`**
  (`ChordProHeaderLayout`); adding a line never reorders the others, only Prettify reorders the header. A body
  `{key}`/`{tempo}`/`{time}` is a mid-song change, never the header's.
- **Delegated environments** (`abc`, `ly`, `svg`, `textblock`) are kept verbatim, with no chords, markup, or
  definitions: only an `{end_of_…}` (any, so a forgotten end is recovered) and a directive written with a colon are
  directives inside them, and a transposition writes each `abc` tune's own `%%transpose` (`AbcTranspositions`).
- **The model is immutable**, and the Compose compiler is told so (`gradle/compose-stability.conf`): never hand it a
  collection mutated afterwards. It says what a thing is, never how it looks. `ComposeStabilityListTest` keeps the list
  matching `model/` and `scales/`.
- The caller supplies NFC normalization and tag folding; this module has none.
- **`text/Graphemes` is every module's answer to what one character is** (UAX #29 extended grapheme clusters, Kannada
  and Gurmukhi viramas joining conjuncts too) and how many columns it takes; never count a `Char` as either. A spacing
  vowel sign (Mc) takes a column, as `wcwidth` gives it, and so does Thai and Lao's am, which is how the page corpus's
  chord rows over Indic lyrics land best. A chord written inside a cluster is set before it.
- **`language/` is the one answer about languages and scripts** for every module (`LanguageCodes.current` reads `iw` as
  `he`). `ChordProSong.textDirection` is a song's one direction: right to left where every language it declares is in
  `RightToLeftLanguages` (which the `add-language` skill's `language.py` reads), else by a vote of its lyrics' strong
  letters, a tie left to right.

## Model and parser

- `ChordProMetadata.displayTitle` is the one rule for naming a song.
- **`SectionType` has no `Tab` or `Grid`**: those environments switch the kind of line inside whatever section runs, so
  a solo of chords over tablature is one section. A *run* of tab or grid lines is the unit everywhere.
- **`abc`, `ly`, and `svg` lines are `ChordProLine.Verbatim`**; `textblock` is prose and stays `Lyrics`. Inside an
  explicit section a delegated environment is a run of its lines, as a tab is, and the section goes on after it;
  anywhere else it opens a section of its own; an `abc` run carries its tune's number.
- **Recalls are capped** (`ChorusRecall`): past an allowance proportional to the song, a recall draws as its heading,
  so a tiny file never expands into millions of lines.
- **The parser is total: it never throws or rejects** — the file is the user's and half of it may be under the caret.
- **Credits** (`MetadataKind.isCredit`: artist, composer, album…) name one more with each line, shown joined by ", " and
  edited as one value. **Say-once fields**: the first readable line wins. **Key, tempo, time** come from the header; a
  body line counts only where the header has *no* line of that field, an empty one included, which is how a cleared
  value stays cleared.
- `{transpose}` before the first line transposes the whole song; later ones, and body `{tempo}`/`{time}` that differ
  from the one in force, are mid-song changes that cut the section. Recalled choruses leave them out.
- **A plain `{chord}`** is a `ChordDiagram` block where it stands, cutting its section as a picture does, and defines
  the shape only where no `{define}` does; a name in brackets (`{define: [Am] …}`) is renamed and kept in them.
- **A grid row opened by `|S` (or `|s`) is a strum pattern** (`GridStrums`): its strokes are never chords, whatever the
  notation; a `GridStroke` is what it is rather than how it is drawn. A grid's bars, as written and as heard, are `grid/`'s.
- **An environment's start and a `{chorus}` recall read their attributes as ChordPro's `parse_kv` does**
  (`ChordProKeyValues`: quoted or not, `label=Intro` too, a stray word a keyword). Where ChordPro drops the label, it is
  kept: beside a stray word or any attribute but `cc` and `name` on a section's or tab's start, in a quote never closed
  (read to the value's end), and `0`; all but `0` marked (`ChordProProblems`).
- **A grid's start line is read as ChordPro's `Song.pm` reads it** (`GridShapes`, for every reader: parser, summary,
  text rewrites, highlighting, importers). A side the shape gives a margin is a label, never drawn, played, or
  transposed as a bar.
- **A backing style** (`backing/`) is `x_` directives alone, never an environment: nothing of it is drawn or rewritten.
- **Markup** (`ChordProMarkup`): `<b>`, `<i>`, `<u>`, `<s>`, `<sup>`, `<sub>`, and a `<span>`'s colour (and their HTML
  and Pango spellings) in a lyrics line move into `Lyrics.formatting`; an `<img>` becomes an `InlinePicture` at its
  place, never a character of the text, and a bracket in its tag is no chord's (a file's name may hold one); the other
  inline tags are dropped, the file keeping them; tags are read inside one line only, and any other angle bracket
  (`<intro>`) is lyrics. A chord renamed inside markup keeps the tags around it. A comment keeps its markup in its text,
  since its chords are rewritten there after parsing: whoever draws it calls `ChordProMarkup.strip`.
- **`{chordcolour}`** (`ChordProColors`: `#RRGGBB`, `#RGB`, or a CSS name) colours every real chord after it, across
  sections, until the next one; an empty or unreadable value, and `foreground`, give back the reader's colour. It is the
  one look the model carries (`Lyrics.Chord.color`); annotations and marks never take it. `{textcolour}` is read the
  same way into `Lyrics.color`, for lyrics lines only (never a comment, tab, grid, text block, or delegated line).
- **A chord row's repeat counts, bar lines, and beat dots are marks** (`ChordProRowMarks`), written back as their bare
  text; a sung line, and a line of a mark alone, keep them as lyrics. A word is never one: `twice` is written
  `[*twice]`.
- **A star after a chord name over a tab marks a second shape** (`G/B*`, `ChordProChordNames.withoutShapeMark`): the row
  reads, transposes, renames, and lists the name before it; `isChordName` stays false for it, and a leading star is an
  annotation (`[*text]`).
- **`{image}`** is a block where it stands, cutting a section as a break does; every attribute is kept. **The files a
  song names are read generously** (`ChordProImages.referencedSources`, and the same set in
  `ChordProSummary.imageSources`): definitions, `<img>` tags, selectors, delegated environments, `#` lines, and a quoted
  name read without escapes too count, since the set decides which library pictures are kept, exported, and guarded from
  a sync deletion.
- **A song's own SVG** (`svg/`, `pictures/`) is drawn whole or not at all: an element or a style the reader does not
  know refuses the picture, which keeps its notice, and no address in it is ever followed. Sizes, nesting, and what
  `<use>` repeats are bounded. One with an `id` is drawn only where it is named, and names are resolved once the whole
  song is read, the last definition winning, as in ChordPro; an `{image: id=…}` alone takes the last file defined above
  it first (`ImageBlocks`).
- **Attachments** (`{meta: attachment <library file> <name>}`) are read the same generous way
  (`ChordProAttachments.referencedSources`, `ChordProSummary.attachmentSources`); a source is a bare file name, never an
  address or a path. **`libraryFilesNamedBy`** (and `ChordProSummary.librarySources`) is the one set of files a song
  keeps: every caller deciding what to keep, export, or guard asks it, never the pictures alone.
- **Conditional directives** (`syntax/ChordProConditionals`): the parser knows no reader, so a song is read for an
  instrument by parsing `resolved(text, selectors)`, which keeps the file's lines where they are (a line left out is a
  bare `#`). Read as written, a directive with a selector is dropped, a negated one holds, and a section's start is
  the section. No directive is passed by: a tab and a delegated environment are left out as a section is, and keep
  their selector where it holds, as a definition naming its instrument always does (`voicings/` reads it). A selector
  naming a metadata item or the user, which ChordPro also matches, is never one. The notation is the whole file's: a
  part left out may hold the only German `H`, so `resolved` writes such a file in the standard notation first.
- `ChordProSplitter` splits at `{new_song}` outside delegated environments. `comparable` (what an import compares
  against the file on disk) also folds line endings, notation, and directive spellings, which Prettify must not do.
  Both drop a BOM anywhere, or a `{title}` behind it would read as lyrics.

## Tests

`ChordProSerializer` lives only in `commonTest`: the round-trip oracle `parse(serialize(parse(x))) == parse(x)` every
model change is held to (the app never writes a model back).
