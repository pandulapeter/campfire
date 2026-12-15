<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Read the details row of the app's own PDF back in every language the app prints it in

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `libs/chord-sheet/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/convert/ChordSheetMetadata.kt` (and
a new file beside it for the label tables if it would pass 500 lines), its tests in `libs/chord-sheet/src/commonTest`,
`presentation/song-view/src/desktopTest/kotlin/com/pandulapeter/campfire/presentation/ui/print/PdfRoundTripTest.kt`,
`presentation/feature-export/.../ui/screens/export/PrintLabelsResource.kt` (read only: which string each label is),
and `.claude/skills/add-language/SKILL.md`.
**Challenged:** amended — the table is now traced from `rememberPrintLabels` and `strings.xml` (Czech and Slovak also
lack their time label `Takt`, which the script missed; the labels already known are named), each new label's guard
is spelled out by kind, and the test reads the real strings through the generated `LocalizedStrings` rather than by a
relative path, which only works inside `:presentation:resources`.

Lands after plan 01 (the same file).

## Problem

Reviewed at `5c7fcc1c71`. `libs/chord-sheet/.../convert/CLAUDE.md` rules that the playing details row of Campfire's
PDF is "read from the same labels as `strings.xml`, in every language the app prints"; nothing anywhere says the later
languages were left out on purpose (the commits that added them touched only `foreignCreditLabels`, `composerLabels`,
`lyricistLabels`, `noCapoValue`, and the headings). `rememberPrintLabels` (`PrintLabelsResource.kt`) builds the row from
`song_editor_insert_key`, `song_details_transposition`, `song_editor_insert_capo`, `song_editor_insert_tempo` (its value
`song_details_tempo`, `%1$s BPM`), and `print_time`, each joined to its value by `PrintLabels.labelled` through
`print_label_value` (`%1$s: %2$s` everywhere, `%1$s : %2$s` in French); a capo's value is wrapped in
`print_capo_sounding` or `song_details_capo_shapes`. Items are joined with three spaces. A Polish song in A minor with
a transposition, capo, tempo, and time prints:

```
Tonacja: Am   Transpozycja: +2   Kapodaster: 2 (akordy tak, jak brzmią)   Tempo: 96 BPM   Metrum: 3/4
```

`labelledRow` splits it at the gaps and takes the row only when every part reads: `Transpozycja` matches no
`transposition` alternation, `Metrum` no `metadata` alternation, and `akordy tak, jak brzmią` no `soundingCapoMarkers`
entry, so the whole row (key, capo, and tempo with it) comes back as a line of lyrics. A Persian one,
`گام: Am   تغییر گام: +2   کاپو: 2   تمپو: ⁦96 BPM⁩   میزان‌نما: 6/8`, fails the same way on `تغییر گام` and
`میزان‌نما` (only `میزان` is in `foreignTimeLabels`, and the regex needs the colon right after a label); the tempo's
isolates are dropped by `PrintRenderer.selectableText` and again by `ChordSheetText.clean`, which also keeps the zero
width non-joiner between letters.

The importer knows every label of English, Hungarian, Romanian, German, Spanish, French, Italian, and Hebrew (checked
string by string). What it lacks today, by the language the PDF was exported in (✓ = already read, often because
another language prints the same word):

| Language | Key | Capo | Tempo | Time (`print_time`) | Transposition | Sounding capo | Shapes |
|---|---|---|---|---|---|---|---|
| pt | ✓ Tom | ✓ Capotraste | Andamento | Compasso | Transposição | acordes como soam | `formatos de ` + key |
| pl | ✓ Tonacja | ✓ Kapodaster | ✓ Tempo | Metrum | Transpozycja | akordy tak, jak brzmią | `chwyty ` + key |
| cs | ✓ Tónina | ✓ Kapodastr | ✓ Tempo | Takt | Transpozice | akordy tak, jak znějí | `hmaty ` + key |
| sk | ✓ Tónina | ✓ Kapodaster | ✓ Tempo | Takt | Transpozícia | akordy tak, ako znejú | `hmaty ` + key |
| uk | Тональність | Каподастр | Темп | Розмір | Транспонування | акорди, як вони звучать | `аплікатури ` + key |
| nl | ✓ Toonsoort | ✓ Capo | ✓ Tempo | Maatsoort | Transpositie | akkoorden zoals ze klinken | key + `-grepen` |
| el | Τόνος | Καπό | Τέμπο | Μέτρο | Αλλαγή τόνου | συγχορδίες όπως ακούγονται | `σχήματα ` + key |
| fa | ✓ گام | ✓ کاپو | ✓ تمپو | میزان‌نما | تغییر گام | آکوردها به نام صدایشان | `شکل‌های ` + key |

