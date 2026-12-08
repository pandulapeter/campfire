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

## Rules that span the module

- **The dialect is defined once, in `syntax/`.** `ChordProLineScanner` is the one walk over lines; only
  `ChordProSummaryCache.safeLineAt` and `ChordProPrettifier` keep their own. A line ending in a backslash goes on in the
  next (`ChordProContinuations`): what reads a song `read`s joined lines, what edits its text `scan`s them as written,
  except that an editor of one kind of directive joins that kind's (`withDirectivesJoined`) and `ChordProHeaderLayout`
  reads a continued directive as one. `MetadataKind` describes every metadata directive once, in header order, for every
  reader.
- **Whitespace is `Char.isWhitespace`, never regex `\s`**: the platforms' regex engines disagree, and pasted charts are
  full of non-breaking spaces.
- **`text/findAllInOnePass` is every module's `findAll`** in code Android runs (`.github/scripts/check_regexes.py`
  fails a `findAll` there): Kotlin starts a matcher for each match, which Android's copies the whole input for. So does
  a `replace` with a lambda, which is `replaceInOnePass` wherever the text may be long.
- **Text edits keep every other byte.** Tags, languages, links, cover, metadata fields, transposition, and notation
  conversion edit the text, not the model, since the result is written straight back to the user's file, but a placed
  row of bracketed chords, whose spaces move so each bracket keeps its column.
  `ChordProLines.joinLines` keeps the file's line separator and trailing line break.
- **A song is read with its first `MAX_TAGS` tags and `MAX_LANGUAGES` languages**; the file keeps the rest, and no edit
  drops them: `ChordProTags.addTag` scans the lines, and a language edit starts from `ChordProLanguages.declaredIn`,
  never from the parsed list.
- **A directive is added after the last of its kind, else into the header in `metadataOrder`**
  (`ChordProHeaderLayout`); adding a line never reorders the others, only Prettify reorders the header. A body
  `{key}`/`{tempo}`/`{time}` is a mid-song change, never the header's.
- **Delegated environments** (`abc`, `ly`, `svg`, `textblock`) are kept verbatim, with no chords, markup, or
  definitions: only an `{end_of_…}` (any, so a forgotten end is recovered) and a directive written with a colon are
  directives inside them. The
  one exception: a transposition writes each `abc` tune's own `%%transpose` (`AbcTranspositions`).
- **The model is immutable**, and the Compose compiler is told so (`gradle/compose-stability.conf`): never hand it a
  collection mutated afterwards. It says what a thing is, never how it looks. `ComposeStabilityListTest` fails until a
  new public class of `model/` or `scales/` is listed there, and on a listed name no class has.
- The caller supplies NFC normalization and tag folding; this module has none.
- **`text/Graphemes` is every module's answer to what one character is** (UAX #29 extended grapheme clusters, Kannada
  and Gurmukhi viramas joining conjuncts too) and how many columns it takes; never count a `Char` as either. A spacing
  vowel sign (Mc) takes a column, as `wcwidth` gives it, and so does Thai and Lao's am (Lo, kept in its consonant's
  cluster): chord rows typed over Indic lyrics in the page corpus land on their words counted so, more often than with
  it taking none or with one column a code point. The parser sets a chord written inside a cluster before it, so no
  chord of the model cuts a syllable.
- **`language/` is the one answer about languages and scripts** for every module: `LanguageCodes.current` (`iw` read as
  `he`), `isStrongRtl`, `isEuropeanAlphabet`, `BidiOrder`, and `writingDirectionOf`. `ChordProSong.textDirection` is a song's one direction:
  right to left where every language it declares is in `RightToLeftLanguages` (which the `add-language` skill's
  `language.py` reads), else by a vote of its lyrics' strong letters, a tie left to right.

## Model and parser

- `ChordProMetadata.displayTitle` is the one rule for naming a song.
- **`SectionType` has no `Tab` or `Grid`**: those environments switch the kind of line inside whatever section runs, so
  a solo of chords over tablature is one section. A *run* of tab or grid lines is the unit everywhere.
- **`abc`, `ly`, and `svg` lines are `ChordProLine.Verbatim`**; `textblock` is prose and stays `Lyrics`. Inside an
  explicit section a delegated environment is a run of its lines, as a tab is, and the section goes on after it;
  anywhere else it opens a section of its own, so the run is the section.
- **Recalls are capped** (`ChorusRecall`): past an allowance proportional to the song, a recall draws as its heading,
  since every later step expands each recall and a tiny file could otherwise become millions of lines.
- **The parser is total: it never throws or rejects** — the file is the user's and half of it may be under the caret.
- **Credits** (`MetadataKind.isCredit`: artist, composer, album…) name one more with each line, shown joined by ", " and
  edited as one value. **Say-once fields**: the first readable line wins. **Key, tempo, time** come from the header; a
  body line counts only where the header has *no* line of that field, an empty one included, which is how a cleared
  value stays cleared.
