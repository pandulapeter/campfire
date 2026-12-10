<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Read a title and credit standing straight over the first section heading, and never crop away the header the converter reads

**Challenged:** amended — A gains a name-shaped guard on the credit line for the new heading case (two lyric lines over
an untagged first heading, "Amazing grace, how sweet the sound / That saved a wretch like me / [Chorus]", read as title
and artist otherwise); B's claim that `plainTitle` accepts no clutter line was wrong (it titles nearly any first line
the structure follows within five lines, "Ultimate Guitar" over a blank and the song included), so B now also requires
that the crop's own conversion names no title of its own, or names one of the lines `whole` read as its header, and the
"looser check" is dropped.

**Kind:** bug (import)  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `libs/chord-sheet/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/convert/SongHeader.kt`,
`libs/chord-sheet/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/convert/ChordSheetConverterTest.kt`,
`libs/chord-sheet/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/convert/CLAUDE.md` (only if it describes the header rule),
`data/formats/src/commonTest/kotlin/com/pandulapeter/campfire/data/formats/document/PdfTextExtractorTest.kt` (optional end-to-end test),
`domain/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/domain/implementation/importing/PrepareImportUseCaseImpl.kt`,
`domain/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/domain/implementation/importing/PageTextCrop.kt`,
`domain/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/domain/implementation/importing/PrepareImportUseCaseImplTest.kt`,
`domain/implementation/src/commonTest/kotlin/com/pandulapeter/campfire/domain/implementation/importing/PageTextCropTest.kt`,
`domain/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/domain/implementation/importing/CLAUDE.md`

Two symptoms, two causes, one plan in two commits. Part A is a converter rule. Part B is a rule around the page model.
Neither retrains the model, touches `libs/page-song`, or special-cases a producer.

## Problem

### A: a PDF's two-line header is read as lyrics

A PDF of a plain chord sheet that starts

```
Blowin in the Wind
Bob Dylan
[Verse 1]
G    C
How many roads ...
```

imports with no `{title}` or `{artist}`. Both lines are left as lyrics in an unnamed first section, and the song is
titled by the file name (`PrepareImportUseCaseImpl` falls back to `file.baseName`). The same text saved as `.txt`, with
a blank line under "Bob Dylan", converts correctly.

