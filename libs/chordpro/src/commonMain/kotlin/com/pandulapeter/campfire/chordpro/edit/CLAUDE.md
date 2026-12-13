<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# chordpro/edit

- Tags, languages, cover, links, and attachments are directives: `{tag}` one per value; `{meta: language en}`,
  `{meta: cover URL}`, `{meta: link URL Optional name}`, `{meta: attachment FILE Optional name}`. **Language codes are normalized** to one primary subtag, two letters where one
  exists (a region or three-letter code would split a filter group); `und` and `zxx` mean no language. Values cannot
  inject braces or line breaks; what a value may be typed as and a link's or attachment's name is written as are
  `ChordProDirectiveValues`', which the form sheets ask too.
- An editor that rewrites a kind of directive joins that kind's continued lines first
  (`ChordProContinuations.withDirectivesJoined`), so it is one line, and written as one once anything changes.
- `ChordProMetadataFields.set` rewrites the line the parser reads, in its own spelling, **but never a body
  `{key}`/`{tempo}`/`{time}`**; a cleared header value the body still changes is kept as an empty line, so the song
  does not start in its first change.
- `ChordProImages` rewrites only the `src` value of each image directive its generous scan finds (a `#` line's too,
  so a commented-out picture follows a rename), quoting the new value only where it needs quotes. It reads a name as
  written, backslashes and all (`writtenSources`, what an import looks for); the kept set adds the escaped reading.
- `ChordProHeader.insert` puts a directive in the header, never at the caret (valid but invisible mid-verse);
  `ChordProHeader.write` selects (or fills) the existing line of a kind the song may hold only once instead.
- `ChordProPrettifier` formats raw text, never re-serializes a model, so unsupported directives survive. **No blank line
  is added around a tab or grid, or inside a legacy heading section or implicit paragraph** — it would split or close
  it. `define` is deliberately not in `metadataOrder`.
- `ChordProChordLinesAbove` sets a line of bracketed chords into the lyric under it only where its spacing places them
  (indented, or two chords two spaces apart): an unindented `[Am] [G]` is an instrumental bar. A chord goes before the
  character its name starts over, or before the word whose first letter its bracket stands over. Columns are the
  field's: a tab is one, a cluster its letters' (`Graphemes`: a mark none, a wide character or an emoji two). A chord is
  never inserted inside a markup tag, a character reference, or a cluster (`ChordProLyricColumns`); one before a word
  goes before the tags that open it.