So a PDF exported in one of these eight languages, of a song with a time signature, a transposition, or a marked capo
(or, in Ukrainian and Greek, any detail), comes back with its whole details row as lyrics.

## Fix

1. Take every value from `presentation/resources/src/commonMain/composeResources/values-*/strings.xml` as it stands at
   execution time (the table above is today's), lowercase, `\u` escapes as the file writes them.
2. Add each missing label to its table in `ChordSheetMetadata.kt`, and every new label word to the alternation of the
   `metadata` regex too (`labelledRow` takes a part only where `metadata.matchEntire(part) != null`); never to
   `unlabelledMetadata`. Each kind is already guarded so that a lyric opening with the word stays a lyric:
   - **key** (`keyLabels`: `тональність`, `τόνος`): `metadata` keeps a key only where
     `isChordOrLatinName(ascii(it))` for every label but `key` and `hangnem`, so `Τόνος: ...` in a lyric stays text.
   - **capo** (`capoLabels`: `каподастр`, `καπό`): a value with no fret gives a blank capo, and a blank value keeps the
     line as text.
   - **tempo** (`andamento`, `темп`, `τέμπο`): add them to the tempo names line
     (`"tempó", "bpm", "טמפו", "تمپو" -> "tempo"`), not to the
     `setOf("tempo", "tempó", "bpm")` that keeps a non-numeric value: so `Andamento: lento` or `Темп: ...` reads
     blank and stays text. Portuguese sites' `Tempo` is unaffected (the app's own word is `Andamento`).
   - **time** (`foreignTimeLabels`: `compasso`, `metrum`, `takt`, `розмір`, `maatsoort`, `μέτρο`, `میزان‌نما` with its
     U+200C): read with a time signature only, as the others there, so `Metrum serca` and `Takt: raz dwa` stay lyrics.
     Update that set's KDoc only if its wording no longer fits.
   - **transposition** (`transposition` regex): its value must be a signed number already.
   - **markers** (`soundingCapoMarkers`, `shapesCapoMarkers` as the prefix and suffix pairs in the table): read only
     inside a capo value's parentheses.
   The PDF prints no "no capo" (a capo of 0 is not printed), so `noCapo` and `noCapoValue` stay as they are.
3. Mind plan 01's fold: a Persian label is matched after `ChordSheetPersianText.folded`, so write it with the Persian
   yeh (U+06CC) and kaf (U+06A9), as `values-fa` does, and keep the U+200C in `میزان‌نما` and `شکل‌های`.
4. `.claude/skills/add-language/SKILL.md` section 9 ("The import"): one bullet, that the language's printed labels (the
   strings in step 1 above, named by key) go into `ChordSheetMetadata.kt`'s tables, pinned by `PdfRoundTripTest`.

## Tests

- `PdfRoundTripTest`: one case that, for every `AppLanguage` but `SYSTEM_DEFAULT`, builds `PrintLabels` from that
  language's real strings and prints a song with a key, a capo (once plain, once sounding, once with shapes), a
  transposition, a tempo, and a time signature, then reads the key, capo, tempo, and time back equal from the imported
  song's metadata (and the transposition left out of the file, not written as lyrics). The existing cases build
  `PrintLabels` from English literals, so read the strings without Compose through the generated, public
  `com.pandulapeter.campfire.presentation.localization.LocalizedStrings` (reachable from `:presentation:song-view`
  through `:presentation:foundation`'s `api(project(":presentation:resources"))`):
  `LocalizedStrings.get(Res.string.print_time, AppLocale.findByCode(language.id))`, and
  `LocalizedStrings.getFormatted(...)` with `LABELLED_LABEL`, `LABELLED_VALUE`, `SHAPES_KEY`, and `TEMPO_VALUE` as the
  arguments, as `rememberPrintLabels` passes them to `plainTextResource`. (`UnitIsolationTest`'s relative
  `File("src/commonMain/composeResources/...")` resolves only in `:presentation:resources`; from this module the path
  would be `System.getProperty("campfire.presentationResources")`, as the test's fonts are read.) It fails today for the
  eight languages above, and for the next language added without its labels: that is the guard, so no check script.
- `libs/chord-sheet` `commonTest`: one labelled row per added language (`Tonacja: Am   Metrum: 3/4   Tempo: 96`,
  `Tónina: Am   Takt: 3/4`) read by `labelledRow`, and a lyric opening with each new time and tempo word followed by
  words (`Metrum serca`, `Takt: raz dwa`, `Andamento: lento`) staying a lyric through `metadata`.

`./gradlew :libs:chord-sheet:desktopTest :presentation:song-view:desktopTest`.