1. **The PDF reader puts no blank line under the header, by design.** The sample's lines are one font at a 12pt step.
   The gap before `[Verse 1]` is 2.0 em, which is under `PdfParagraphs.kt`'s `ABSOLUTE_GAP = 2.2`. The relative rule
   would see the gap, but it only parts runs of `STANZA_LINES = 3` lines on both sides:

   ```kotlin
   fun partsStanzas(index: Int) = isGap(index) && (1..<STANZA_LINES).all { isRun(index - it) && isRun(index + it) }
   ```

   Its KDoc keeps "a line or two set apart" as a field (a header's credit), and `PdfParagraphsTest` pins that. This is
   correct, and it stays.
2. **The converter's plain-type title rule needs a blank line or metadata after the credit.**
   `SongHeader.plainTitle` (`libs/chord-sheet/.../convert/SongHeader.kt`):

   ```kotlin
   val creditAt = (first + 1).takeIf {
       named == null && kinds.getOrNull(it) == LineKind.LYRIC && (credit != null ||
           lines[it].text.trim().length < text.length && kinds.getOrNull(it + 1).let { next -> next == LineKind.BLANK || next == LineKind.METADATA })
   }
   var next = (creditAt ?: first) + 1
   while (kinds.getOrNull(next) == LineKind.METADATA) next++
   val structure = kinds.indices.firstOrNull { kinds[it] == LineKind.CHORD || kinds[it] == LineKind.SECTION } ?: return noTitle
   if (kinds.getOrNull(next) !in listOf(LineKind.BLANK, LineKind.CHORD, LineKind.SECTION) || structure !in (first + 1)..(first + 5)) return noTitle
   ```

   With `[Verse 1]` (a `SECTION`) right under "Bob Dylan", `creditAt` is null. `next` is then "Bob Dylan" (a `LYRIC`), so
   the whole rule returns `noTitle`. A one-line title straight over a heading already works (`next` is the `SECTION`);
   only a title with its credit fails.

   The same `.txt` without the blank line fails the same way, so this is the converter's rule, not the PDF reader.
3. **The page model is not involved.** The lines survive into the song as lyrics, so the crop kept them.

### B: a lone title line is cropped away as page clutter

On the web, a dropped text whose first line was a lone title ("Dropped Song") came out as "New song", with the
editor's "Page clutter removed" note. The reproduction's wording is off. A dropped *file* is never cropped: it comes
through `droppedFiles()` with `isPageText = false`. The note appears only for page text: a drop carrying `text/plain`
and no file (`DroppedTexts.wasmJs.kt`), then `PastedSongController.newSongFromText`, then `pageTextImport`.

On that path `PrepareImportUseCaseImpl` crops the page with the shipped model:

```kotlin
val whole = ChordSheetConverter.convert(ChordSheet.ofPlainText(original), String::normalizedToNfc)
...
val cropped = if (file.isPageText && whole != listOf(original)) PageTextCrop.cropped(original, file.pageMarks, pageCropper, logger) else null
cropped?.let(PageTextCrop::converted)?.also { wholePage = whole; croppedPage = it }?.songs ?: whole
```

`PageTextCrop.croppedLines` keeps the model's song lines plus its best title and artist lines (`CropRule.bestLineOf`). A
short first line the model scores under its keep threshold, and does not name as the title, is dropped, so the
converter never sees it. The cause is the model's judgement of one line, which can't be fixed without retraining
(several seeds, Ultimate Guitar must hold). What can be fixed is the rule around the model: `whole`, the conversion of
the uncropped text, already reads that line as the song's title.

## Fix

### A (commit 1): accept a credit followed by a section heading, when it is shaped like a name

In `SongHeader.plainTitle`, let the credit line be followed by a section heading as well, but only where the credit is
shaped like a name:

```kotlin
next == LineKind.BLANK || next == LineKind.METADATA || next == LineKind.SECTION && lines[it].text.trim().isNameShaped()
```

with `isNameShaped()` a private helper: no word of four letters or more starts with a lowercase letter
(`Char.isLowerCase`, so a script without case passes as it does today with a blank line). "Bob Dylan", "The Rolling
Stones", "Crosby, Stills, Nash & Young", "Ludwig van Beethoven", "Florence and the Machine", "Kispál és a Borz" pass;
"That saved a wretch like me" and "gently down the stream" do not. A recognized credit (`credit != null`, "by
Someone") passes as it does now, before this guard.

Why the guard: `kinds` is assigned before the header is read, and a `SECTION` comes from a bracketed heading, a margin
label, or a heading word, the weak ones included (`LineKinds`, `heading.isAmbiguous` still gives `SECTION`). With no
blank line to go by, a song whose first, untagged stanza is two lines, the second shorter, running straight into its
first heading would otherwise be read as a title and an artist. That shape is exactly what a PDF hands the converter
for every song printed without a gap there; lyric lines carry lowercase words, names rarely do. The blank-line case
keeps its rule unchanged (no guard), so nothing that converts today changes.

- Every other guard stays:
  - the credit line is shorter than the title;
  - the title holds no ` - ` name (`named == null`);
  - the structure starts within five lines;
  - the first line is no furniture.
- Do **not** add `CHORD`. Two lyric lines over a chord row ("Hello there / friend / Am C") would then read as a title and
  an artist.
- Update the `plainTitle` KDoc ("either straight away or after a blank line"): a credit straight over a heading counts
  where it reads as a name.

Rejected alternative: making `PdfParagraphs` set the page's first one or two lines apart with a blank line. It touches
every PDF, contradicts its own KDoc and test, and leaves the `.txt` case broken.

### B (commit 2): a crop that drops only the header the converter reads is no crop

At the call site in `PrepareImportUseCaseImpl` (the
`val cropped = if (file.isPageText && whole != listOf(original)) PageTextCrop.cropped(...)` line and the one after it),
or inside `PageTextCrop` with `whole` handed in, skip the crop, so `whole` stands, no whole-page offer is left, and no
note is shown, when all of these hold:

- `whole` is one song (`flatMap(ChordProSplitter::split).singleOrNull()`) whose `{title}` the converter read;
- every printed line the crop dropped (`CroppedLines.withHeader` against the page's lines; use `croppedLines` rather
  than re-deriving it from text) is among the text's first printed lines, at most two of them, directly above the
  first kept line with only blank lines between;
- the dropped lines' trimmed texts are each the value of `whole`'s `{title}`, `{artist}`, or `{subtitle}` (read with
  `ChordProParser.parseMetadata`, comparing after the converter's own header splitting: a title line "Song - Artist"
  yields two values, so compare the line against `title`, `artist`, and `"$title - $artist"`);
- **the crop names no title of its own that `whole` does not**: the cropped conversion (`PageTextCrop.converted`) is one
  song whose `{title}` is blank, or equals one of `whole`'s header values ("Dropped Song / Bob Dylan / [Verse 1]" with
  only the first line dropped: the crop then titles the song "Bob Dylan", which `whole` read as the artist); and
  `CroppedPage.title` is null.

The last condition is what keeps real clutter out. `plainTitle` does **not** refuse a clutter line: any first line
the structure follows within five lines is its title ("Ultimate Guitar", a blank, "Wonderwall", "Oasis", "[Intro]"
gives `whole` the title "Ultimate Guitar"). There the crop drops only that top line, and without this condition the
rule would bring it back as the title and push "Wonderwall" and "Oasis" into the lyrics. With it, the crop's own title
("Wonderwall", read by the converter from the kept lines or named by the model) wins and the crop stands.

Left as is, and named in the `importing/CLAUDE.md` sentence: one or two clutter lines over a song that has no title in
the text at all (a selection copied with a site's name over it) now become its title instead of "New song" with the
clutter note. A full web page also drops its trailing clutter (footer, comments), so the rule never fires there; an
Ultimate Guitar page drops far more than two top lines.

Weaker alternative, not recommended: always put back the one or two printed lines heading the first kept line, and let
the converter decide. A top clutter line the converter titles (most of them, see above) would come back as the title.

Update `importing/CLAUDE.md`'s paragraph on cropping a page's text: a crop that leaves out only the header the
converter reads, and finds no other title, converts whole.

### Corpus check (both parts)

Score the importer by hand before and after with `ImportCorpusTest` (and `PageCorpusTest` for B), with
`campfire.importCorpus` from `local.properties` (`-P` in a worktree). No document's score may fall, and Ultimate
Guitar's must hold. Where A lowers a song that opens with two sung lines, the second shorter, straight into its first
heading (a rare untagged pickup), weigh it against the gain and report it in the commit message.

## Tests

- **A, `ChordSheetConverterTest`** (`libs/chord-sheet` `commonTest`, beside *a title and its credit and a blank line
  before the chords* and *a lyrics-only paste with headings gets its title*):
  - `convert("Blowin in the Wind\nBob Dylan\n[Verse 1]\nG    C\nHow many roads")` starts with
    `{title: Blowin in the Wind}\n{artist: Bob Dylan}` and its first section is `Verse 1`. Run once without the fix and
    see it fail.
  - Near miss, a chord row: a first line, a shorter line, then a chord row (no heading, no blank) gets no title.
  - Near miss, a stanza: `"Amazing grace, how sweet the sound\nThat saved a wretch like me\n[Chorus]\nG  C\nI once was lost"`
    gets no title and keeps both lines as lyrics.

  No PDF is needed. Plain text without the blank line is exactly what the PDF reader hands the converter.
- **A, optional end-to-end, `PdfTextExtractorTest`** (`data/formats`): build the page with `PdfTestWriter`, as
  `PdfParagraphsTest.read` does: title, then artist at a 12pt step, then `[Verse 1]` at 24pt, then chord and lyric rows.
  Extract it, convert it, and assert the title and artist.
- **B, `PrepareImportUseCaseImplTest`** (beside *a page's clutter is left out of its song and the whole page is kept
  for the editor*):
  - With `FakePageCropper(songLinesOf = { songLines(2, 3, 4, 5) })` over the page text
    `"Dropped Song\n\n[Verse 1]\nG   C\nSome lyric\nmore lyric"` and `isPageText = true`, the song's title is
    "Dropped Song" and no whole-page offer is left. Run once without the fix and see it fail.
  - Near miss, clutter over a titled song: `"Ultimate Guitar\n\nWonderwall\nOasis\n[Intro]\nEm7  G\nToday is gonna be"`
    with the cropper keeping lines 2 onwards: the title is "Wonderwall", the crop stands, and the whole-page offer is
    left.
  - Near miss, more dropped: the same text as the first with a trailing clutter line the crop drops stays cropped.
