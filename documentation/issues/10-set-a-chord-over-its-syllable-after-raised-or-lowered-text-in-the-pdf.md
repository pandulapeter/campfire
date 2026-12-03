<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Set a chord over its syllable after raised or lowered text in the PDF by measuring that text at the size it is drawn

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** all (PDF export)
**Files:**
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/print/PrintLyricPieces.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/songView/FormattedLyrics.kt`,
`presentation/song-view/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/print/PrintLayoutTest.kt`
(or a new `PrintLyricPiecesTest.kt` beside it)
**Challenged:** amended — named the two other readers of `styledPieces` widths (both gain from the drawn size), and
dropped the check of nested `<sup>`/`<sub>` compounding: one factor, no measuring.

## Problem

Since d00c052d5 (unreleased) `<sup>` and `<sub>` text is drawn smaller, on screen and in the PDF alike. Both go
through `formattingSpans` (`songView/FormattedLyrics.kt`):

```kotlin
Formatting.Style.SUPERSCRIPT -> SpanStyle(fontSize = SCRIPT_SIZE, baselineShift = BaselineShift.Superscript)
…
private val SCRIPT_SIZE = 0.7.em
```

The PDF renderer draws each lyric part with those spans (`PrintRenderer`'s `withSpans` →
`formattingSpans(formatting, background = null)`). But where a chord hangs on a row that reads one way only is worked
out arithmetically from `styledPieces` (`print/PrintLyricPieces.kt`, used by `PrintLyricRows` →
`arithmeticLyricLayout`), which measures raised and lowered text at full size, as its KDoc says:

```kotlin
 * piece; the lines and colours change no width, and a raised or lowered text is taken at its full size.
```

So in `<sup>(twice)</sup> [G]Hello`, the `G` is placed where full-size "(twice) " would end. The drawn "(twice)" is
0.7 as wide, so the chord prints about 0.3 × the raised text's width right of the "H" it belongs over. A right-to-left
row goes through `measureLyric` (a real text layout with the formatting) and is not affected.

Full size is not load-bearing elsewhere. The invisible text layer is written at the shaped rectangles of what is drawn
(`print/CLAUDE.md`, Writer), so it does not depend on this measurement. Re-import reads that layer. `wrappingStyle`,
which only adds bold for wrapping, is unaffected.

The screen and the PDF both pad a chord's piece with `padLyricsToFitChords(measureWidth = …)` in the plain lyric style
(the PDF's `PrintLyricRows.padded`), which already ignores bold as well. That padding is an approximation shared with
the screen and is left as it is.

## Fix

1. `FormattedLyrics.kt`: name the scale once, `internal const val SCRIPT_SCALE = 0.7f`, and make
   `private val SCRIPT_SIZE = SCRIPT_SCALE.em`.
2. `PrintLyricPieces.kt`, `styledPieces`: a piece that a `SUPERSCRIPT` or `SUBSCRIPT` range covers gets
   `size = base.size * SCRIPT_SCALE` in its `style` copy, one factor even where both cover it (text both raised and
   lowered is not worth a platform check of how nested `em` sizes compound). The piece boundaries already split at
   every formatting range, `SUPERSCRIPT`/`SUBSCRIPT` included. Rewrite the KDoc's last clause: "a raised or lowered
   text is measured at the size it is drawn in ([SCRIPT_SCALE])."
3. Nothing else: `widthUntil` measures each piece in its own style, so the anchors follow. The pieces' styles are only
   ever measured, never drawn, so the size feeds no row height and no text layer. Two more readers of those widths
   change with it, both for the better: the width of a one-way row (`arithmeticLyricLayout`'s `width`, which places a
   right-to-left row from the right edge where no `measureLyric` is given), and `PrintRows.formattedRows`'s fallback
   for a right-to-left comment's `x` (used only where `measureLyric` is null). Wrapping still measures at full size
   (`wrappingStyle`), which only errs towards an earlier break.

## Tests

In `presentation/song-view/src/commonTest/.../ui/print/`:
`a chord after raised text hangs where the smaller text ends`. Build
`styledPieces(listOf(Formatting(start = 0, end = 7, style = Formatting.Style.SUPERSCRIPT)), 0, "(twice) Hello", PrintStyle(size = 10f))`
and lay it out with `arithmeticLyricLayout(pieces, 13, offsets = listOf(8), isRightToLeft = false, measure = { text, style -> text.length * style.size })`.
The anchor's `x` is `7 * 7f + 1 * 10f` (the raised seven characters at 7, the space at 10), not `80f`. Use the
`Formatting` constructor as the model declares it.
