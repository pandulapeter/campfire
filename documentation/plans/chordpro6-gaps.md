<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: the ChordPro 6 gaps

**Status:** not started. Written against the code on 2026-12-02 (36a8a4f67), after a review of the
[ChordPro 6 release notes](https://www.chordpro.org/chordpro/chordpro6-relnotes/), the reference program's 6.x
changelog (up to 6.101), and the directive pages they link to. `chordpro/` is
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/`.

Most of ChordPro 6 is already read: annotations, Pango-style `<b>`, `<i>`, and `<u>` markup, `<sym>`, `{image}` with
assets, the delegated environments (`abc` drawn; `ly`, `svg`, and `textblock` kept), standard metadata through `{meta}`,
mid-song `{key}`/`{tempo}`/`{time}`, selectors and their `!` negation, `{define}` with `keys`, `copy`, `copyall`,
`display`, `diagram`, and `fingers`, verse, bridge, and custom sections with labels, grids with voltas, `~`, and `%`,
literal tabs, `{highlight}`, `{chordcolour}`/`{textcolour}`, `mi`, and `{transpose}` with an `s`, `f`, or `k` suffix.
These steps close what is left that a real file would show. Each step is one commit (or a short run), landable alone,
in this order.

## Decisions

- **Read, never rewrite.** Every step changes how a file is read and drawn; none migrates or reformats a user's file.
  An edit keeps every other byte, as `chordpro/CLAUDE.md` says.
- **Only what a song shows.** The reference program's PDF and songbook features stay out (see the end), as do
  directives whose only meaning is a font or a page.
- **Several credits are one credit, joined.** Where a song names two composers, every place that shows one shows both,
  joined by ", " in file order; nothing grows a list UI.

## Steps

### 1. Recognise every directive the spec defines

`syntax/ChordProDirectives.knownNames` lacks `sortartist` (6.080), `labelfont`, `labelsize`, `labelcolour` (6.070),
`footerfont`, `footersize`, `footercolour`, `tocfont`, `tocsize`, `toccolour`, and the chorus look of the legacy chorus
properties page (`chorusfont`, `chorussize`, `choruscolour`, checked against
[directives-props_chorus_legacy](https://www.chordpro.org/chordpro/directives-props_chorus_legacy/) before adding).
Written with a colon they are already dropped; written with whitespace alone (`{footersize 10}`) they show as lyrics.
Add them, with a parser test per spelling. Smallest step; do it first.

### 2. Repeatable credits

The spec lets `artist`, `composer`, `lyricist`, `arranger`, and `album` appear more than once
([directives-meta](https://www.chordpro.org/chordpro/directives-meta/)); Campfire keeps the first.

- `syntax/MetadataKind`: `isRepeatable = true` for those five. `ChordProMetadata` keeps them as lists (the single-value
  getters stay, as the joined text, so callers that only show them do not change).
- The header editor (`edit/ChordProMetadataFields`, `presentation/state/…/songInfo/SongMetadataFields.kt`): a field
  shows the joined value; saving a value with the same names writes nothing, and saving a different one replaces the
  first line and removes the others. Splitting a typed "A, B" back into two lines is out: a name may hold a comma.
- The lookup sheet (`feature-lookup`) fills the joined value as today.
- **File names**: `normalizedName` takes the first artist, so a two-artist song's name does not change when a second
  one is added. Pin it with a test.
- Search matches every artist; the songs list by artist files a song under its first artist.

### 3. Arranger, copyright, sort title, and sort artist

`{arranger}`, `{copyright}`, and `{sorttitle}` are known but never stored; `{sortartist}` is step 1's.

- `MetadataKind`: `ARRANGER` (repeatable, step 2), `COPYRIGHT`, `SORTTITLE`, and `SORTARTIST` (repeatable, paired with
  the artists by position as the spec says), all `isStandardMeta`, in `metadataOrder` after their display field.
- `ChordProSummary` carries `sortTitle` and `sortArtist`; `Song` gains them through its mapper. Check whether the
  summary or `Song` is persisted anywhere (a cache file) before adding fields: if so, the stored formats rule applies.
- `domain/implementation/library/SongSorting.kt`: `SortableSong` sorts by `sortTitle ?: title` and
  `sortArtist ?: artist`, the header still showing the artist as written ("The Beatles" filed under B, shown whole).
- About the song shows Arranger and Copyright beside Composer and Lyricist; the editor's header fields gain them where
  the others are. New strings in every language.

### 4. `{chord}` draws its diagram where it stands

[directives-chord](https://www.chordpro.org/chordpro/directives-chord/): `{chord: Am}`, `{chord: [Am]}`, or a full
definition shows a chord diagram at that line. Campfire reads it only as a definition
(`voicings/ChordProDefinitions.DEFINITION_DIRECTIVES`). Add a `ChordProBlock.ChordDiagram(name)` that the song view
draws with the existing chord card (the one the dock and the chords sheet use, reused, not rebuilt), in the PDF too,
following the player's instrument, the transposition, and the notation. A `{chord}` with a definition still defines it.
Add a tap breadcrumb as the other cards have.

### 5. Transposable definitions

6.100: a `{define}` or `{chord}` whose name is in brackets (`{define: [Am] base-fret 1 frets x 0 2 2 1 0}`) moves with
the transposition; one without brackets is a fixed shape for that exact name. Today the bracket form is not read at
all. Read the bracketed name as the chord's name, let `ChordProDefinitions.transposed` move its shape as it does for
the transposed library's own, and keep the unbracketed form as today. The spec forbids diagram attributes beside a
bracketed name; read them anyway (the parser is total).

### 6. Strum rows in grids

6.080 ([directives-env_grid#strums](https://www.chordpro.org/chordpro/directives-env_grid/#strums)): a grid row whose
first bar is `|S` (or `|s`, without bar lines) is a strum pattern of `up`/`u`, `dn`/`d`, their `+` (accent), `a`
(arpeggio), `x` (muted), and `s` (staccato) forms, `x` alone, and `~` for several in one cell. Today `|S` becomes margin
text and `dn~up` a chord cell.

- `syntax/ChordProTokens.parseGridTokens`: a `GridToken.Strum` for a strum row's cells, never a chord (so never
  transposed, renamed, or listed).
- Draw each as the arrow `<sym>` already maps to (`syntax/MarkupSymbols.kt`), in the grid's columns, on screen and in
  the PDF; the `|s` form without its bars.
- Test that a strum row next to a chord row keeps both rows' columns, and that `d` in a German-notation song is never
  read as a chord there.

### 7. Line continuation

6.010: a line ending in `\` is joined to the next. Join it in `syntax/ChordProLineScanner` (and the two walks
`chordpro/CLAUDE.md` names as keeping their own) for lyrics and directive lines, never inside a delegated environment
or a tab, where a backslash is the content's own (ABC already joins its own lines, `abc/AbcBars.kt`). Offsets the
editor maps through (`syntax/ChordProOffsetMapping.kt`) must keep pointing at the right source line. A `\\` at the end
is a literal backslash, not a continuation; check the reference program's behaviour before settling it.

### 8. More markup drawn

`syntax/ChordProMarkup` drops every tag but `<b>`, `<i>`, and `<u>`. Draw the ones a chart actually writes:
`<s>`/`<strike>`/`<del>` and `strikethrough="true"`, `<span foreground="…">` (through `ChordProColors`, so the same
names and forms as `{textcolour}`), and `<sup>`/`<sub>`. `<big>`, `<small>`, and `<tt>` stay dropped: they fight the
song's own text size and font. `Lyrics.formatting` gains the new styles; the PDF draws them too.

## Left out, on purpose

- Bookmarks, `<strut>`, `href`, `{ns toc=no}`, `page.class`/`page.side`, `chordpro.version`, `{meta: bookmark}`, and
  `##include`: they serve the reference program's PDF and songbook.
- Fonts, sizes, and colours other than `{chordcolour}`/`{textcolour}`: the app sets its own type (step 1 only stops
  them showing as lyrics).
- Forcing a key to its common spelling (D♯ → E♭): the app's own spelling preferences decide that.
- `\u` and `\u{…}` escapes: rare in real files; revisit if an import ever shows one.
- Drawing `ly` (needs LilyPond, an external program) and `svg` blocks (no shared SVG renderer across the four
  platforms); both stay kept as text.
- `{diagrams}` and the deprecated `{grid}`/`{no_grid}`: the dock's switches decide what diagrams show.
