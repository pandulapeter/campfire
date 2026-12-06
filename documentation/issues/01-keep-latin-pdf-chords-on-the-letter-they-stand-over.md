<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Keep a Latin PDF's chord on the letter it stands over, moving it to the next glyph only in scripts written in wide syllables

**Challenged:** amended — Georgian (U+10A0–U+10FF, U+1C90–U+1CBF, U+2D00–U+2D2F) added to `isEuropeanAlphabet`: an
alphabet of narrow letters a glyph each like Armenian, which the plan as written left on the next-glyph rule, so a
Georgian PDF would have kept the regression; a Georgian test case added; notes on what the helper is and is not for.

**Kind:** bug (regression of this range)  ·  **Severity:** high  ·  **Platforms:** all (PDF import)
**Files:**
`libs/chord-sheet/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/convert/ChordSheetChordPlacement.kt`,
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/language/EuropeanAlphabets.kt` (new),
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/language/EuropeanAlphabetsTest.kt` (new),
`libs/chord-sheet/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/convert/ChordSheetChordPlacementTest.kt`,
`libs/chord-sheet/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/convert/CLAUDE.md`, `libs/chordpro/CLAUDE.md`

Lane I, first. Plan 02 reuses the helper this plan adds.

## Problem

`ca9f15d11` ("Place a PDF's chord drawn over the end of a wide Indic syllable on the syllable after it") added a rule to
`ChordSheetChordPlacement.merge`: a chord drawn over the last 30% of a glyph at least half an em wide belongs to the next
glyph, and then the snap to the nearest word start is skipped:

```kotlin
// A wide glyph (a syllable of an Indic script, a conjunct) is hung from by eye, and a chord over its last stretch
// is the next one's: that far into a narrow Latin letter, a chord is still over it.
val glyph = if (after in 1..positions.lastIndex) positions[after] - positions[after - 1] else 0.0
val isWide = glyph >= em * WIDE_GLYPH
var isOnNextGlyph = false
positions.getOrNull(after)?.takeIf { it - x <= (if (isWide) glyph * GLYPH_END else rounding) && isDrawnStart(drawnStarts, it) }?.let {
    at = after
    isOnNextGlyph = isWide && it - x > rounding
}
…
} else if (!isOnNextGlyph) {
    val nearest = if (isMonotone) { … }   // the snap to the nearest word start
```

```kotlin
/** How wide a glyph is wide, as a share of the lyric's type size: an Indic syllable is, a Latin `n` is not. */
private const val WIDE_GLYPH = 0.5
```

The comment's premise does not hold in proportional type: Helvetica's `a e n o u` are 0.556 em, its capitals 0.6–0.8 em,
Times' `n` exactly 0.5 em. And `PdfLineLayout` keeps one span per glyph, so `isDrawnStart` is true at every letter of a
Latin PDF. In a Latin PDF a chord over the last ~30% of most letters therefore moves to the next letter, and the word
start snap that used to pull it onto the word is skipped.

Measured (probe: "Hold on to me tonight", one span per glyph, 5.56 units a letter and 2.78 a space at size 10, chord
`Am` swept by 0.7 units across the line): **26 of 155 positions** come out differently from the build before
`71b511ab0`, every one a letter to the right of the old one, for example:

| chord at x | before (`71b511ab0^`) | now |
|---|---|---|
| 4.2 | `[Am]Hold on to me tonight` | `H[Am]old on to me tonight` |
| 9.8 | `H[Am]old on …` | `Ho[Am]ld on …` |
| 29.4 | `Hold [Am]on to …` | `Hold o[Am]n to …` |
| 70.7 | `Hold on to me [Am]tonight` | `Hold on to me t[Am]onight` |

Greek and Cyrillic per-glyph lines move the same way (`Привет`: chord at 4.2 gives `П[Am]ривет`, before `[Am]Привет`).
Latin PDFs are the bulk of the owner's users' imports; this is a regression they would see on every page.

## Fix

Apply the next-glyph rule only to a glyph of a script written in wide syllables, judged by the cluster the chord stands
over; leave every other glyph to the rules it had before `ca9f15d11` (the rounding before the next glyph, then the word
start snap).

