<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Take a sheet for one that leaves its verses unlabelled only from a loose chorded paragraph a blank line ends

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all
**Files:**
`libs/chord-sheet/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/convert/SongStructure.kt`,
`libs/chord-sheet/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/convert/SongStructureTest.kt`,
`libs/chord-sheet/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/convert/CLAUDE.md`
**Challenged:** sound

## Problem

Commit 79fdea209 ("End an imported section at its paragraph in a chord sheet that leaves its verses unlabelled.") made
`SongStructure.Builder` remember any chorded lyric sung outside a section:

```kotlin
fun addLyric(line: String, continues: Boolean, isChorded: Boolean) {
    …
    if (isChorded && section == null && run == null) hasLooseVerse = true
}
…
fun open(type: String, label: String) {
    openSection(type, label)
    sections.opened()
    isParagraph = hasLooseVerse
}
…
/** Ends a section that names its paragraph alone at the blank line ending that paragraph. */
fun closeParagraph() {
    if (isParagraph && run == null && section?.lines?.any { it is Line.Lyric || it is Line.Chords } == true) closeSection()
}
```

and `LineKind.BLANK -> { closeNumbered(); closeParagraph(); add(Line.Blank) }`. `hasLooseVerse` is never reset, and one
line sets it. So a sheet that labels its sections, Ultimate Guitar style, with a single pickup line under a chord row
before its first heading:

```
    G
Oh,
[Verse 1]
G         C
First line here
G         C
Second line here

G         C
Third line here

[Chorus]
…
```

ends `[Verse 1]` at its first blank line and leaves `Third line here` loose, against the package `CLAUDE.md`'s rule
("one labelling its first verse too keeps a section to the next heading"). Verified by reading the state machine: the
pickup is merged by the `LineKind.CHORD` branch through `addLyric(…, isChorded = true)` with no section open, which
sets the flag; `[Verse 1]` opens with `isParagraph = true`; the first blank closes it. The same happens after any other
chorded lyric outside a section anywhere earlier in the song (a lyric after an instrumental section that a lyric
closes, after a numbered verse a blank line closed, or under a heading written as a comment).

The commit's own tests (`SongStructureTest`):

- `a heading in a sheet that leaves its verses unlabelled names only the paragraph under it`:
  `"G     C\nFirst verse here\n\nChorus:\nD     G\nSing the chorus\n\nG     C\nSecond verse here"` — the loose verse is
  ONE lyric line, ended by a blank line before the heading.
- `a heading in a sheet labelling its first verse too holds every paragraph up to the next heading`.

Side note, also verified: `closeParagraph`'s `section?.lines?.any { … }` rescans the open section at every blank line.
A section that has no lyric or chords yet (a heading followed by a long run of blank lines) keeps `isParagraph` and
grows by one `Line.Blank` per blank, so k blank lines cost k²/2 checks. Blank runs are not collapsed before
`SongStructure` (`ChordSheetConverter.singleSpaced` drops them only on a page with no two adjacent lines), so a pasted
text with a heading and hundreds of thousands of empty lines is quadratic.

## Fix

Options:

- **(a) Recommended: the flag only from a loose chorded paragraph that a blank line ends.** A verse the sheet leaves
  unlabelled is a paragraph of its own; a pickup sung straight into the first heading is not. Keeps both of the
  commit's tests (its loose verse is one line, but a blank line ends it), and restores the old reading for a labelled
  sheet whose only loose lines run into a heading.
- (b) The flag only from a loose chorded paragraph of two or more lyric lines ending in a blank line. Stricter, but
  fails the commit's first test (one line), which would have to change; no reason found to need it over (a).
- (c) Reset the flag for the sheet once a labelled section holds a blank line followed by more chorded lines before the
  next heading. Needs lookahead past the blank line, which is exactly where `closeParagraph` has already closed the
  section; more state for the same effect in the cases above.

For (a), in `SongStructure.Builder`:

1. Add `private var isLooseParagraphChorded = false` (KDoc: a chorded lyric was sung outside any section since the last
   blank line or heading).
2. In `addLyric`, set it instead of `hasLooseVerse`:
   `if (isChorded && section == null && run == null) isLooseParagraphChorded = true`.
3. A new `fun endParagraph()` called in the `LineKind.BLANK` branch before `closeParagraph()`:
   `if (isLooseParagraphChorded && section == null && run == null) hasLooseVerse = true; isLooseParagraphChorded = false`.
4. In `openSection` (every heading, number, unlabelled chorus, and instrumental passes through it), reset
   `isLooseParagraphChorded = false`, so lines running straight into a heading never count.
5. Update the KDoc of `hasLooseVerse` ("a paragraph of lyrics under a chord row, sung outside any section and ended by a
   blank line") and the package `CLAUDE.md` bullet "A sheet that leaves its verses unlabelled (a lyric under a chord row
   sung outside any section)…": "(a paragraph of lyrics under a chord row, sung outside any section and ended by a blank
   line; a pickup sung straight into the first heading is none)".

And the side note, in the same plan: replace the rescan with a flag. Add `private var sectionHasText = false`, set in
`add(line)` when `run == null && section != null && (line is Line.Lyric || line is Line.Chords)` (also in `addLyric`'s
`continues` branch, which replaces a lyric with a lyric, so nothing changes there), reset in `openSection` and
`closeSection`, and make `closeParagraph` read
`if (isParagraph && run == null && sectionHasText) closeSection()`. Check that every place a `Line.Lyric` or
`Line.Chords` enters `section.lines` goes through `add` (today: `add` and `addLyric`'s replacement; `closeBeforeBlanks`
only removes blanks).

This changes how ordinary labelled sheets are sectioned, so run both private corpora before and after, from a worktree:
`./gradlew :data:source:local:implementation:desktopTest --tests '*ImportCorpusTest' -Pcampfire.importCorpus=<path>`
(read `report.txt`) and `./gradlew :domain:implementation:desktopTest --tests '*PageCorpusTest'
-Pcampfire.pageCorpus=<path>`; revert if either score falls (Ultimate Guitar style pages must never regress).

## Tests

In `SongStructureTest`, next to the commit's two tests (both must still pass unchanged):

```kotlin
    @Test
    fun `a pickup sung straight into the first heading leaves its section to the next heading`() {
        val sheet = "    G\nOh,\n[Verse 1]\nG         C\nFirst line here\nG         C\nSecond line here\n\nG         C\nThird line here\n\n[Chorus]\nD     G\nSing the chorus"
        val result = ChordSheetConverter.convert(ChordSheet.ofPlainText(sheet), guessesTitle = false).single()
        assertTrue(
            "{start_of_verse: Verse 1}\n[G]First line [C]here\n[G]Second line [C]here\n\n[G]Third line [C]here\n{end_of_verse}" in result,
            result,
        )
    }

    @Test
    fun `a heading over a long run of blank lines takes time in proportion to them`() {
        assertTakesTimeInProportion(
            wholeSize = 200_000,
            inputOf = { size -> "G     C\nFirst verse here\n\nChorus:\n" + "\n".repeat(size) + "D     G\nSing the chorus" },
        ) { ChordSheetConverter.convert(ChordSheet.ofPlainText(it), guessesTitle = false) }
    }
```

Adjust the first test's expected chord placement to what the converter writes for those columns (the point is the
section holding all three lines up to `{end_of_verse}`), not the section rule. If the second test still fails once
`sectionHasText` is in, sample the stack: another per-blank scan elsewhere in the conversion is fixed in the same commit
if small, else the test is lowered to `SongStructure`'s own input and the other scan reported.
