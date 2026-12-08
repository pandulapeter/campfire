# Write down for step 10 why a section's groove cannot be a line before its grid as built, and pin what a start line keeps

**Kind:** format question for step 10, and one test  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `documentation/plans/backing-track.md` (step 10, one paragraph),
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/grid/ChordProGridSectionsTest.kt`,
`libs/chordpro/src/commonTest/kotlin/com/pandulapeter/campfire/chordpro/backing/ChordProBackingStyleNameTest.kt`

**Challenged:** amended — cut down to a paragraph in step 10 and the pinning tests. The format is not settled here
and needs no owner's decision now: nothing reads a section's groove before step 10, no release ships before it, and
the attribute form does not settle the question alone (a section's `{tempo}` and `{time}` stay body directives, so
step 10 must decide what a section edit carries either way). No `CLAUDE.md` names a format that is not built.

Same lane as plans 10, 12, 13, and 14 (`ChordProGridSectionsTest.kt`), in the order 12, 13, 14, 11, 10: after plan 14,
which changes `GridSectionLabels.directiveOf`, the function the test below leans on.

## Problem

Step 10 of `documentation/plans/backing-track.md` ("Every section its own groove: the arranger") plans a section's
groove as a body directive before its grid:

> a `{x_campfire_backing: <name>}` before a grid switches the groove from that section on, a `{tempo}` or `{time}`
> there its tempo and meter … On the chart part a section's sheet gains **Groove** (the picker, "As before" the
> default, removing the directive)

Three things built in steps 2 and 8 contradict that format:

1. **The style picker deletes every such line.** `ChordProBacking.withStyleName`
   (`libs/chordpro/src/commonMain/kotlin/com/pandulapeter/campfire/chordpro/backing/ChordProBacking.kt`) rewrites the
   first `{x_campfire_backing}` line of the whole text and takes out every other one:

   ```kotlin
   if (directive == null || !isStyleName(directive)) {
       kept += line
   } else if (typed != null && !hasWritten) {
       kept += if (styleNameOn(directive) == typed) line else newLine
       hasWritten = true
   }
   ```

   (a line that is a style name and not the first is not kept). `withStyleRenamed` and `withoutStyle` end in
   `withStyleName` too where the played style is the one renamed or removed, so renaming the song's groove renames
   every section's line to it and removing it removes every section's line, whatever groove they name. The readers
   take only the first: `styleNameOf` is `metadata.custom[BACKING]?.firstNotNullOfOrNull { … }`.
2. **A section's edits leave such a line behind.** `withSectionMoved` swaps the grids' own lines only ("whatever stands
   between two grids … stays where it is"), so a directive before a grid stays in its place and the moved section
   loses its groove while the one now after the directive gains it. `withSectionDuplicated` copies `span.start..span.end`
   only, so the copy plays "as before", i.e. the groove of the section before it. `withSectionRemoved` leaves the
   directive to switch the next section's groove.
3. **Nothing else keys a section.** A grid's environment number changes with every add, move, and remove; a label is
   free text in the player's language, and Duplicate copies it.

Whether it matters for released files: no release ships until steps 8 to 10 all land ("No release ships until the
feature is whole", the plan's introduction; the format exists in no tag, `5.8.2` included). So no released reader will
ever meet a per-section groove it erases, and the forward-compatibility half of the finding (`backing/CLAUDE.md`, "an
app never rewrites what it cannot fully read") is moot today. What is left is the format question itself: step 10 as
written would have to rewrite `withStyleName` and teach every section edit to carry a line that is not part of the
grid. It is step 10's to answer; what costs nothing now is writing the contradictions down where step 10 will read
them, and pinning that a start line's unknown attributes survive every edit.

## Fix

Nothing in the code. Step 10 keeps its design open; this plan only makes sure step 10 starts from the three
contradictions above rather than finding them while building, and pins the one guarantee any answer builds on.

1. In `documentation/plans/backing-track.md`, step 10's arranger bullet, after "what a song's `{x_campfire_backing}`
   after its first grid means in a reader before this step": add a paragraph, marked **to settle first in this step**,
   saying:
   - what is built contradicts a body directive: `withStyleName` (and `withStyleRenamed`, `withoutStyle` through it)
     keeps one `{x_campfire_backing}` line of the whole text and takes out every other; `withSectionMoved`,
     `withSectionDuplicated`, and `withSectionRemoved` carry a grid's own lines only, so a directive before a grid
     stays behind and changes hands;
   - the candidate: the section's groove as an attribute of its own start line
     (`{start_of_grid: label="Chorus" x_campfire_backing="Funk"}`), which every section edit already carries and
     `withStyleName` never sees (pinned by this plan's tests); in keeping with the style line, whose value is
     attributes too (`{x_campfire_style: name="…" time="…"}`), though unlike it on a standard directive, which a
     program that does not read attributes shows whole as the section's label (as it shows `label="Chorus"` today);
   - what the candidate leaves open: `{tempo}` and `{time}` are standard directives and cannot move into the start
     line, so a section's tempo and meter stay lines before its grid, which Move, Duplicate, and Remove leave behind
     exactly as they would a groove directive. If step 10 teaches the section edits to carry the directives standing
     directly before a start line, the body directive works as planned and only `withStyleName` needs limiting to the
     lines before the first grid; if it does not, the attribute solves the groove alone. One rule for all three is the
     thing to decide, with the owner;
   - to check then, not guessed now: whether ChordPro's reference implementation takes an unknown attribute on
     `{start_of_grid}` silently (run the CLI over a three-line sample), and what a section without the attribute
     plays (the song's groove, so a reorder changes the order alone, or the groove before it).
2. No change to `backing/CLAUDE.md` or `grid/CLAUDE.md`: the first says its names "are stored values, written into
   the user's files", which a format still undecided is not, and the second already says a relabel keeps the start
   line's attributes.

## Tests

In `ChordProGridSectionsTest`, one test, of unknown attributes in general (the name is only an example): a chart of
three grids whose middle start line is `{start_of_grid: label="Chorus" x_campfire_backing="Funk"}` keeps that
attribute, byte for byte, through `withLabel` (relabelled to "Refrain":
`{start_of_grid: label="Refrain" x_campfire_backing="Funk"}`), `withPasses`, `withBarAppended`,
`withSectionDuplicated` (both copies carry it), `withSectionMoved` (it moves with its grid), and `withSectionRemoved`
of another section; and `sectionsOf` still reads its label.

In `ChordProBackingStyleNameTest`: the same start line survives `withStyleName(text, "Rock")`,
`withStyleName(text, null)`, `withStyleRenamed`, and `withoutStyle`.

These pin today's behaviour; if one fails, that is a defect to fix in its own commit before the test's.
