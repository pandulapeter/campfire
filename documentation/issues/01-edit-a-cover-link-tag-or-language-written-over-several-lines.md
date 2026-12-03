<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Edit a cover, link, tag, language, or header field written over several lines as the parser reads it

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all
**Files:**
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/edit/ChordProCoverArt.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/edit/ChordProLinks.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/edit/ChordProTags.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/edit/ChordProLanguages.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/edit/ChordProMetadataFields.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/edit/ChordProHeader.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/syntax/ChordProHeaderLayout.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/syntax/ChordProContinuations.kt` (`opensDirective`
made `internal`; its object KDoc corrected),
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/edit/ChordProCoverArtTest.kt`,
`.../edit/ChordProLinksTest.kt`, `.../edit/ChordProTagsTest.kt`, `.../edit/ChordProLanguagesTest.kt`,
`.../edit/ChordProMetadataFieldsTest.kt`, `.../edit/ChordProHeaderTest.kt`, `.../edit/ChordProHighlighterTest.kt`
(same test folder),
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/edit/CLAUDE.md` (one line),
`libs/chordpro/CLAUDE.md` (the continuation sentence, lines 19–20; plan 09 edits the strum-row bullet of the same file
later in the lane)
**Challenged:** amended — named the highlighter as a caller of `bodyStartIndex` (and a test for it); `write` only
selects in place where the value sits on one written line, joining only on a real edit; `removeTag` returns the text
when nothing is dropped; the two docs that say editors see continued lines as written are corrected; which part to
drop first if a test resists.

## Problem

Since 4e749eb81 the parser reads a line ending in a backslash together with the next one
(`ChordProLineScanner.read`, `ChordProContinuations`), so

```
{meta: cover https://example.com/very/long\
   path.jpg}
