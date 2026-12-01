<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Set a chord into the lyric under it without splitting a letter from its accent, a surrogate pair, or a markup tag

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all
**Challenged:** amended — tabs and emoji dropped from the finding (the editor's field draws a tab about one column wide
on every platform and an emoji about two, which is what the UTF-16 count already gives, so stops of eight and "an emoji
is one column" would move chords away from where the user sees them); no `:libs:chordsheet` change and no public
`ChordProColumns`; the placement test is unchanged; the word-start rule now runs before the inside-a-tag rule (the
plan's order put a chord over `<b>I</b>` after the `I`, against commit 44d6d4309); character references (`&amp;`) are
atomic like tags; a chord is never inserted between a surrogate pair's halves.
**Files:** `libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/edit/ChordProChordLinesAbove.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/edit/ChordProLyricColumns.kt` (new, `internal`),
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/edit/ChordProChordLinesAboveTest.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/edit/CLAUDE.md`

## Problem

`ChordProChordLinesAbove` (the editor's "chords above the lyrics" card and Prettify, `SongRenderer.prettifyText`) sets
each chord of a spaced-out row into the lyric under it by its column, and every column is a UTF-16 index of the lyric:

```kotlin
val placed = ChordProDirectives.brackets(chords).map { bracket -> column(lyric, bracket.range.first + 1) to "[${bracket.content}]" }
...
if (column >= lyric.trimEnd().length) { result.insert(lyric.trimEnd().length, " $chord") } else { result.insert(column, chord) }
```

```kotlin
private fun column(lyric: String, nameColumn: Int): Int {
    val previous = nameColumn - 1
    val isWordStart = previous < lyric.length && !lyric[previous].isWhitespace() && (previous == 0 || lyric[previous - 1].isWhitespace())
    return if (isWordStart) previous else nameColumn
}
```

The owner's rule is that a column is what the eye lines up in the editor's field (`ChordProTextField`: a monospace
`BasicTextField`, JetBrains Mono, cell 0.6 em). Measured against how that field draws:

- **A tab** is drawn as one space on every Skia platform (skiko's `ParagraphStyle.replaceTabCharacters` KDoc: "All the
  platforms except web do not render tab characters … but put a space instead", the web told to do the same) and at
  Android's 20 px stops, under one cell. One column, which is today's count: **not a defect**, nothing changes for tabs
  (`\t[C]\t\t[G]` over `There is a house…` stays `Th[C]ere [G]is a house…`, and `[Am]\t[F]`, drawn as `[Am] [F]`, stays
  an instrumental bar). The paste converter's stops of eight (`ChordSheetColumns`, `ChordSheetPlainText`) are for text
  laid out by a plain-text editor elsewhere, and stay as they are.
- **An emoji** is drawn by a colour emoji font about two cells wide (Apple Color Emoji advance 1.0 em = 1.67 cells,
  Noto Color Emoji about 1.25 em), so the two UTF-16 units it takes are the right count (`I 😀 love[G] the sun[C] today`
  is what the eye sees, unchanged). The defect is only that a chord can be **inserted between its two halves**, leaving
  lone surrogates in the field and U+FFFD in the saved file: `  [G]` over `ab😀c` gives `ab\uD83D[G]\uDE00c` today.
- **A combining mark** (NFD accents, Hebrew niqqud) is drawn with no advance: a decomposed letter is shaped as one
  grapheme (the bundled JetBrains Mono lacks U+0301, so the whole grapheme falls back together), and Noto Sans Hebrew's
  niqqud (U+05B8, U+05B9, U+05C1) have advance 0. Counting each as a column is the defect, and it can separate a mark
  from its letter: `   [Am]      [Dm]     [E]` over NFD `Árvíztűrő tükörfúrógép` gives `Árv[Am]íztűrő [Dm]tükörfu[E]́rógép`
  (`[E]` between `u` and its acute) where NFC gives `Árví[Am]ztűrő tükö[Dm]rfúrógép [E]`.
- **A markup tag** (`ChordProMarkup.tagAt`: `<b>`, `</b>`, `<span …>`, …) is drawn raw in the field, each character a
  cell, so counting its characters is right; the defect is a chord **inserted inside it**, breaking the tag into lyrics:
  `         [G]` over `<b>Hello</b> world` gives `<b>Hello</[G]b> world`, and `   [G]   [C]` gives
  `<b>H[G]ello</[C]b> world`. A character reference (`&amp;`, `MarkupSymbols.entityAt`) can be split the same way.
  Any other angle bracket (`<intro>`) is lyrics and is counted as such.

The result is written into the field (one undo step), and Save writes it.

## Fix

A new `internal object ChordProLyricColumns` in `chordpro/edit/ChordProLyricColumns.kt` (internal, so no `explicitApi`
surface; `:libs:chordsheet` is not touched) cuts a lyric into **atoms**, each with its UTF-16 range and its columns,
walking from the start:

- at a `<` where `ChordProMarkup.tagAt(line, index)` is non-null: the tag, one column per character, marked opening
  (not closing, not self-closing) or not;
- at a `&` where `MarkupSymbols.entityAt(line, index)` is non-null: the reference, one column per character;
- a high surrogate followed by a low one: the pair, two columns;
- any other character, together with the `Char.category` `NON_SPACING_MARK` / `ENCLOSING_MARK` characters directly
  after it, unless it is whitespace (the rule of `ChordSheetColumns.isMark`; a mark after a space keeps a column of its
  own): one column. A tab is one column like any other character.

Only an atom's start is an insertion point, so nothing is ever split. The chord row needs no model: it is brackets of
chord names and whitespace only (`isPlacedChordLine`), so its indexes are its columns, as today.

**Placement** in `mergedLine` (the lyric still `trimEnd()`ed first), replacing `column(lyric, nameColumn)` and the
`>= lyric.trimEnd().length` test, for a bracket at column `b` whose name starts at `b + 1`:

1. **A word's first letter under the bracket.** Where a text atom (a character or a reference, not a tag) starts at
   column `b`, is not whitespace, and the text atom before it, tags not counted, is whitespace or there is none, the
   chord goes before that word (as today, a word of one letter included: `[G]I love`, `Yo [Am]y a mi amor`).
2. **Otherwise the atom the name starts over**: the chord goes before the atom whose columns hold `b + 1` (a tag or a
   reference whole, an emoji whole, a letter with its marks).
3. **Past the lyric's last column**: after the lyric, a space apart, as today.

In 1 and 2, opening tags standing directly before the chosen atom (`<b>`, `<b><i>`) are stepped over to the left, so
the chord stands before the formatting that opens the word rather than inside it; a closing tag is never stepped over.
Insertions are still made from the last chord to the first, so earlier indexes stay valid.

`hasChordLinesAbove` and `isPlacedChordLine` do not change, so the per-keystroke check (commit 00cb234c9's cheapest-first
order) costs exactly what it does today; the atoms are built only in `merged`, once per lyric line under a placed row.
The output's chord row is gone, so `merged` of its own output is null (idempotent, as today).

Expected results (all produced by a throwaway implementation of exactly these rules):

| Chord row / lyric | Today | With the fix |
|---|---|---|
| `   [Am]      [Dm]     [E]` / NFD `Árvíztűrő tükörfúrógép` | `Árv[Am]íztűrő [Dm]tükörfu[E]́rógép` | `Árví[Am]ztűrő tükö[Dm]rfúrógép [E]` (identical to NFC's, in NFD) |
| `  [Am]   [E]` / pointed `שָׁלוֹם עֲלֵיכֶם` | `שָׁ[Am]לוֹם עֲ[E]לֵיכֶם` | `שָׁלוֹ[Am]ם עֲלֵיכֶם [E]` |
| `  [G]` / `ab😀c` | `ab\uD83D[G]\uDE00c` (split pair) | `ab[G]😀c` |
| `   [G]` / `ab😀c` | `ab😀[G]c` | `ab😀[G]c` (unchanged) |
| `        [G]     [C]` / `I 😀 love the sun today` | `I 😀 love[G] the sun[C] today` | unchanged |
| `         [G]` / `<b>Hello</b> world` | `<b>Hello</[G]b> world` | `<b>Hello[G]</b> world` |
| `   [G]   [C]` / `<b>Hello</b> world` | `<b>H[G]ello</[C]b> world` | `[G]<b>Hello[C]</b> world` |
| `   [G]` / `<b>I</b> love` | `<b>I[G]</b> love` | `[G]<b>I</b> love` |
| `     [G]` / `Tom &amp; Jerry` | `Tom &a[G]mp; Jerry` | `Tom [G]&amp; Jerry` |
| `[G]  [C]` / `<b>Hello</b> world` | `[G]<b>Hel[C]lo</b> world` | unchanged |
| `  [D]                   [A]` / `I <span weight="bold">walk</span> the line` | `I [D]<span weight="bold">wal[A]k</span> the line` | unchanged |
| `   [G]  [C]` / `<intro> one` | `<int[G]ro> [C]one` | unchanged (`<intro>` is lyrics) |
| `\t[C]\t\t[G]` / `There is a house in New Orleans` | `Th[C]ere [G]is a house in New Orleans` | unchanged |

Every existing `ChordProChordLinesAboveTest` case (plain ASCII and spaces, the one-letter-word test included) keeps
passing unchanged.

**Out of scope:** right-to-left lyrics (the field draws such a line from the right, so its columns never line up with
a left-to-right chord row; the only change to a Hebrew line is that a niqqud stops counting as a column); East Asian
wide characters; emoji ZWJ sequences and skin-tone modifiers (a chord may still land between two emoji of one
sequence, as today); a mark after a tag.

**Documentation.** Update the class KDoc of `ChordProChordLinesAbove` and `chordpro/edit/CLAUDE.md`'s bullet:

> `ChordProChordLinesAbove` sets a line of bracketed chords into the lyric under it only where its spacing places them
> (indented, or two chords two spaces apart): an unindented `[Am] [G]` is an instrumental bar. A chord goes before the
> character its name starts over, or before the word whose first letter its bracket stands over.

Add: "Columns are the field's: a tab is one, an emoji two, a combining mark none. A chord is never inserted inside a
markup tag, a character reference, a surrogate pair, or between a letter and its marks (`ChordProLyricColumns`); one
before a word goes before the tags that open it."

## Tests

In `ChordProChordLinesAboveTest`, one test per changed row of the table, asserting `ChordProChordLinesAbove.merged` of
`"<chord row>\n<lyric>"` equals the expected text exactly. Write the NFD lyric and the surrogates with escapes
(`"Árvíztűrő tükörfúrógép"`, `"ab😀c"`) so the source
file's own normalization cannot hide the case. Pin the unchanged tab and emoji rows too
(`a tab is one column as the field draws it`, `an emoji takes two columns and is never split`), and
`assertFalse(ChordProChordLinesAbove.hasChordLinesAbove("[Am]\t[F]\nThere is a house in New Orleans"))`. Name the rest
by behaviour (`a combining accent stays with its letter`, `a chord never lands inside a markup tag`, `a chord over a
one-letter word in bold goes before its tag`, …). Run `./gradlew :libs:chordpro:desktopTest`.