- `{transpose}` before the first line transposes the whole song; later ones, and body `{tempo}`/`{time}` that differ
  from the one in force, are mid-song changes that cut the section. Recalled choruses leave them out.
- **A plain `{chord}`** is a `ChordDiagram` block where it stands, cutting its section as a picture does, and defines
  the shape only where no `{define}` does; a name in brackets (`{define: [Am] …}`) is renamed and kept in them.
- **A grid row opened by `|S` (or `|s`, without bar lines) is a strum pattern** (`GridStrums`): its strokes are never
  chords, whatever the notation; each stroke is a `GridStroke` (down, up, muted), what it is rather than how it is drawn;
  the song view draws the arrows and reads the words. A grid's bars, as written and as heard, are `grid/`'s.
- **An environment's start and a `{chorus}` recall read their attributes as ChordPro's `parse_kv` does**
  (`ChordProKeyValues`: quoted or not, `label=Intro` too, a stray word a keyword); a section's or tab's label is refused
  beside any other attribute but `cc` and `name`, as ChordPro refuses it. Writers still write quoted attributes.
- **A grid's start line is read as ChordPro's `Song.pm` reads it** (`GridShapes`, for every reader: parser, summary,
  text rewrites, highlighting, importers): a bare value starting with a shape (`4`, `2 Chorus`, `1+4x2+4 Intro`,
  `3+Intro`) is that shape and the rest its label, any other bare value (`2nd chorus`, `4X2`) the label whole;
  `shape="…"` is read the same way, `label` coming first. A side the shape gives a margin is a label whatever it holds,
  never drawn, played, or transposed as a bar; a side it gives none, and a grid with no shape, keep `parseGridTokens`'
  reading of a row without outer bar lines. A writer writes a label `GridShapes.isPlainLabel` refuses as `label="…"`.
- **A backing style** (`backing/`) is `x_` directives alone, never an environment: nothing of it is drawn or rewritten.
- **Markup** (`ChordProMarkup`): `<b>`, `<i>`, `<u>`, `<s>`, `<sup>`, `<sub>`, and a `<span>`'s colour (and their HTML
  and Pango spellings) in a lyrics line move into `Lyrics.formatting`; the other inline tags are dropped from the text,
  the file keeping them; tags are read inside one line only, and any other angle bracket (`<intro>`) is lyrics. A chord
  renamed inside markup keeps the tags around it. A comment keeps its markup in its text, since its chords are rewritten
  there after parsing: whoever draws it calls `ChordProMarkup.strip`.
- **`{chordcolour}`** (`ChordProColors`: `#RRGGBB`, `#RGB`, or a CSS name) colours every real chord after it, across
  sections, until the next one; an empty or unreadable value, and `foreground`, give back the reader's colour. It is the
  one look the model carries (`Lyrics.Chord.color`), since the file asks for it; annotations and marks never take it.
  `{textcolour}` is read the same way into `Lyrics.color`, for the words of every lyrics line after it (never a comment,
  tab, grid, text block, or delegated line).
- **A chord row's repeat counts, bar lines, and beat dots are marks** (`ChordProRowMarks`), written back as their bare
  text; a sung line, and a line of a mark alone, keep them as lyrics. A word is never one: `twice` is written
  `[*twice]`.
- **A star after a chord name over a tab marks a second shape** (`G/B*`, `ChordProChordNames.withoutShapeMark`): the row
  reads, transposes, renames, and lists the name before it, the star staying after it. `isChordName` itself stays false
  for it, and a leading star is an annotation (`[*text]`).
- **`{image}`** is a block where it stands, cutting a section as a break does; a song may be a header and a picture
  alone. Every attribute is kept in `Image.attributes`, only size, scale, alignment, and title are read; any anchor is
  read as `float`. An `id` with a `src` and nothing else only defines an asset, as ChordPro says; one with more also
  draws. **The files a song names are read generously** (`ChordProImages.referencedSources`, and the same set in
  `ChordProSummary.imageSources`, read in the summary's one walk): definitions, selectors, delegated environments, and
  `#` lines count, since the set decides which library pictures are kept, exported, and guarded from a sync deletion.
- **Attachments** (`{meta: attachment <library file> <name>}`) are read the same generous way
  (`ChordProAttachments.referencedSources`, `ChordProSummary.attachmentSources`); a source is a bare file name, never an
  address or a path. **`libraryFilesNamedBy`** (and `ChordProSummary.librarySources`) is the one set of files a song
  keeps: every caller deciding what to keep, export, or guard asks it, never the pictures alone.
- `ChordProSplitter` splits at `{new_song}` outside delegated environments. `comparable` (what an import compares
  against the file on disk) also folds line endings, notation, and directive spellings, which Prettify must not do.
  Both drop a BOM anywhere, or a `{title}` behind it would read as lyrics.

## Tests

`ChordProSerializer` lives only in `commonTest`: the round-trip oracle `parse(serialize(parse(x))) == parse(x)` every
model change is held to (the app never writes a model back).
