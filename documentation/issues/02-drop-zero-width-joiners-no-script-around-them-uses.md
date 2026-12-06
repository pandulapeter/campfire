<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Drop a zero-width joiner or non-joiner from an imported sheet where a European letter or a space stands before it

**Challenged:** amended — the plan's rule broke right-to-left PDF rows: `ChordSheetConverter.render` cleans a span whole
but hands `ChordSheetBidiAnchors` one character at a time, so a joiner the whole-span call drops beside a space or a
Latin letter was still counted by the lone call, the counts differed, the row lost its anchors (`isLost`), and its
chords came out in the wrong order (probed: `[Am]שלו[C]ם [G]wo‌rld` became `[G]שלום [C]wo[Am]rld`). The decision now
goes by the character before the joiner (and the one after only where there is none before), and both calls see the
same neighbours; Malayalam's old chillu spelling (virama, ZWJ, then a space) keeps its joiner, which the plan's rule
dropped wherever a span went on past the space.

**Kind:** bug (regression of this range)  ·  **Severity:** medium  ·  **Platforms:** all (plain text, web page, PDF, and
Word import)
**Files:**
`libs/chord-sheet/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/convert/ChordSheetText.kt`,
`libs/chord-sheet/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/convert/ChordSheetBidiAnchors.kt`,
`libs/chord-sheet/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/convert/ChordSheetConverter.kt`,
`libs/chord-sheet/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/convert/ChordSheetBidiAnchorsTest.kt`,
`libs/chord-sheet/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/convert/ChordSheetConverterTest.kt`,
`libs/chord-sheet/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/convert/ChordSheetClustersTest.kt`,
`libs/chord-sheet/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/convert/CLAUDE.md`

Lane I, after plan 01, whose `isEuropeanAlphabet` (`libs/chordpro/.../language/EuropeanAlphabets.kt`) this plan uses. If
plan 01 was dropped, add that function as plan 01's Fix step 1 describes, in this plan's commit.

## Problem

`729df6482` made `ChordSheetText.clean` keep U+200C (zero-width non-joiner) and U+200D (zero-width joiner) everywhere, for
the scripts that need them:

```kotlin
/**
 * [text] without the invisible characters a copy or an extraction leaves in it, its ligatures spelled out, and its
 * spaces plain. The joiners stay: a zero-width joiner holds an emoji sequence together and asks for an Indic half form,
 * and a non-joiner keeps a Persian word's letters apart, which taken out would change the word drawn.
 */
internal fun clean(text: String): String = buildString {
    for (c in text) when (c) {
        '­', '​', '⁠', '﻿', '\u007f', in '‪'..'‮', in '⁦'..'⁩' -> Unit
        …
```

Before, both were dropped like U+200B. Now a joiner a Latin text carries reaches the song, and worse, `Graphemes` joins it
to the letter before it, so a chord name followed by one is no longer a chord token and its row is no chord row. Verified
on the current code:

```kotlin
ChordSheetConverter.convert(ChordSheet.ofPlainText("Am‌   G‍\nHello my friend"), guessesTitle = false)
// "Am‌   G‍" and "Hello my friend", unchanged, the invisible characters written into the song
// without them: "[Am]Hello [G]my friend"
```

and a joiner inside a Latin word stays in the lyric (`Hello beau‌tiful world` keeps it). Word's "No-Width Optional
Break" is U+200C, and web pages and PDFs carry stray joiners too; the song then holds characters the user cannot see, which
break searching and the editor's word moves.

## Fix