```

is a cover the song shows. The editors that rewrite whole lines were taught the same only in three places, each through

```kotlin
ChordProContinuations.withDirectivesJoined(ChordProLines.splitLines(text)) { <is this directive mine> }
```

(`ChordProMetadataFields.set`, `ChordProImages.linesOf`, `ChordProAttachments`). Every other line editor of a
directive the parser now joins walks plain `ChordProLines.splitLines(text)`, where neither written line matches a
directive (`ChordProDirectives.matchDirective(line.trim())` needs the closing brace on the same line):

- `ChordProCoverArt.set`: removing a continued cover finds no cover line and returns the text unchanged (the cover
  cannot be taken off from the app); picking another one writes a second `{meta: cover …}` into the header, and the
  parser keeps showing the first (`the first usable cover wins`).
- `ChordProLinks.removeLink` cannot drop a continued link; `setLinks` keeps the continued line and, where the link is
  still wanted, writes it a second time (`missing`); `addLink` is guarded by `parseMetadata`, so it only inserts at a
  wrong place (below).
- `ChordProTags.addTag` checks `lines.any { line -> line.tag()… }`, so a continued `{tag: …}` gets a duplicate;
  `removeTag` cannot drop it.
- `ChordProLanguages.setLanguages` neither drops nor counts a continued language (a duplicate is added where it is
  still wanted), and `declaredIn` (read by `SongMetadataEditing`, `SelectionEditing`) does not report it, unlike the
  parser.
- `ChordProMetadataFields.declare` (`lines.none { it.kind() == field.directiveName }`) adds a second `{key: }` beside a
  continued `{key}`; `mapTempoChanges` passes over a continued body `{tempo}`.

Two more places see a continued directive of *another* kind as the end of the header, because the line does not
match:

- `ChordProHeaderLayout.metadataInsertionIndex`, `headerEndIndex`, and `bodyStartIndex` loop over raw lines and
  `break` (or report the body's start) at the first unmatched one. A song opening with a continued `{title: …\` therefore
  has, for the editors, no header at all: a new tag, link, or language goes above the title, `bodyStartIndex` is 0, so
  `ChordProHeader.insertChangeable` finds no header `{key}` and inserts a second one at the top, and
  `ChordProMetadataFields.set` treats the header `{key}` as a body change (it happens to rewrite it through its body
  fallback, but `isKeptEmpty` is then decided wrongly).
- `ChordProHeader.write` (the editor toolbar's button for a once-only directive such as Title) looks for the existing
  line with `lines.indexOfFirst { … matchDirective(line.trim()) … }`, finds none for a continued `{title}`, and inserts a
  second `{title: }`, a contradiction, instead of selecting the existing value.

"Update file name" and the header naming are not affected: they read the title from the parser
(`ChordProParser.parseMetadata`), which joins.

## Fix

1. **Each line editor joins its own kind**, exactly as `ChordProImages.linesOf` does, so a continued directive of that
   kind becomes one line the editor matches, and is rewritten (or dropped) as one line. Replace the
   `ChordProLines.splitLines(text)` of:
   - `ChordProCoverArt.set`: predicate `ChordProMetaItems::isCoverMeta`;
   - `ChordProLinks.addLink`, `removeLink`, `setLinks`: predicate `ChordProMetaItems::isLinkMeta` (usable or not, as
     `isCoverMeta` is for the cover; `ChordProMetaItems.link` returns null for an unusable address);
   - `ChordProTags.addTag`, `removeTag`: `{ ChordProMetaItems.tag(it) != null }`;
   - `ChordProLanguages.setLanguages` and `declaredIn`: `{ ChordProMetaItems.language(it) != null }`;
   - `ChordProMetadataFields.declare`: `{ ChordProHeaderLayout.metadataKind(it) in values.keys.map { f -> f.directiveName } }`;
     `mapTempoChanges`: `{ ChordProHeaderLayout.metadataKind(it) == Field.TEMPO.directiveName }`.

   `withDirectivesJoined` returns the very same list where nothing is joined, and a joined list is compared against
   itself, so the "a text that already says exactly that returns unchanged" contracts (`kept == lines` →
   `text`) still hold: when the edit changes nothing, `kept` equals the joined `lines`, and the original `text` is
   returned with its continuation intact. Only when something changes is the text rebuilt from the joined lines, so a
   continued directive of the edited kind comes out on one line, as it already does for images, attachments, and the
   metadata fields. Note it in `edit/CLAUDE.md`: "An editor that rewrites a kind of directive joins that kind's
   continued lines first (`ChordProContinuations.withDirectivesJoined`), so it is one line, and written as one once
   anything changes." This is the accepted rewrite: only the edited kind is joined, and only when that edit changes
   the text; a continued directive of any other kind keeps its lines (part 2 reads those without rewriting them).

   Correct the two places that still say editors never join: the `ChordProContinuations` object KDoc ("Only reading
   joins: … a text edit sees them as they are written") and `libs/chordpro/CLAUDE.md` lines 19–20 ("what edits its
   text `scan`s them as written"). Both become: reading joins; an edit sees the lines as written, except that an editor
   of one kind of directive joins that kind's continued lines (`withDirectivesJoined`) and the header layout reads a
   continued directive as one.

   `ChordProTags.removeTag` today always rebuilds through `joinLines`; make it return `text` where nothing was dropped
   (`lines.size == joined.size`), or removing a tag the song lacks would join its other continued tags for nothing.

2. **The header layout reads a continued directive as one** (`ChordProHeaderLayout.kt`, 137 lines). In
   `metadataInsertionIndex`, `headerEndIndex`, and `bodyStartIndex`, walk the lines with an index that, at a line
   `ChordProContinuations` would join (`line.endsWith('\\') && line.trimStart().startsWith('{')`, the private
   `opensDirective`; make it `internal` there), judges `ChordProContinuations.joined(lines.subList(index, index + count))`
   with `count = ChordProContinuations.lineCountAt(lines, index)` and moves past all `count` lines; an index the
   functions return after such a directive is the one past its last written line (`index + count`), never inside it.
   The `indexOfLast` at the top of `metadataInsertionIndex` must likewise return past the last written line of the
   matched directive. Recommended over joining every metadata directive in each editor, which would also rewrite
   unrelated continued lines onto one whenever anything else changes.

   For a file without continuations the walk is the one today, line by line (`count` is 1 everywhere, since only a line
   that ends in a backslash and opens a brace is joined), so every insertion index is unchanged; the existing
   `ChordProSyntaxTest` / editor tests pin that. The callers are the editors above, `ChordProHeader`, and
   **`ChordProHighlighter.highlight`**, which reads `bodyStartIndex` for which side of the body a line is on: a
   continued directive opening the song then highlights as header (a `{key}` after a continued `{title}` is the
   header's one key, not a body change), as the parser reads it. Its incremental path compares that side per line and
   finds the body's start anew on every call, so it needs no change; add the test below.

3. **`ChordProHeader.write` finds a continued line.** Look for the first line of kind `name` among the lines as read
   (`ChordProLineScanner.read(text)` gives each joined line at the index of its first written line, with
   `writtenLines`). Where the match is written over one line, nothing changes (`valueOfLine`). Where it is written over
   several and the button only selects (no [value], and the directive has a value), and that value lies wholly on one
   written line, select it there and edit nothing, as `valueOfLine` leaves the text and the undo history alone. Only
   otherwise (a value to write, an empty directive, or a value the break runs through), return an `Insertion` that
   replaces the whole written span (from the start of its first line to the end of
   its last, without the final line break) with the joined line, and selects the value inside it: `offset = lineStart`,
   `text = <joined line, its value replaced by [value] where there is one>`, `replacedLength = <span length>`,
   `caretOffset`/`selectionEnd` around the value in the joined text (an empty value: `prefix + value + suffix`, as
   `valueOfLine` does). `insertChangeable` already benefits from part 2 for the header/body decision; its own
   `headerIndex` lookup gets the same treatment as `write`. Keep both under the 120-line function limit by putting the
   continued case in a private function (`valueOfContinuedLine`); the file is 225 lines. The editor applies the result
   as it does today (`EditorInsertionWrites.insertIntoHeader`: `replace(offset, offset + replacedLength, text)` then the
   selection), so offsets in the joined text are offsets of the field after the replacement; nothing there changes.

**If a test resists**, the parts are independent: part 1 is the fix the problem is mostly about and must land; drop
part 3 first (the toolbar on a continued once-only directive, the rarest case and the most offset arithmetic), then
part 2, and leave a line in the commit's plan follow-up rather than parking a test.

## Tests

In `libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/edit/`, each with a text holding a
directive written over two lines (`…\` then an indented rest):

- `ChordProCoverArtTest`: `a cover written over several lines is removed`, `a cover written over several lines is
  replaced rather than written again` (one cover line in the result, the new address parsed), and `setting the cover a
  line written over several lines already names returns the text unchanged` (`assertSame`).
- `ChordProLinksTest`: `a link written over several lines is removed`, `a link written over several lines is not
  written again by setLinks`.
- `ChordProTagsTest`: `a tag written over several lines is not added again`, `a tag written over several lines is
  removed`, `a tag goes after a title written over several lines` (part 2).
- `ChordProLanguagesTest`: `a language written over several lines is declared`, `a language written over several
  lines is dropped`, `setting the languages a continued line already declares returns the text unchanged`.
- `ChordProMetadataFieldsTest`: `declare leaves a key written over several lines alone`, `a tempo change written over
  several lines is mapped`, `the key after a title written over several lines is the header's` (clearing it while the
  body changes it keeps the empty header line).
- `ChordProHeaderTest`: `the title button selects a title written over several lines in place` (`{title:\` then
  `   A long title}`: `replacedLength` 0, the selection on "A long title", no second title), `the title button writes
  over a title written over several lines on one line` (with a value: one title line afterwards, the new value
  selected), `a key is inserted after a title written over several lines`.
- `ChordProHighlighterTest`: `a key after a title written over several lines is the header's` (the same tokens as
  `tokenize` of that text, the `{key}` not marked as a second or body key), and the existing typing-through test still
  passes.