1. **`libs/chordpro/.../language/EuropeanAlphabets.kt`** (new, beside `StrongRtl.kt`, which is the model: `language/`
   is "the one answer about languages and scripts for every module", `libs/chordpro/CLAUDE.md`):

   ```kotlin
   /**
    * Whether [codePoint] is of Latin, Greek, Cyrillic, Armenian, or Georgian (their extensions included), or the punctuation and
    * spaces they are written with: alphabets of narrow letters a glyph each, in which no letter is a syllable drawn as one
    * wide glyph and no joiner shapes a word. Every other script (Indic, Southeast Asian, East Asian, Hebrew, Arabic) and
    * emoji answer false.
    */
   public fun isEuropeanAlphabet(codePoint: Int): Boolean =
       codePoint < 0x0590 || codePoint in 0x10A0..0x10FF || codePoint in 0x1C80..0x1CBF || codePoint in 0x1D00..0x1FFF ||
           codePoint in 0x2000..0x206F || codePoint in 0x2C60..0x2C7F || codePoint in 0x2D00..0x2D2F ||
           codePoint in 0x2DE0..0x2DFF || codePoint in 0xA640..0xA69F || codePoint in 0xA720..0xA7FF ||
           codePoint in 0xAB30..0xAB6F
   ```

   (`< 0x0590`: Basic Latin through Armenian, with the combining diacriticals, so a decomposed Vietnamese letter counts by
   its base letter; then Georgian, Cyrillic Extended-C with Georgian Extended (U+1C80–U+1CBF), the phonetic extensions with Latin Extended Additional and Greek Extended,
   General Punctuation, Latin Extended-C, Georgian Supplement, Cyrillic Extended-A and -B, Latin Extended-D and -E.)
   Left out on purpose: fullwidth Latin (U+FF01–U+FF5E, drawn an em wide among CJK, where the next-glyph rule is
   right), and the symbol blocks past General Punctuation (`♀` U+2640 must answer false for plan 02's emoji sequences;
   a `♪` in a Latin lyric is rare enough to stay on the wide rule). Hebrew and Arabic answer false: a right-to-left PDF
   row is placed by `ChordSheetBidiAnchors` before the next-glyph rule matters (`bidi != null` overrides `at`), and
   plan 02 needs Arabic's non-joiner kept. The module uses
   `explicitApi()`; keep the KDoc and the ranges as above, and write the ranges as a sorted `intArrayOf` like
   `strongRtlRanges` if that reads better.

2. **`ChordSheetChordPlacement.merge`**: judge the glyph under the chord by its cluster's first code point:

   ```kotlin
   val glyph = if (after in 1..positions.lastIndex) positions[after] - positions[after - 1] else 0.0
   val isWide = glyph >= em * WIDE_GLYPH && isOfWideSyllables(lyrics.text, after - 1)
   ```

   with a private helper in the object:

   ```kotlin
   /** Whether the cluster of [text] at [index] is of a script written in syllables a glyph each, which no European alphabet is. */
   private fun isOfWideSyllables(text: String, index: Int): Boolean {
       if (index !in text.indices) return false
       val start = Graphemes.clusterStart(text, index)
       val high = text[start]
       val low = text.getOrNull(start + 1)
       val codePoint = if (high.isHighSurrogate() && low != null && low.isLowSurrogate()) 0x10000 + ((high.code - 0xD800) shl 10) + (low.code - 0xDC00) else high.code
       return !isEuropeanAlphabet(codePoint)
   }
   ```

   Keep `WIDE_GLYPH` (Indic syllables are 0.8 em and more, a CJK character an em, so the width test still keeps a narrow
   glyph of those scripts, a lone vowel or a punctuation mark, on the old rule). Reword its KDoc and the comment above
   `isWide`: the rule is for a wide glyph of a script written in syllables; a Latin, Greek, or Cyrillic letter is never
   moved this way, since proportional type draws many of them over half an em wide. `isOnNextGlyph` and the
   `else if (!isOnNextGlyph)` stay as they are: with `isWide` false for European letters the word start snap runs for
   them as before.

