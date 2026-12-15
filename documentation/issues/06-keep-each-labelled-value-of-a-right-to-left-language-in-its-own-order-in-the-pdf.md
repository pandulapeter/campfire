<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# Keep each labelled value of a right-to-left app language in its own order in a left-to-right song's PDF

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/print/PrintDocument.kt`,
`presentation/feature-export/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/export/PrintLabelsResource.kt`,
`presentation/song-view/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/print/PrintLayoutTest.kt`,
`presentation/song-view/src/desktopTest/kotlin/com/pandulapeter/campfire/presentation/ui/print/PdfRoundTripTest.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/print/CLAUDE.md`
**Challenged:** amended — the round-trip test prints under Hebrew labels, since the import cannot read Persian's time
label back ("میزان‌نما") and drops the whole row with it, before the fix and after; it reads the extracted text
itself to check for the marks.

## Problem

With Hebrew or Persian as the app's language, the PDF of a left-to-right song (Share → PDF) shuffles the app-language
texts of its labelled values. Every one is built by `PrintLabels.labelled` (`PrintDocument.kt`):
`fun labelled(label: String, value: String) = labelledValue.replace(LABELLED_LABEL, label).replace(LABELLED_VALUE, value)`,
fed by `print_label_value` (`%1$s: %2$s` in `values-fa` and `values-he`). `PrintLayout.playingDetails` and
`PrintRows.tempoDetails` make the key, transposition, capo, tempo, and time items, `PrintRows.detailRows` joins them
into one string per row (`it + METADATA_SEPARATOR + detail`, three spaces) and sets it in `detailStyle`, whose
`direction` is the song's (`PrintRows.direction = entry.song?.textDirection`), so `PrintRenderer.toTextStyle` gives
`TextDirection.Ltr`. In that paragraph the colon and space between a Persian label and a Latin value take the
paragraph's direction and join the value: "گام: Am" is drawn label, colon, value from the left, which a Persian reader
reads as ":گام Am". Time differs only by luck (Arabic-letter context turns "6/8" into an Arabic number, so that item
happens to read right), so one row mixes two orders. `PrintLayout.scaleRows` prints
`labels.labelled(row.title, row.text)` the same way: "روی E7: A مینور هارمونیک" becomes runs R ("روی"), L ("E7: A"),
R ("مینور هارمونیک") placed left to right, "روی" at the far left, and the line reads backwards. The same `labelled`
also serves the overview's "(Key: Am)" in `PrintLayout`, the key heading over diagrams (`PrintDiagramRows`), and the
key-change and timing rows in `PrintRows`. Nothing is Persian-specific; Hebrew has had it since it was added.

The reverse corner (a Hebrew or Persian song from an English app) has no mirror defect: every value printed is Latin,
digits, or a chord name, so a whole English row ("Key: Am   Time: 6/8   Tempo: 96 BPM") is one left-to-right run that
reads correctly at the right edge, and the scale lines likewise. It is left as it is.

Import is unaffected by the fix below: `PrintRenderer.selectableText` drops U+2066 to U+2069 from the text layer, and
a run holding any right-to-left cluster goes to the PDF with its logical text as `ActualText` (`rtlRuns`,
`PrintPdfWriter`), so `ChordSheetMetadata.labelledRow` (which already knows "گام", "تمپو", and the Hebrew labels)
receives exactly the string it receives today. The scale lines are not selectable at all.

## Fix

Isolate each labelled value in the app language's direction when that is right to left, in the drawn text only.

1. `PrintLabels` (`PrintDocument.kt`) gains a last parameter `val isRightToLeft: Boolean = false` (KDoc: the app
   language's direction, which its labels are read in, whatever the song's), and `labelled` returns
   `"⁧$text⁩"` (right-to-left isolate … pop directional isolate) when it is true, the text unchanged
   otherwise. Name the two marks as private constants beside `LABELLED_LABEL`.
2. `rememberPrintLabels` (`PrintLabelsResource.kt`) passes
   `isRightToLeft = LocalLayoutDirection.current == LayoutDirection.Rtl` (the app language's, per
   `presentation/resources/CLAUDE.md`) and adds it to the `remember` keys.

Each item then lays out exactly as it does in a Persian or Hebrew song's PDF today ("Am :گام" from the left, the
scale line starting at the right with "روی"), while the items keep following one another in the song's direction,
so "A song's texts are set in its direction" and "Values are three spaces apart" both hold: `METADATA_SEPARATOR`
stays outside the isolates. Chord names and degrees are not touched (the key heading's chord stays a Latin run inside
the isolate). An RTL isolate inside an RTL song's row changes nothing visible, so no direction check is needed.

Rejected: setting the whole header in the app's direction (it would leave the title and artist on the left and the
values on the right, against the direction ruling); an LTR isolate for LTR app languages (it would only reverse the
reverse corner's item order, which reads correctly now, and change every existing test's expected text). Known limit:
one item wider than a whole column is wrapped by `wrapPrintText`, and its second line loses the isolate; this is rare
(a capo with its shapes in a narrow column) and no worse than today. A signed transposition ("+3", "-2") inside the
isolate draws its sign on the number's right, the bidi algorithm's reading for a right-to-left line, exactly as a
Hebrew or Persian song's PDF prints it today; chord names, keys ("F#m", "Bb/D"), and times ("6/8") resolve as one
left-to-right run each.

In `ui/print/CLAUDE.md`, Direction, extend the `print_label_value` bullet: in a right-to-left app language each
labelled value is wrapped in a right-to-left isolate, so it reads in its language's order inside a row set in the
song's direction; the isolates never reach the text layer.

## Tests

- `PrintLayoutTest` (commonTest, run by `desktopTest`): with `labels.copy(key = "گام", time = "میزان‌نما",
  scales = "گام‌ها", isRightToLeft = true)`, a left-to-right song with `key = "D"` and `{time: 6/8}`-equivalent
  metadata prints the row `"⁧گام: D⁩" + METADATA_SEPARATOR + "⁧میزان‌نما: 6/8⁩"` (capo item too
  where the song has one), and a scale row titled "روی E7" prints `"⁧روی E7: A مینور⁩"`; with the default
  labels the same song prints its items without marks (the existing tests keep pinning "Key: Am").
- `PdfRoundTripTest` (desktopTest): give `roundTrip` a `labels` parameter defaulting to the class's, and let a caller
  see the text `PdfTextExtractor.extract` returns (split the extraction from the conversion, or return both). Add a
  test printing a left-to-right song with key, tempo, and time under the Hebrew labels (`"טונליות"`, `"טמפו"`,
  `"\u2066$TEMPO_VALUE BPM\u2069"` as `tempoValue`, as `song_details_tempo` reads, `"משקל"`) with
  `isRightToLeft = true`, asserting the imported `metadata.key`, `tempo`, and `time` equal the original's and that no
  U+2066 to U+2069 is in the extracted text. Not Persian labels: `ChordSheetMetadata`'s `metadata` regex knows
  "میزان" but not the app's `print_time` "میزان‌نما" (nor "تغییر گام" for transposition), and `labelledRow` takes a
  row only when every part reads, so a Persian row with a time is lost on import today, fix or not: a defect of its own,
  not this plan's. The test guards the text layer rather than failing without the fix (the drawn order is not in it).
