# Scroll the Backing page while a lifted section is held near its top or bottom edge

**Kind:** bug (usability)  ·  **Severity:** medium  ·  **Platforms:** all (touch above all)
**Files:** `…/backing/BackingChordLane.kt` (the `ReorderableColumn`'s handles), a new `…/backing/SectionDragScroll.kt`,
`…/backing/BackingScreen.kt`, `…/backing/BackingChartPart.kt`, `…/backing/BackingChordLaneHost.kt`,
`…/backing/CLAUDE.md` ("The chord lane"),
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingSectionDragTest.kt` (new)

(`…/backing/` is `presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/`.)

**Challenged:** amended — (1) the lifted section is moved by what the page scrolled in the same frame callback that
scrolls it (`scrollBy`'s consumed distance), not by a `snapshotFlow` collector that lands a dispatch or a frame late and
would trail the finger by up to a frame's scroll at full speed; a scroll of another cause during the drag (a wheel, a
second finger) is left uncompensated, as today; (2) the finger's place is asked of the handle's own coordinates, which
follow the finger, instead of being accumulated from the head's top and the drag's deltas (the head's top is not the
handle's, 8 dp and more off); (3) the "Manual check" is replaced by an assertion in the test that the section stays
under the pointer while the page scrolls.

One lane with plans 21 and 23: after 21 (which changes the same parts' parameters), before 23 (both edit the
`ReorderableColumn` call). The split of `BackingChordLane.kt` has landed (`480d0847e`): `SectionHead.kt` takes the two
handle modifiers as parameters and needs no change.

The owner's choice is settled: the page scrolls while a lifted section is held near the viewport's edge; sections are
not collapsed while dragging.

## Problem

The chord lane's sections are reordered with `sh.calvin.reorderable`'s `ReorderableColumn` (3.1.0), inside the page's
`bounceVerticalScroll` column (`BackingScreen.kt`):

```kotlin
ReorderableColumn(
    list = lane.sections,
    onSettle = { from, to -> if (from != to) onSectionMoved(from, to - from) },
    onMove = { hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) },
) { index, section, isDragging ->
```

The library's non-lazy column has no autoscroll: read in its 3.1.0 sources (`ReorderableList.kt` in
`~/.gradle/caches/modules-2/files-2.1/sh.calvin.reorderable/reorderable/3.1.0/…/reorderable-3.1.0-sources.jar`), the
dragged item's offset is only the sum of the pointer's deltas (`state.draggableStates[index].dispatchRawDelta(dragAmount.y)`),
and its `Scroller` is used only by the lazy states (`ReorderableLazyCollection.kt`). `ReorderableListState`'s offsets
and draggable states are `internal`, so the app cannot move a lifted item by itself.

On a 360 × 640 dp phone the chart part shows two or three sections under the pinned controls; moving the sixth to the
top takes a drag to the edge, a drop, a scroll, and again, each drop one Undo step, or Move up in the section sheet five
times.

The setlists screen's drag scrolls because it is a lazy grid (`SetlistReorderState.kt`:
`rememberReorderableLazyGridState(listState)`, the library's lazy autoscroll with its defaults); `992a5f611` only moved
its `DragHandle` into the shared components. Neither is reusable for a non-lazy column inside a page.

## Fix

Use the library's one public seam, **`DragGestureDetector`** (a public `fun interface` that `draggableHandle` takes),
to wrap the press or long-press detection with an autoscroll of the page's own `ScrollState`, and hand the scrolled
distance to the dragged item as a drag of the same length, so it stays under the finger. No fork of the library.

1. **The page's scroll reaches the lane.** `BackingScreen` already owns `scrollState` (`rememberRetainedScrollState`)
   and the page column (`.fadingTopEdge(scrollState).bounceVerticalScroll(scrollState)`). Create there
   `val sectionDragScroll = remember(scrollState) { SectionDragScroll(scrollState) }`, set its `bottomInset` in a
   `SideEffect` (`contentPadding.calculateBottomPadding()` in pixels), and record the viewport with
   `Modifier.onGloballyPositioned { sectionDragScroll.viewport = it.boundsInWindow() }` on that column, before
   `bounceVerticalScroll` in the chain (the viewport, not the content). Pass it through `BackingChartPart` and
   `BackingChordLaneHost` to `BackingChordLane` as one parameter.
2. **`SectionDragScroll`** (new file): holds the `ScrollState`, the viewport (`Rect`) and the bottom inset (the
   navigation bar the page scrolls under is not a place to hold a section), both plain fields read only in the
   gesture, never in composition, and makes a detector:
   `fun detector(isLongPress: Boolean, handle: () -> LayoutCoordinates?): DragGestureDetector`. Its `detect`:
   - runs `detectDragGestures` or `detectDragGesturesAfterLongPress` (as the library's `Press` and `LongPress` do),
     passing every callback through, inside a `coroutineScope { }` so it can launch the scroll;
   - keeps the point grabbed (`onDragStart`'s offset, in the handle's own coordinates) and the last
     `PointerInputChange` of `onDrag`. **Where the finger is** is then
     `handle()?.takeIf { it.isAttached }?.localToWindow(grabbed)?.y`: the lifted section follows the finger and its
     handle with it (`localToWindow` includes the lift's translation), so nothing is accumulated and a page scrolled
     under it needs no bookkeeping;
   - **scrolls while that point is within 48 dp of the viewport's top edge or of its bottom edge less the inset**
     (beyond the edge too: the finger may be over the pinned controls), the setlists' threshold
     (`ReorderableLazyCollectionDefaults.ScrollThreshold`), at the setlists' speed curve: linear from 0 at 48 dp to
     2.5 viewport heights a second at the edge and beyond it, stepped once a frame (`withFrameNanos`, elapsed time ×
     speed);
   - **moves the lifted section by what the page moved, in the same frame callback**:
     `val consumed = scrollState.scrollBy(step)` then at once the library's `onDrag(lastChange, Offset(0f, consumed))`,
     so the section's offset and the page's scroll are drawn by the same frame, the section stays under the finger, and
     the library's neighbour arithmetic (content coordinates) sees it pass sections. No `snapshotFlow` of the scroll
     position: its collector runs after the frame that scrolled, and the section would trail the finger while the
     page moves. A scroll of another cause during the drag (a mouse wheel through Foundation, a second finger) is not
     compensated: the section then stands off the pointer by as much and drops where it is drawn, as today;
   - the loop runs **only while the point is in a zone and the page can scroll that way**: it is started from `onDrag`
     (never before the first one, which gives it the change to hand on) when the point enters a zone and none runs,
     and ends when the point leaves the zone, `consumed` is zero (`canScrollBackward` / `canScrollForward` false), or
     the drag ends or is cancelled. A loop waiting on every frame for the whole drag would keep a UI test from ever
     idling (the step grid's playhead rule). `scrollBy` takes the scroll at the default priority: a user's own scroll
     under way cancels the loop's job (a `CancellationException`, which ends that job alone), and the next `onDrag` in
     a zone starts it again;
   - cancels the loop on `onDragEnd` and `onDragCancel` before passing them on.
   The duplicated `PointerInputChange` handed to `onDrag` feeds the library's velocity tracker repeated samples of
   one time and place, which only shapes the drop's settle velocity (none, for a finger holding still). The test
   below drops straight after a hold, so a settle that did not come to rest would fail it.
3. **The lane uses it**: each handle keeps its own coordinates in a remembered plain holder (not a state: nothing
   composes from it), recorded by `Modifier.onGloballyPositioned { … }` **immediately before** `draggableHandle` in the
   same chain, so the grabbed offset and the coordinates are one node's. The handles become
   `Modifier.onGloballyPositioned { handle.coordinates = it }.draggableHandle(enabled = isReorderable, dragGestureDetector = remember(sectionDragScroll) { sectionDragScroll.detector(isLongPress = false) { handle.coordinates } }, …)`
   for `DragHandle`, and the same with a holder of its own and `isLongPress = true` in place of
   `longPressDraggableHandle(…)` on the name. The library keys its `pointerInput` by its list state and `enabled`
   alone, so the detector a gesture runs with may be an earlier composition's: it must capture only the remembered
   `SectionDragScroll` and holder, never a value of the composition. The haptics and `onSettle` stay as they are:
   still one drag, one edit, one Undo step.
4. **Docs**: in `…/backing/CLAUDE.md`'s "The chord lane", after "A section is dragged …": "held near the page's top or
   bottom, the page scrolls under it (the setlists' threshold and speed), the section staying under the finger".

No scroll event is swallowed and nothing fakes snapping: the page is scrolled through its own `ScrollState`
(`scrollBy`, Foundation's own), its bounce and fling untouched, and it moves only while the user holds a section at
its edge, so the movement is the user's.

**Drop this plan's approach for a library update** if a later `sh.calvin.reorderable` release gives
`ReorderableColumn` an autoscroll of its own (check its release notes when executing; 3.1.0 is the latest in the Gradle
cache).

## Tests

A UI test in `tools/screenshots` (`BackingSectionDragTest.kt`, `runAppTest` at `TestWindow.PHONE`, 360 × 640 dp):

- Start from a draft of six labelled sections (`extraPreferences` with `backingDraft`: six
  `{start_of_grid: label="…"}` grids of four bars, named by kind strings read from the resources), open the Backing
  screen, scroll to the last section.
- Press its drag handle (`hasContentDescription(string(Res.string.backing_reorder_sections))`, the last one) with
  `performTouchInput { down(center); moveTo(…) }` to a point just below the pinned controls (inside the top zone), then
  step `mainClock` while holding until the first section's head is on screen and the page is at its top, move the
  pointer over the first section's head, and `up()`.
- While the page scrolls (after a few frames of the hold, and again at its top): the lifted section's heading is
  still under the pointer (the pointer's y within its bounds in the root), which a section drifting off the finger
  fails.
- Assert the section headings' order on screen is the sixth first, then the first five in their order; the stored
  `backingDraft` (`waitForLibrary { storedPreferences()["backingDraft"] … }`) writes the sixth grid first.
- Press Undo once (the pill's button) and assert the original order: the whole drag was one edit.
