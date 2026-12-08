# Pin the chart's section edits and the pattern length with tests

**Kind:** tests  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingSectionsTest.kt` (new),
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingFlowTest.kt` (the
pattern length, beside the grid's other tests),
`presentation/feature-backing/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/ChordLaneTest.kt`,
and, only if a test exposes a defect, the file that defect is in (its own commit first)
**Challenged:** sound — every helper and string it names exists; the test files are as described (`BackingSectionsTest.kt` is not yet there). `SectionSheetHost`'s `removed`, `onMoved`, and the drag comment now sit in `BackingChordLaneHost.kt` and `BackingChordLane.kt`, the latter being split into `SectionHead.kt`, `LaneBar.kt`, and `AddSectionButton.kt` by another agent (the handle's description string is already in `SectionHead.kt`).

Tests only. No test is `@Ignore`d: one that fails on a real defect gets the defect fixed in its own commit before the
test's; a defect that cannot be fixed stops the plan and goes to the owner.

## Problem

Verified against `tools/screenshots/src/test/kotlin/…/ui/screens/backing/` (`BackingFlowTest.kt`,
`BackingSectionNameTest.kt`) and the module's `commonTest` at the reviewed commit. Untested:

- **The section sheet's Move up and Move down** (`BackingChordLaneHost.kt`'s `SectionSheetHost`: "The sheet of the
  section … which follows the section when it is moved (`onMoved`)"): nothing checks the order written or that the
  sheet stays on the moved section.
- **A section's sheet sliding out after Remove**, showing the section as it was (`SectionSheetHost`'s `removed`); the
  bar's and the track's sheets have such tests (`the last bar’s sheet slides out after its removal`, `a removed
  track’s sheet slides out showing that track`), the section's has none.
- **A section dragged** is one edit and one Undo step (`BackingChordLane.kt`: "the move is written once it is dropped,
  so one drag is one edit"). Plan 22 adds a long drag that scrolls the page; a short one, which needs no scrolling and
  holds today, is not pinned.
- **Add section** from its dropdown: a kind's name as the label, four bars of the chord the lane ends on
  (`ChordLane.withSectionAdded`; the lane's unit test covers the text, no UI test covers the dropdown).
- **The pattern-length pill** (`StepGridFooter.kt`, `Res.string.backing_pattern_length`): its dropdown offers 1, 2, 4,
  and 8 bars, the current one marked; a pick lengthens the grid and is undoable. `StepGridTrackEditsTest` covers
  `withPatternBars`, nothing covers the pill.
- **`ChordLane`'s index mapping** for `withSectionDuplicated`, `withPasses`, and `withLabel`
  (`ChordLane.kt`: `sections.getOrNull(section)?.let { ChordProGridSections.withPasses(text, it.environment, passes) }`):
  the lane's index is mapped to the grid's `environment`, which differ wherever `chordLaneOf` filters a grid out
  (`.filter { it.bars.isNotEmpty() }`: a strum-only grid has no written bar); only `:libs:chordpro`'s writer is tested,
  by environment. (`withSectionMoved`'s mapping is plan 03's.)

Left out on purpose: each part's own Edit / Preview choice and Split only on an expanded window. The planned Visual /
Text toggle (`documentation/plans/backing-track.md`, step 8, "One toggle for the page") replaces the per-part panes, so
tests of them would be deleted with it.

## Fix

Add the tests below. Write strings from the resources (`string(Res.string.…)`), never typed English; assert what is
on screen or in the stored draft (`storedPreferences()["backingDraft"]`), never view model fields
(`tools/screenshots/CLAUDE.md`). Start each from a draft of its own through `extraPreferences` (`backingDraft`), with
labelled grids (`{start_of_grid: label="…"}`, labels read from the section kinds' strings).

## Tests

`BackingSectionsTest.kt` (new, `runAppTest`, the phone window):

1. **`a section moved in its sheet takes the sheet along`**: three sections; open the second's sheet, press Move up
   (`Res.string.setlists_move_up`); the sheet's title is still that section's name, Move up is now disabled, the
   headings read second, first, third, and the stored draft writes them so. Press Move down; back as it was. Undo
   (the pill's button) twice restores the order step by step.
2. **`a removed section’s sheet slides out showing that section`**: two sections; open the second's sheet, press
   Remove (`SheetRemoveButton`); while the sheet animates out (`mainClock.autoAdvance` off, a few frames), its title is
   still the removed section's name; once idle the sheet is gone, one section is left, and its sheet offers no Remove.
3. **`a section dragged one place is one edit`**: two sections; drag the second's handle
   (`Res.string.backing_reorder_sections`) above the first with `performTouchInput { down; moveBy; up }` in steps;
   the headings swap, the stored draft writes them swapped, and one Undo restores both. (Plan 22's long drag
   extends this; keep both.)
4. **`Add section offers the kinds and adds four bars of the last chord`**: from the starting draft, press Add section
   (`Res.string.backing_add_section`), pick the Chorus kind's name; a heading of that name follows the first section,
   and the stored draft has a grid labelled so with four bars of the chord the lane ended on (`G` in the starting
   grid). Undo removes it.

In `BackingFlowTest.kt`:

5. **`the pattern length pill offers one two four or eight bars and is undone`**: open the pill
   (`Res.string.backing_pattern_length`); four entries, the current (1) marked; pick 2: a step of bar 2 exists
   (`step(..., number = stepsPerBar + 1)`), the pill names 2, and the stored draft's tracks hold two bars; Undo: back
   to one bar.

In `ChordLaneTest.kt` (unit):

6. **The lane's index reaches the right grid** for `withSectionDuplicated`, `withPasses`, and `withLabel`, over plan
   03's text (an Intro `| A |`, a strum-only grid `|S d u d u |` with no chord line, which the lane leaves out, and a
   Verse `| D |`), so the Verse is lane index 1 but environment 2. Each test edits lane index 1 and asserts the whole
   text after it: the Verse is the grid duplicated, repeated (`withPasses(text, 1, 2)`), or relabelled, and the
   strum-only grid and the Intro are unchanged. `withSectionMoved` is plan 03's (it found a real defect there, its
   offset counted over the hidden grids) and is not tested here; write these after plan 03 if both are in one lane, so
   the shared fixture is defined once.

Each new UI test runs on every push like the rest (`tools/screenshots`' "Rules for flows").
