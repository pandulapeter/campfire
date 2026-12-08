# Keep each chart section's state with the section, so that its bars do not slide after a move

**Kind:** bug (incidental animation)  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `…/chart/BackingChordLane.kt` (the `ReorderableColumn`), `…/backing/BackingChordLaneHost.kt`,
a new `…/chart/SectionSlots.kt`, `presentation/song-view/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/chart/SectionSlotsTest.kt` (new),
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingSectionDragTest.kt`
(plan 22's file; create it if this plan runs first), `…/chart/CLAUDE.md`

(`…/backing/` is `presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/`, `…/chart/`
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/chart/`.)

**Challenged:** amended, not dropped — the code does prove a visible slide: the library's slots are positional, every
bar and each section's Add bar button carry `animatePlacement` (whose own KDoc rules it out for reused items), and two
sections of unequal bar counts (an Intro of two bars, a Verse of four) put their Add bar buttons at different places,
so after any move both buttons travel across their rows. The fix is cut down: identities that follow a section
through every edit (a three-pass matching and a key holder) buy nothing inside a positional slot, which can only be
kept or made again; one number per place, raised when a section that stood elsewhere arrives in it, does the same.

One lane with plans 21 and 22, after them (22 and this plan both edit the `ReorderableColumn` call in
`BackingChordLane.kt`; all three change `BackingChordLaneHost`).

## Problem

The library's column composes its items by position, with no keys (`ReorderableList.kt` in the 3.1.0 sources jar):

```kotlin
val reorderableListState = remember(list, spacing) { ReorderableListState(list.size, … ) }
Column(…) {
    list.forEachIndexed { i, item ->
        …
        ReorderableColumnScope(state = reorderableListState, index = i, isAnimating = isAnimating, scope = this)
            .content(i, item, isDragging)
    }
}
```

So after any edit that changes which section stands at an index (a drag's drop, Move up or Move down in the section
sheet, Duplicate, Remove, Add section, or the Undo of any of them), slot `i` keeps its nodes and its remembered state
and is handed another section. In the lane (`BackingChordLane.kt`, `SectionBars`; `LaneBar.kt` after the split) every
bar carries

```kotlin
val placement = Modifier.animatePlacement(MaterialTheme.motionScheme.defaultSpatialSpec())
```

and `animatePlacement` (`ui/components/PlacementAnimation.kt`) animates a node from where its parent last placed it to
where it places it now. A slot's `FlowRow` now lays out the other section's bars: wherever their widths differ (bars are
as wide as their names, `laneBarLayoutOf`: "G" against "Cmaj7/G", halves, parts) or they wrap differently, the reused
bar nodes **slide** from the old section's places to the new one's. The same reuse moves `SectionName`'s
`animateColorAsState` (the lit head fading out on a section that was never lit) and `DraggedSection`'s
`animateDpAsState` elevation to whichever section now holds the slot.

The user did not cause those slides: the section moved, its bars did not. That is an incidental animation, which the
UI rules forbid (`presentation/CLAUDE.md`: a change the user caused is animated; nothing else). Not visible in the
starting draft (one section) nor between sections laid out alike; visible wherever two sections differ in their bars'
count or widths, the Add bar button after a section's last bar above all.

(`DraggedSection`'s lift is not a part of this: the library clears `isDragging` when the finger lets go and calls
`onSettle` only once its own settle animation has ended, so the shadow has faded on the right section by then.)

## Fix

Make a place's content again when a section that stood at another place arrives in it, and keep it when its own
section is edited where it stands (so Add bar, Remove bar, a chord picked, and a transposition keep their bars'
animations). Making it again is what is wanted: the library has already animated the dropped section to its place, so
the new content placed at once is the right first frame.

1. **`SectionSlots.kt`**: one pure function, and nothing else:

   ```kotlin
   /**
    * For each place of [sections], a number that is raised when a section that stood at another place of [previous]
    * arrives in it, and kept ([generations], 0 for a new place) while the place holds its own section, edited or not.
    * Sections are compared without their `environment`, which only says where in the text they stand.
    */
   internal fun slotGenerationsOf(previous: List<GridSection>, generations: List<Int>, sections: List<GridSection>): List<Int>
   ```

   Place `i` is raised where `sections[i]` is not `previous[i]` (compared as `it.copy(environment = 0)`;
   `GridLaneBar.line` is the row within the grid, so a moved section compares equal) but is one of `previous`. So:
   a move, a duplicate, and a removal raise every place whose section came from another; a section edited in place is
   not among the previous ones and keeps its place's number; two equal sections changing places raise nothing, and
   nothing of them differs on screen. A place raised though nothing moved (a bar edited into the likeness of another
   section) only loses that one edit's slide.
2. **`BackingChordLaneHost`**: the previous sections and numbers in one remembered plain holder (not a state), read and
   replaced in `val generations = remember(lane) { … }`, passed to `BackingChordLane`. An Undo or a Redo needs nothing
   of its own: it is a new lane like any other.
3. **`BackingChordLane`**: inside `ReorderableItem { … }`, wrap the content in
   `key(generations[index]) { DraggedSection(…) { … } }`, leaving `ReorderableItem`'s own box (its measured interval
   and its translation) to the slot. With plan 22 landed, the handles' coordinate holders and detectors are
   remembered inside this `key`, so a place made again gets new ones.

In `…/chart/CLAUDE.md`, add: a place whose section came from another place is composed again, so
a moved section's bars and its Add bar button never slide (`slotGenerationsOf`); a section edited where it stands keeps
its bars' animations.

## Tests

- `SectionSlotsTest` (unit): a move raises the places between the two, both included, and no other; a removal raises
  its place and those after it; a duplicate raises the places after the original; a bar added to a section, and every section
  transposed at once, raise nothing; two equal sections changing places raise nothing.
- A UI test in `BackingSectionDragTest.kt`: a draft of an Intro of two bars and a Verse of four (their Add bar buttons
  stand at different places); open the first section's sheet, press Move down, with `mainClock.autoAdvance` off step
  one frame after the write lands, and assert the new first section's Add bar button already stands at its settled
  bounds (the bounds read again after `waitForIdle()` are the same). Run it once without the fix and see it fail (in
  the lane report only).