**Rejected:** raising `WIDE_GLYPH` to 0.9 em. Probed: the Latin sweep then matches the old build too, but the existing
Indic test fails (`ना[C]म प्या[G]र` becomes `[C]नाम [G]प्यार`): its syllables are 12 units at size 14.52, 0.83 em, as a real
Devanagari font draws them. No width separates Latin capitals (up to 0.8 em) from Indic syllables (0.8 em and more).

**Verified in a scratch build** (the worktree's `libs/chordpro`, `libs/page-song`, and `libs/chord-sheet` compiled outside
Gradle, the helper written inline with the symbol blocks up to U+2BFF counted European too, which none of the probed
lines holds): the Latin sweep is identical, all 155 positions, to the
build before `71b511ab0`; the Greek and Cyrillic lines come back to `[Am]Καλημέ[G]ρα…` and `[Am]Привет…` as before; the
Indic case stays `ना[C]म प्या[G]र` and a CJK line `我[C]爱你[G]中国` as now; and every one of `:libs:chord-sheet`'s
commonTest and desktopTest classes (303 tests) passes.

## Tests

In `ChordSheetChordPlacementTest`, beside `a chord over the last stretch of a wide syllable is sung on the next one - over
a narrow letter’s it is not`:

```kotlin
@Test
fun `a chord over the last stretch of a Latin, Greek, or Cyrillic letter drawn as wide as half an em stays on it`()
```

Build "Hold on to me tonight" one span per glyph, as `PdfLineLayout` gives it: every letter 5.56 wide at size 10 (0.556
em, Helvetica's `o`), a space 2.78, starting at 0; a second chord `G` far right of the line, so the line is a chord row.
Assert these placements, each the old build's (and the eye's):

| `Am` at x | expected line |
|---|---|
| 4.2 | `[Am]Hold on to me tonight [G]` |
| 9.8 | `H[Am]old on to me tonight [G]` |
| 15.4 | `Ho[Am]ld on to me tonight [G]` |
| 29.4 | `Hold [Am]on to me tonight [G]` |
| 43.4 | `Hold on [Am]to me tonight [G]` |
| 70.7 | `Hold on to me [Am]tonight [G]` |
| 76.3 | `Hold on to me t[Am]onight [G]` |

(the chord span `Span("Am", x, x + 12, 10.0)`, the `G` at `lineEnd + 20`; convert with `guessesTitle = false`, `.single().trim()`).
Add one Cyrillic case, "Привет мой друг" the same way with `Am` at 4.2 → `[Am]Привет …`, and one Georgian,
"გამარჯობა მეგობარო" the same way with `Am` at 4.2 → `[Am]გამარჯობა …` (fails before the fix with `გ[Am]ამარჯობა …`). Keep the existing Indic test as it
is; add to it a CJK line (`我爱你中国`, a glyph 14 wide at size 14, `C` at 11 and `G` at 40) expecting `我[C]爱你[G]中国`,
which pins that the rule still applies outside the European alphabets.

`EuropeanAlphabetsTest`: true for `A`, `é` (U+00E9), `ő`, `ß`, `Ж`, `Ω`, `ế` (U+1EBF), `Ա` (U+0531), `ა` (U+10D0), a
space, `—` (U+2014); false for `♀` (U+2640),
`न` (U+0928), `ก` (U+0E01), `我`, `한`, `א` (U+05D0), `م`, and an emoji code point (0x1F600).

Run `./gradlew :libs:chordpro:desktopTest :libs:chord-sheet:desktopTest`, then `./gradlew desktopTest` before the commit.

## Docs

`convert/CLAUDE.md`, the "Columns are a monospace display's" bullet: "A chord drawn over the last 30% of a glyph half an
em wide or more (an Indic syllable) is the next glyph's" becomes "… of a glyph half an em wide or more in a script written
in syllables (an Indic syllable, a CJK character; never a Latin, Greek, Cyrillic, Armenian, or Georgian letter, which proportional type also
draws that wide) is the next glyph's". `libs/chordpro/CLAUDE.md`'s `language/` bullet: add `isEuropeanAlphabet` to its
list. Mind the module budgets (`check_sizes.py`).
