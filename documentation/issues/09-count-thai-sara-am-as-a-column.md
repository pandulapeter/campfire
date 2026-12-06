<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Count Thai and Lao sara am as the column a monospace display draws it in

**Challenged:** amended — the page script test's markup did not tell the fix apart (a chord over `น้ำ` and one before
`ต` collide, so the second lands at column 2 either way; probed in headless Chrome); it now drops the first chord and
puts a second after `ตา`. `ChordSheetHtml` and `ChordSheetHtmlRightToLeft` moved from "unchanged" to the users that
change (both count through `ChordSheetColumns`, the same columns the converter reads back with, so they stay
consistent). Step 1 simplified: `kindOf` makes only Mc characters and the two ams spacing marks, so `SPACING_MARK -> 1`
is the whole rule.

**Kind:** bug  ·  **Severity:** medium (Thai and Lao users)  ·  **Platforms:** all
**Files:**
`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/text/Graphemes.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/text/GraphemesTest.kt`,
`libs/chord-sheet/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/convert/ChordSheetClustersTest.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/edit/ChordProChordLinesAboveTest.kt`,
`data/source/remote/implementation/src/wasmJsTest/kotlin/com/pandulapeter/campfire/data/source/remote/implementation/page/PageSnapshotScriptTest.kt`,
`data/source/remote/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/data/source/remote/implementation/page/PageSnapshotScript.kt`,
`app/ios/iosApp/ShareExtension/PageText.js`, `libs/chordpro/CLAUDE.md`

Lane I, after plan 02. Plan 03 (lane W) edits other functions of the same two script files; whichever lands second
rebases over the other.

## Problem

`GraphemeProperties.kindOf` kinds U+0E33 THAI CHARACTER SARA AM and U+0EB3 LAO VOWEL SIGN AM as spacing marks, as UAX #29
does, so they stay in the cluster of the consonant before them:

```kotlin
codePoint == 0x0E33 || codePoint == 0x0EB3 -> Kind.SPACING_MARK
```

But their general category is Lo, not Mc, so `Graphemes.clusterWidth` gives them no column:

```kotlin
kind == Kind.SPACING_MARK && codePoint.toChar().category == CharCategory.COMBINING_SPACING_MARK -> 1
```

`Graphemes.width("น้ำ")` is 1. A monospace display (`wcwidth` is 1 for both) draws sara am as a spacing vowel, one
column, so a chord row typed by eye over a Thai lyric holding it lands one column off for each sara am before the chord.
The live run's sheet (`Thai Song Visual` / `Thai Artist` / blank / `[Verse 1]` / two chord rows over lyrics):

```
C   G  Am    F
ฉันรักเธอมากกว่าใคร
C G Am   F
น้ำตาไหลรินทุกคืน
```

imports its second line as `[C]น้ำต[G]าไ[Am]หลรินทุ[F]กคืน` instead of `[C]น้ำ[G]ตา[Am]ไหลริน[F]ทุกคืน` (น้ำ two
columns, ตา two, ไหลริน four: `C` at 0, `G` at 2, `Am` at 4, `F` at 9). The first line, with no sara am, is right.

