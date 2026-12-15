<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Read the numbers, letters, and spacings Persian chord pages are really typed with

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `libs/chord-sheet/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/convert/ChordSheetMetadata.kt`,
`ChordSheetHeadings.kt`, `ChordSheetPersianKeys.kt`, a new `ChordSheetPersianText.kt` beside them, and their tests in
`libs/chord-sheet/src/commonTest/.../chordpro/convert/` (`ChordSheetHeadingsTest`, `ChordSheetPersianKeysTest`, and the
Persian metadata cases in `ChordSheetSiteDetailsTest`; there is no `ChordSheetMetadataTest`).
**Challenged:** amended — the direction marks cannot be "trimmed from the label" of a regex match: they are now taken
with the whitespace around the colon and at the line's ends; `bpm` and `transposition` read the folded text too; a key
nothing reads keeps its original letters; the space spellings also reach `sectionType`; the original-text ranges are
taken after one shared trim.

## Problem

Reviewed at `5c7fcc1c71`. The Persian reading added in `457388da80`, `ba59b14028`, and `d4bed47c79` matches one spelling
of each word and ASCII digits only, while Persian pages are commonly typed otherwise. Each of these lines stays a line
of lyrics (confirmed by reading and with `jshell` on the regexes):

1. **Persian and Arabic-Indic digits** (`۰`–`۹` U+06F0–06F9, `٠`–`٩` U+0660–0669). Every number reader is `[0-9]`:

   ```kotlin
   "tempo" -> Regex("^[0-9]+").find(value)?.value ?: value.takeIf { label in setOf("tempo", "tempó", "bpm") }.orEmpty()
   private val timeSignature = Regex("[0-9]+/[0-9]+")
   internal fun capo(value: String): String = Regex("[0-9]+").find(value)?.value
   ```

   and the heading's number is `(?: *[0-9]+(?: +de +[0-9]+)?)?` in `ChordSheetHeadings.heading`. So `تمپو: ۱۲۰` gives a
   blank tempo, `کاپو: ۲` a blank capo, `میزان: ۶/۸` and `ریتم: ۶/۸` fail `timeSignature`, and `بند ۲` or `کورس ۱` is no
   heading. The commit's tests use `96` and `6/8` only.
2. **Arabic yeh and kaf** (`ي` U+064A for `ی` U+06CC, `ك` U+0643 for `ک` U+06A9), which many Persian pages are typed
   with: `گام: لا مينور` and `سي بمل ماژور` do not match `ChordSheetPersianKeys.persianKey`; `كورس` is no heading; the
   labels `کاپو`, `ریتم`, `میزان` typed with the Arabic letters are no labels. `ChordSheetTitles.PERSIAN_KIND` already
   accepts both kafs (`[کك]`), so the module disagrees with itself.
3. **A space, or nothing, where the listed spelling has a zero-width non-joiner** (U+200C), and the reverse: the
   headings `تک نوازی`, `پایان بندی`, `میان پرده` (only the ZWNJ forms are listed, while `ترجیع بند` and `پیش ترجیع` got
   both), and the composer label `آهنگ‌ساز` with a ZWNJ (the lyricist got both forms).
4. **`ری` for re** is missing from `ChordSheetPersianKeys.syllables` (only `ر` and `ره`).
5. **A direction mark after the colon** (U+200F, U+200E): `ChordSheetText.clean` keeps it, `trim()` and `\s` do not
   take it, so `گام:‏ لا مینور` reads the value `‏ لا مینور` and gives no key. Hebrew pages have the same hole.

## Fix

Add `internal object ChordSheetPersianText` (new file, MPL header from a sibling), used only for **matching**, never
for what is written as lyrics, a title, or a credit:

```kotlin
/** [text] as the readers match it: Persian and Arabic-Indic digits as ASCII, Arabic yeh and kaf as the Persian letters. */
fun folded(text: String): String

/** Whether [c] is a space or a direction mark (U+200E, U+200F, U+061C), which a value is trimmed of. */
fun isSpaceOrMark(c: Char): Boolean
```

`folded` maps character for character (the same length, so a match's ranges are the original's): U+06F0–06F9 and
U+0660–0669 to `0`–`9`, U+064A to U+06CC, U+0643 to U+06A9; one pass, and the same `String` back where nothing maps
(no allocation for the Latin lines that are nearly all of them). It changes no whitespace, colon, or bracket, so any
trim or `removeSuffix` done to both the original and the folded text leaves their offsets equal.

