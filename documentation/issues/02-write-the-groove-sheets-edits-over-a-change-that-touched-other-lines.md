<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Write the groove sheet's edits over a change made meanwhile where the two touched different lines

**Kind:** bug (announced data loss) · **Severity:** medium · **Platforms:** all
**Files:** `presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/SongGrooveWrite.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/SongGrooveMerge.kt` (new),
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/SongSectionGrooves.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/CLAUDE.md`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/SongGrooveWriteTest.kt`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/SongGrooveMergeTest.kt` (new)
**Challenged:** amended — a line merge can join two disjoint changes into a file naming a groove it no longer holds (the
sheet renames or removes a groove while the other side adds a line naming it elsewhere) or holding two grooves of one
name, so a merged text is now also checked by groove (`isMergeSound`) and falls back to `FileChanged` where it fails;
plan 01's `saved == file` rule is a `Write(saved)`, referred to as such.

Follows plan 01, which changes `SongGrooveWriter` to a suspending write and adds `saved == file -> Write(saved)` to
`songGrooveWriteOf`; apply this one on top of it.

## Problem

Song details' groove sheet edits the song's grooves in a draft of its own and writes them as it closes (or on the app's
pause). Where the song's file changed in the meantime, every edit of the sheet is dropped
(`presentation/music/.../backing/SongGrooveWrite.kt`, `songGrooveWriteOf`):

```kotlin
if (draft == openedText) return SongGrooveWrite.Unchanged
val saved = SongBackingText.savedTextOf(draft, builtIns, copies)
return when {
    saved == fileText -> SongGrooveWrite.Unchanged
    file != fileText -> SongGrooveWrite.FileChanged
    else -> SongGrooveWrite.Write(saved)
}
```

`FileChanged` becomes `Message.SongGrooveNotWritten` ("The song changed while its groove was edited, so your changes were
not saved."). Any change to the file counts: Google Drive's 30-second poll or Dropbox's long poll bringing a one-word
lyric fix made on another device, a tempo set elsewhere, anything. The player has built a groove step by step in the
sheet and loses all of it, though nothing they edited was touched. The rule exists so that a change made meanwhile is
never written over, which a merge of disjoint changes keeps.

(After plan 01, the app's own pause write no longer triggers this; what is left is a real change from outside, rare but
the more costly the longer the sheet was open.)

**Decision needed:** when the song changed underneath an open groove sheet, should the sheet's edits be written where
they touch other lines than the change did (a), offered to be kept as library grooves (b), or still dropped (c)?

## Fix

Options:

- **(a) Merge disjoint changes, else today's message (recommended).** A line-level three-way merge of the file as the
  sheet last wrote or read it (`fileText`, the base), the sheet's text (`saved`, ours), and the file now (`file`,
  theirs): where no line the sheet changed is changed, or stands next to one changed, by the other change, both are
  kept; anything else is today's `FileChanged`. The sheet's edits are groove blocks at the top and groove lines in the
  sections it named, so a lyric fix, a tempo, or a section added elsewhere merges; a change to the same groove or the
  same section line asks nothing and keeps today's message. Pure, unit-tested, about 60 lines, no new string.
- **(b) Keep the rule, rescue through the snackbar.** The message gets an action, Keep as library grooves, saving each
  groove the sheet edited as a library groove (`useCases.saveGroove`), so the work is not lost though the song is not
  changed. A new string in all 15 locales, a message with an action, and the player then has to re-pick the groove for
  the song by hand.
- **(c) Leave as is.** The case needs an outside change to the same song while the sheet is open.

Option (a), to be carried out as is:

1. New `SongGrooveMerge.kt` in `ui/backing`, one internal function and its private helpers:

   ```kotlin
   /**
    * [theirs] with the changes [ours] made to [base] made too, line by line: null where a line one of them changed is
    * changed by the other, or stands next to one it changed (two insertions at one place included), whose order
    * nothing decides.
    */
   internal fun linesMerged(base: String, ours: String, theirs: String): String?
   ```

   - Split all three at `\n` (a `\r` stays in its line, so CRLF files compare as written).
   - `hunksOf(base, changed)`: drop the common prefix and suffix of lines; diff the middles by a longest-common-subsequence
     table (`IntArray` rows); walk it into hunks `(start, end, lines)`: base lines `[start, end)` replaced by `lines`
     (an insertion has `start == end`). Where the middles' product passes 4,000,000 cells, the whole middle is one hunk
     (conservative: it then overlaps anything in it).
   - Conflict where any hunk of ours and any of theirs satisfy `a.start <= b.end && b.start <= a.end` (touching counts).
   - Else apply every hunk of both, in base order, and join with `\n`.

   A line merge alone is not enough, since grooves are named across lines: the sheet renaming groove `A` to `B`
   (`withGrooveRenamed`: its block's start line and every line naming it) or removing it, while the other side adds a
   section's `{x_campfire_groove: A}` far from any of those lines, merges into a file naming `A`, which it no longer
   holds, so that section silently plays something else; two sides each adding a block of one name at different places
   merge into a file holding two. So, beside it:

   ```kotlin
   /**
    * Whether [merged] names and holds its grooves as soundly as [ours] and [theirs] do: no groove named and not held, and
    * no name held twice, that neither of them already had (a built-in named by its id counts the same on every side).
    */
   internal fun isMergeSound(merged: String, ours: String, theirs: String): Boolean
   ```

   For a text, its unresolved names are `BackingDraftReading(text).referencedGrooves` minus its `heldGrooves`' names,
   and its doubled names the `heldGrooves` names held more than once; sound where `merged`'s unresolved names are all
   among `ours`' or `theirs`', and its doubled names likewise. Read only on the merge path (three readings, a rare write).

2. `songGrooveWriteOf`: replace `file != fileText -> SongGrooveWrite.FileChanged` with
   `file != fileText -> linesMerged(base = fileText, ours = saved, theirs = file)?.takeIf { isMergeSound(it, ours = saved, theirs = file) }?.let { SongGrooveWrite.Write(it, isMerged = true) } ?: SongGrooveWrite.FileChanged`,
   keeping plan 01's `saved == file -> Write(saved)` before it. `SongGrooveWrite.Write` gets `val isMerged: Boolean` (the
   two other constructions pass `false`); `songGrooveOutcomeOf` maps a merged write to
   `SongGrooveOutcome.Written(text, breadcrumb = "Song groove sheet written over a change made meanwhile")` (give
   `Written` the breadcrumb as a parameter, or a second `data class` that `SongSectionGrooves.writeEdited` treats as
   `Written`; whichever keeps `SongSectionGrooves` unchanged but for the `when`). The text written becomes the next
   baseline as any write's (plan 01).
3. KDoc: `songGrooveWriteOf` and `SongGrooveWrite.FileChanged` ("the file changed meanwhile in a line the sheet changed,
   or next to one, or so that the two together would name a groove neither holds"), `SongSectionGrooves.writeEdited`.
4. `ui/backing/CLAUDE.md`, "A song's groove sheet": "nothing and a message (`SongGrooveNotWritten`, …) where the file no
   longer holds that text or is gone" → "where the file changed meanwhile in or next to a line the sheet changed
   (`linesMerged`, tested), or so that the merge would name a groove it does not hold or hold one twice (`isMergeSound`), or is gone; a change elsewhere is kept, the sheet's written over it".

## Tests

- New `SongGrooveMergeTest`: a lyric line changed far from a groove block the sheet edited merges with both; a tempo
  line changed in the header while the sheet added a groove line inside a grid merges; the same track line changed by
  both is null; an insertion by each at the same place is null; a change on the line right after one the sheet changed is
  null; a CRLF file keeps its `\r`; identical changes on both sides (ours == theirs) — whatever the function answers, the
  write is already `Write(saved)` through plan 01's `saved == file`, so assert only that it is not a garbled text.
- `SongGrooveMergeTest`, `isMergeSound`: ours renames a groove (`withGrooveRenamed`), theirs adds a section's groove line
  naming the old name far from every line ours changed: `linesMerged` answers a text and `isMergeSound` false, so
  `songGrooveWriteOf` answers `FileChanged`; the same with ours removing the groove; each side adding a block of one
  new name at different places: false; a lyric fix on one side and a step toggled on the other: true.
- `SongGrooveWriteTest`: `an edited groove over a file that changed meanwhile writes nothing` appends
  `{comment: synced}` at the file's end, which now merges: rename it to `an edited groove over a file changed elsewhere
  is written with that change` asserting a `Write` with `isMerged` holding both, and add `an edited groove over a file
  that changed the same groove writes nothing` (the other side edits the edited track's line) asserting `FileChanged`.

Run `./gradlew :presentation:music:desktopTest`.