Two tests pin the current count: `GraphemesTest` (`assertEquals(1, Graphemes.width("น้ำ"))`) and
`ChordSheetClustersTest`'s `Thai tone marks and vowels above take no column`
(`assertEquals("[C]น้ำใจ[G]ของเธอ", convert("C  G\nน้ำใจของเธอ"))`, a row typed with sara am taking none). The page reading
script copies the rule (`clusterWidth`'s `none` pattern holds `ำຳ`, and its comment says "Thai and Lao's am
none"), in `PageSnapshotScript.kt` and in its hand copy `PageText.js`.

## Fix

1. `Graphemes.clusterWidth`: count the two as one column while keeping their kind (and so the clusters) as they are:

   ```kotlin
   kind == Kind.SPACING_MARK -> 1
   ```

   `GraphemeProperties.kindOf` gives `SPACING_MARK` only to category Mc and to the two ams (`codePoint == 0x0E33 ||
   codePoint == 0x0EB3 -> Kind.SPACING_MARK`, the line before the category switch), so the category test only ever
   left out the ams; check that is still so before simplifying, and say in a comment on the branch that Thai and Lao's
   am (Lo) is one too. The decomposed spelling (nikhahit U+0E4D, Mn, then sara aa U+0E32, Lo) already takes one
   column, so both spellings now agree. Add to the object's
   KDoc, after the spacing mark sentence, that Thai and Lao's am takes one too, as `wcwidth` gives it.

2. The page reading script, in both copies identically: take `ำຳ` out of `clusterWidth`'s `none` pattern,
   which leaves them counted as a letter (one column), and reword its comment ("…a Hangul vowel or final jamo, and an East
   Asian wide character two"; drop "Thai and Lao's am none"). `PageDrawnLinesScript.kt` reaches `clusterWidth` through
   the same script and follows. Then the `diff` of the two copies' `function columnOf` … `function decodeReferences`
   blocks (plan 03's Tests give the command) prints nothing.

3. `libs/chordpro/CLAUDE.md`, the `text/Graphemes` bullet: after "A spacing vowel sign (Mc) takes a column, as `wcwidth`
   gives it", add "and so does Thai and Lao's am (Lo, kept in its consonant's cluster)".

**Verified in a scratch build** (the worktree's `libs/chordpro`, `libs/page-song`, and `libs/chord-sheet` compiled outside
Gradle with step 1): the live sheet imports as `{title: Thai Song Visual}` / `{artist: Thai Artist}` /
`[C]ฉันรัก[G]เธอ[Am]มากกว่า[F]ใคร` / `[C]น้ำ[G]ตา[Am]ไหลริน[F]ทุกคืน`; `width("น้ำ")` is 2; of `:libs:chord-sheet`'s 303
tests only the pinned assertion fails (`[C]น้ำใ[G]จของเธอ`, as a monospace display aligns that row); retyped with `G`
over ข (`"C   G\nน้ำใจของเธอ"`) it is `[C]น้ำใจ[G]ของเธอ`.

### What else counts with `Graphemes.width` and `clusterWidth`, and what changes

- **Plain text and web page import** (`ChordSheetPlainText`, `ChordSheetColumns`): the fix itself; chord rows over Thai
  or Lao lyrics with sara am land where a monospace display shows them.
- **PDF import** (`ChordSheetChordPlacement`: a span's column width is its width over `Graphemes.width(span.text)`, the
  lyric's right edge, and the "three or more chords one space apart over a much longer lyric" test): a Thai span with sara
  am counts one column more each, so its column is a little narrower and the word-start snap's tolerance
  (`width * 1.05`) with it. Chords are placed by glyph positions first, so a PDF line moves only at the edge of that
  tolerance; the existing Thai and PDF tests stay green in the scratch build.
- **The editor's chord lines above** (`ChordProLyricColumns` → `ChordProChordLinesAbove.merged`, used by the editor's
  banner and `SongRenderer`): a bracketed chord typed above a Thai lyric is set by the same columns, so it now lands as
  the import does, where a monospace display shows it. No test covers Thai there; add one to
  `ChordProChordLinesAboveTest`: `ChordProChordLinesAbove.merged("   [G]\nน้ำใจของเธอ")` (the name `G` over column 4, ข)
  gives `น้ำใจ[G]ของเธอ` (today `น้ำใจข[G]องเธอ`; both probed in the scratch build).
- **Copied pages** (`ChordSheetHtml`'s chord-over-syllable cells, `ChordSheetHtmlRightToLeft`): they write chord rows by
  `ChordSheetColumns` and the converter reads them back by the same columns, so a Thai cell row lands as before;
  `ChordSheetHtmlTest`'s Thai cases, if any, stay green.
- **Transposition** (`ChordProChordRewriter.keepingBracketColumns`) counts a placed chord row's own characters, never
  the lyric's, so it does not change.
- **Unchanged**, as they use only cluster boundaries and sara am stays in its cluster: the editor's arrow keys
  (`EditorArrowKeys`: `clusterStart`/`clusterEnd`), the PDF export's wrapping (`PrintTextWrapping`), the tab wrapper
  (`ChordProTabWrapper`), and the parser (`ChordProParser`). A stored song never changes; only a new import, the
  editor's banner merge, and Prettify read the new count.

## Tests

- `GraphemesTest`: `assertEquals(2, Graphemes.width("น้ำ"))`, and `assertEquals(2, Graphemes.width("ນ້ຳ"))` (Lao) beside
  it; the clusters assertion (`listOf("น้ำ")`) stays.
- `ChordSheetClustersTest`: rename the test to `Thai tone marks and vowels above take no column - sara am takes one`;
  keep `[C]รักเธอ[G]หมดใจ`; retype the second row as a monospace display aligns it, `convert("C   G\nน้ำใจของเธอ")` →
  `[C]น้ำใจ[G]ของเธอ`; add the live sheet's second line,
  `convert("C G Am   F\nน้ำตาไหลรินทุกคืน")` → `[C]น้ำ[G]ตา[Am]ไหลริน[F]ทุกคืน`.
- `ChordProChordLinesAboveTest`: the assertion above.
- The page script: in `PageSnapshotScriptTest` (`wasmJsTest`), a `<pre>` holds its text as typed, so instead raise chords
  inline (the style plan 03's behaviour test uses, `.line { display: block; padding-top: 1.2em; } .up { position:
  relative; top: -1.2em; }`) with no chord over `น้ำ` and two after it:
  `<span class="line">น้ำ<span class="up">G</span>ตา<span class="up">Am</span>ไหล</span>`. Expect the chord row
  `"  G Am"` over `น้ำตาไหล` (`G` at column 2, `Am` at 4); the unchanged script gives `" G Am"` (probed with
  `PageText.js` in headless Chrome). A chord over `น้ำ` itself would push the next one to column 2 by the one-space
  gap alone, and the test would pass without the fix.

Run `./gradlew :libs:chordpro:desktopTest :libs:chord-sheet:desktopTest :data:source:remote:implementation:wasmJsBrowserTest`,
then `./gradlew desktopTest` before the commit.