Then:

- `ChordSheetMetadata.metadata`: `val trimmed = text.trim(::isSpaceOrMark)`, `val folded = folded(trimmed)`; `noCapo`,
  `metadata`, `unlabelledMetadata`, `bpm`, and the label checks match `folded`. The regexes' gap around the colon,
  `\\s*[:;]\\s*`, becomes `[\\s\u200E\u200F\u061C]*[:;][\\s\u200E\u200F\u061C]*` (a mark typed on either side of it, as a
  right-to-left editor writes one, `گام:‏ لا مینور`). The value is the group's range in `folded`, narrowed by
  `isSpaceOrMark` at both ends; the **name** and the numeric values (`capo`, `tempo`, `time`, `transposition`) are
  read from `folded` at that range, so a tempo is written `120` and a time `6/8`; the key is
  `ChordSheetPersianKeys.standard(foldedValue)`, else the **original** value as today's filter takes it; every other
  value (`title`, `artist`, `album`, `year`, `composer`, `lyricist`, the credit, `else -> value`) is cut from
  `trimmed` at the same range, so an Arabic or Urdu title keeps its own letters and digits (and a year typed `۱۳۹۹`
  stays so, as `d4a21650af` keeps it in the song's details). `ChordSheetSiteDetails.detail` and `parts` keep the
  original text: their values are a site's, read as they are.
- `labelledRow`: `transposition` matches the folded part (`+۲`); the rest goes through `metadata`, which folds.
- `ChordSheetHeadings.parse`: run the same trim, colon, and bracket steps on the line and on `folded(line)` together
  (trimming `isSpaceOrMark` at the ends rather than `trim()`), match `bracketed`, `parenthesized`, and `heading`
  against the folded text, and cut `label` from the original at the folded `inner`'s range, so a heading keeps the
  digits its page wrote (`بند ۲`). `labelType` and `abbreviatedType` fold their argument first.
- Spacing variants: do not fold ZWNJ (it would have to be length-changing). Add the missing spellings beside their
  siblings: `تک نوازی`, `پایان بندی`, `میان پرده` in `untyped` and in `localizedTypes`, and `آهنگ‌ساز` (ZWNJ) and
  `آهنگ ساز` (space) in `composerLabels` (the lyricist has both). `sectionType` splits a label on spaces and looks up
  its last word, which a spaced spelling's last word (`نوازی`) is not: look up the whole label in `localizedTypes`
  first (`localizedTypes[label.trim().lowercase()]`).
- `ChordSheetPersianKeys`: `"ری" to "D"` in `syllables`, and `standard` folds its value first.

Keep `ChordSheetTitles.PERSIAN_KIND`'s own `[کك]` as it is.

Reach on other scripts, checked: Urdu already writes U+06CC, U+06A9, and U+06F0–06F9, so it matches as it did; Hebrew
has none of the folded characters, and gains only the marks; an Arabic page gains `كورس` as a chorus heading (the
word Arabic pages use) and `كر` as an ambiguous one (decided by the lines around it, as the Persian `کر` is), and its
labels match only with a value of their field's shape (`ريتم`, `ميزان` take a time signature only). ChordPro's own
`ChordProTempo.parse` (`\d`, `toDoubleOrNull`) reads ASCII only, so the written values must be ASCII.

Option not taken: folding inside `ChordSheetText.clean`, which would rewrite the letters and digits of every lyric and
title of an Arabic or Urdu song.

## Tests

In the module's `commonTest`, beside the Persian tests: `تمپو: ۱۲۰` → `tempo` to `120`; `کاپو: ۲` → capo `2`;
`میزان: ۶/۸` → time `6/8`; `۱۲۰ BPM` → tempo `120`; `گام: لا مينور` (Arabic yeh) → key `Am`; `گام:‏ لا مینور`
(U+200F after the colon) and `گام‏: لا مینور` (before it) → key `Am`; `گام: ری ماژور` → `D`; `بند ۲`, `كورس` (Arabic
kaf), and `تک نوازی` are headings of the types verse, chorus, and none, the first with the label `بند ۲` as written;
`ChordSheetHeadings.sectionType("تک نوازی")` is `solo`; and, as guards that pass before and after, `Title: أغنية ٢٠٢٤`
keeps its value unchanged and a Hebrew heading and key read as before. Run each new test once without the fix and see
it fail (the guards excepted). `./gradlew :libs:chord-sheet:desktopTest`; the private corpus scoring is the owner's, by
hand.