**Recommended: keep a joiner only where the character before it is of a script that uses one**; with nothing before
it in the text `clean` is given, judge by the character after it; with neither, keep it. A joiner's meaning is about
what precedes it (an emoji or its variation selector or skin tone, a virama, an Arabic letter), and the character after
it is often a space where the joiner still matters (Malayalam `ന്‍ ` written the old way, a Persian non-joiner typed at a
word's end).

```kotlin
internal fun clean(text: String): String = buildString {
    for ((index, c) in text.withIndex()) appendCleaned(c, text.getOrNull(index - 1), text.getOrNull(index + 1))
}

/** [c] cleaned as [clean] cleans it between [before] and [after]: what a right-to-left span's characters are counted by. */
internal fun clean(c: Char, before: Char?, after: Char?): String = buildString { appendCleaned(c, before, after) }

private fun StringBuilder.appendCleaned(c: Char, before: Char?, after: Char?) {
    when (c) {
        '‌', '‍' -> if (keepsJoiner(before, after)) append(c)
        // … every other branch as today
    }
}

/** Whether a joiner between [before] and [after] shapes something: it follows a letter of a joining script, an emoji, or a mark, never a European letter or a space. */
private fun keepsJoiner(before: Char?, after: Char?): Boolean = before?.let(::joins) ?: after?.let(::joins) ?: true

private fun joins(c: Char) = !c.isWhitespace() && !isEuropeanAlphabet(c.code)
```

(The private helper must not be called `append`: inside `buildString` a four-argument `append(this, …)` resolved to
`StringBuilder`'s own overloads in the scratch build and wrote garbage.) A surrogate (an emoji's half) is ≥ U+D800, so an
emoji sequence keeps its joiners, and so does `⛹️‍♀️` (U+FE0F before it). Devanagari, Bengali, and Sinhala half forms
(`क्‍ष`, `র‍্য`, `ශ්‍ර`) and Persian (`می‌خواهم`) keep theirs.

**The right-to-left path sees the same neighbours.** `ChordSheetBidiAnchors.Builder.span`'s `keep: (Char) -> String`
becomes `keep: (character: Char, before: Char?, after: Char?) -> String`; it walks the span's characters as it does now
(`span.text`, or the pieces' texts in order, which are the span's text in reading order) and passes each one's
neighbours in that sequence; `ChordSheetConverter.render` passes `{ c, before, after -> clean(c, before, after) }`. Then
the per-character count equals `clean(span.text).length` whenever the pieces spell the span's text, as they do today;
`ChordSheetBidiAnchorsTest`'s `lookup` helper passes a three-argument lambda.

The other callers measure lengths with `clean` of the same span text they place by (`ChordRowEnds`,
`ChordSheetChordPlacement`'s replacements), so they stay consistent; read each once to confirm.
`ChordSheetChordPlacement`'s `clean(it).trimEnd() == text` check of a bidi line cleans the joined spans' text, where a
joiner opening a span now sees the previous span's last character; where that differs from the per-span answer the
check fails and the line keeps its padding as it would for any other mismatch (no wrong placement).

**A known limit:** a joiner that is a span of its own (a PDF reader's glyph span holding only `‌`) has no neighbours and
is kept. No probed PDF or Word file draws one; leave it.

**Rejected:** the plan's first rule (drop a joiner unless both neighbours are of a joining script): it drops a joiner
before a space that the language needs (Malayalam chillu), and it made the whole-span and per-character counts differ
in a right-to-left row (see the Challenged note). Also rejected: dropping joiners only inside chord tokens
(`ChordSheetChordWords`): a joiner inside a Latin lyric word would still reach the song.

**Verified in a scratch build** (the recommended rule and the three-argument `keep`, with `code >= 0x0590 && not General
Punctuation` standing for `!isEuropeanAlphabet`): `Am‌   G‍ / Hello my friend` → `[Am]Hello [G]my friend`;
`Auf‌lage hier` loses its joiner; the Persian line, `[C]क्‍ष त्र [G]ज्ञ`, Bengali, Sinhala, Malayalam, and the emoji
family and kiss lines are unchanged; the PDF row `שלום wo‌rld` keeps `[Am]שלו[C]ם [G]world`; a Hebrew row with `‌`
after its last letter keeps its order; of `:libs:chord-sheet`'s tests only `ChordSheetBidiAnchorsTest` (the old
one-argument lambda) and plan 09's pinned Thai assertion need their updates.

## Tests

In `ChordSheetClustersTest` (which already holds the emoji and Indic column tests), one test:

```kotlin
@Test
fun `a joiner after a Latin letter or a space is left out - one after a letter of a joining script stays`()
```

- `convert("Am‌   G‍\nHello my friend")` is `[Am]Hello [G]my friend` (with this file's `convert`, which uses
  `guessesTitle = false`);
- `convert("C        G\nHello beau‌tiful world")` contains no `‌`;
- `convert("C     G\nक्‍ष त्र ज्ञ")` is `[C]क्‍ष त्र [G]ज्ञ`;
- a Persian line with its non-joiner keeps it: `"می‌خواهم"` is in `convert("C        G\nمی‌خواهم تو را")`;
- the existing emoji assertions (`👨‍👩‍👧`) stay as they are and pin the emoji case.

In `ChordSheetConverterTest`, beside `a right-to-left row of a PDF takes each chord at the character it hangs from`, the
same row with a `‌` glyph (`span("‌", 58.0, 58.0)`) between `o` and `r` of `world`, in the span's text and its pieces:
it still gives `[Am]שלו[C]ם [G]world` (the plan's first rule gave `[G]שלום [C]wo[Am]rld`).

Run `./gradlew :libs:chord-sheet:desktopTest`, then `./gradlew desktopTest` before the commit.

## Docs

`convert/CLAUDE.md`, the "Columns are a monospace display's" bullet: "`clean` keeps the joiners (emoji sequences, half
forms, Persian)" becomes "`clean` keeps a joiner only after a character of a script that uses one (emoji sequences, half forms,
Persian), never after a European letter or a space; a right-to-left span's characters are judged with the same
neighbours". Update `clean`'s KDoc and `ChordSheetBidiAnchors.Builder.span`'s to match.