- `ChordProLyricChords` edits a lyric line's chords where the line is written (the Visual pane): a chord is the line's
  n-th bracket holding something (a chord row's marks are none), a place an offset into the parsed text; a chord is set
  right after the last bracket already standing at that place (inside a tag or not), else before the cluster there,
  outside the tags opening it, so `bracketAddedAt` says which bracket it became.
- `ChordProLyricWords` types a lyric line's words where the line is written (the Visual pane): a range of the parsed
  text replaced, a line break typed splitting the line, a line joined to the one above. Each chord stays over its
  letters (`positionAfterEdit`, words typed where it stands going before it); a tag is taken out only with all it writes
  (a `<br>`'s space, a symbol). Words typed or added never change what kind of line it is (`ChordProTypedWords`):
  brackets are left out, a leading `#` or `{` and a trailing `\` are written as character references, and so is a `<`
  or a `&` only where the reader would start a tag or a reference there once the edit is made (one already in the line
  as itself too, a bare `&` before typed `amp;`), so "Rock & Roll" stays plain for programs that do not read markup.
  A join never moves chords by surprise: refused for a line of no words (it is removed instead) and across anything
  but a one-line lyric line; across a stanza gap it takes the blank line alone.
- Markup is read line by line in one walk, by the parser's rule (`ChordProMarkupLines`), which the editor's line
  directions share. `ChordProFormattingTags` takes a style off keeping every other byte: a span keeps its other
  attributes, and goes only once it has none.
- `ChordProCaret*` read and write a backing directive at a caret for the editor's Shortcuts: its parts (`Directives`, a
  line's written name kept), a part's value or an attribute selected, added, or taken off (`Writes`), a track's steps,
  tracks, and fills (`Tracks`: a new track goes after the block's last track line, so before its end line), a style line, the song's or the section's (after its start or over line),
  a sung-over line, the grid, and a meter (`Sections`), and a chord in brackets (`Chords`). New lines are written as the readers read them, never through a model.
- `ChordProTabBacking` writes a tab's `{x_campfire_tab: play="false"}` (left out of the song's order) as its first line and its style line after it,
  each only where it says something (an attribute a later version wrote kept), a tab named by the parser's count
  (`tabs/`'s `TabEnvironmentSpan`). A style renamed or removed reaches a tab's style line through `StyleLines` as any
  other. Tabs have no relabel path (`withBlockRenamed` takes lyric sections only), so nothing carries an
  `{x_campfire_over}` for one yet.

### `ChordProHighlighter`

Lives here so "what is a chord" is decided once. A directive the parser reads and drops is one `INVALID` token, decided
by the parser's own functions; an *empty* value is not invalid. A `{key}` is kept by the parser whatever it says, but
is marked where it does not start with a note (`ChordProChordRewriter.isKey`), and still counts as the song's one key.
A directive written for some players (`ChordProConditionals.conditionalBaseOf`) is highlighted as the one it is
written on, as they read it, but says no field once.
`highlight(text, previous)` reads from the first changed line until a line past the edit is the old one in the same
state and on the same side of the body's start, and must always equal `tokenize`: the tests type and delete through a
song.

Chords without brackets are `CHORD` too, each as its reader decides: a grid's cells, the names of a tab line the
transposition renames (`ChordProTabTransposer.chordWords`), and an `abc` tune's quoted chord symbols (`AbcBars.chordSymbols`;
a `%%begintext` block is skipped, so it is part of the state).

Grids and backing tracks are read in the kinds there are, so the editor's colours need nothing new (`GridLineHighlights`,
`BackingTrackHighlights`): what sounds (a chord, a stroke, a struck step) is `CHORD`; bar lines, repeat signs, voltas,
beats, `%`, `/`, `~`, a count the playback reads, rests, holds, and a track's `|` are `ANNOTATION`; a track's
instrument and colon are `DIRECTIVE_NAME`. A track is laid out by `BackingTrackLayout`, the reader's own walk.

A style's name is `STYLE_NAME` wherever a line names one (`StyleNameHighlights`: every `{x_campfire_style}` line,
and a style's start line's label), whether or not a style answers to it; a section's or a grid's name (`{x_campfire_over: Riff}`) never is.
An `{x_campfire_tab}` outside a tab says nothing, so it is `INVALID` there.

### `ChordProProblems`

What the backing and grid readers pass over or play otherwise than written, and what ChordPro rejects where Campfire
reads what was meant (an environment's start or a `{chorus}`: a stray word, a quote never closed, a grid's shape of no
cells), each a `ChordProProblem` (its kind and a range of the whole text), drawn over the tokens as the editor draws
ABC's; not tokens, since a problem may hang on lines far apart (a repeat left open, a meter against every track). One
walk, linear in the text, a text naming `{x_campfire_over}` or hiding a grid included (time-proportion tests pin both).
The readers stay total: this only says where they gave in, by their own functions (`BackingTrackLayout`, `BackingStyleLines`, `BackingStyle.resolution`, `parseGridTokens`,
`ChordProGridBars.kindOf`, the playback's count and no-chord rules). A volta and an inner repeat are no problem; a `:|`
with none open is none inside a volta's endings (`:|3`). A meter none of a style's tracks divides into is marked once,
at its `time`, instead of every bar. A track or fill line outside every style block (before a start line or after an
end line) is marked whole; a block left open is no problem, since it reads as it was meant.
Lines are read as written, so a line continued over several is not checked.

**Names** are checked one way wherever a line names something to play: one that finds nothing is marked at the name
(`UNKNOWN_GRID`, an `{x_campfire_over}`'s; `UNKNOWN_STYLE`, wherever `StyleNameHighlights` finds a reference), and a
second definition of a name is marked where it stands (`SHADOWED_STYLE` at the name, `SHADOWED_GRID` on the start
line), the first being the one played. A style is the text's own, defined anywhere in it, or one of the caller's
`knownStyles` (the built-in ids, which this module does not know). Grids may share a name, as a chart's sections do
(Duplicate keeps the label): a later one is marked only where a section is sung over that name, by a directive or by a
hidden grid's label. `none` (an over line's or a style line's), a directive naming nothing, and a section bound by no label are no
problem; a style's start line labelled `none` is (`RESERVED_STYLE_LABEL`).

**Tabs** (`TabProblems`, only where the caller gives a `TabPlayer`): an unreadable bar (`UNREADABLE_TAB_BAR`, its
columns on every staff line), a system no instrument's string count settles (`UNSETTLED_TAB_TUNING`, its first staff
line), and a repeat sign played plainly (`PLAIN_TAB_REPEAT`: a `|:` or `:|` unpaired in its system, a volta's number
over the staff). **Only a tab that plays speaks**: one its file styles, or one with a bar that plays notes; a tab that
would play nothing anyway is a picture and is never marked, so sketches and bar-less runs do not nag.

`ChordProHeardRanges` places what a backing plays on the text, for an editor to light: each grid bar keyed as the
playback names it (environment, line, bar; found as the grid writer finds bars) and each step of the named style's
tracks (`BackingTrackLayout`). Linear, a time-proportion test pinning it; a continued line has no range.

`ChordProAbcTunes` cuts the `abc` blocks into tunes as the song view does (at a blank line or a directive) and places a
renderer's line and column back on the text, on the token `AbcTokens.around` finds there.
