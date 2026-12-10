<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Scroll the step grid's rows without an overscroll effect of their own, so that none is pulled out of line

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** Android, iOS
**Files:** `presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingStepGrid.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/CLAUDE.md`
**Challenged:** amended — the `CLAUDE.md` wording it quoted ("every row together") is `BackingStepGrid`'s KDoc, not the `CLAUDE.md`'s ("the rows scrolling sideways together, never paged"); both are now named, and the Foundation overload is confirmed in Compose Multiplatform 1.13.0.

Apply after plans 20 and 21 (same lane, same file).

## Problem

Every row of the step grid scrolls sideways with one shared `ScrollState`, so the rows move together, but each row is
its own scrollable with its own overscroll effect (`BackingStepGrid.kt`, `StepGridRow`):

```kotlin
modifier = if (bars != null) Modifier.bounceHorizontalScroll(horizontalScrollState) else Modifier,
```

`bounceHorizontalScroll` (`:presentation:design-system`, `ContentOverscroll.kt`) is `bounceScrollableContent(state,
Orientation.Horizontal)` plus `horizontalScroll(state)`, and both install the platform's effect from
`rememberOverscrollEffect()`, one per row. A drag past either end of the grid on Android (the stretch) or iOS (the
bounce) hands the overscroll to the dragged row's effect alone: that row stretches or slides while the others stay put,
its cells out of line with the bars above and below until it springs back. Content that fits the width does the same
through `ShortContentOverscroll`. The desktop and the web have no effect, which is why no offscreen test shows it.

## Fix

Drop this plan if a phone shows all rows stretching together under a drag past the grid's end (not expected: Foundation
gives an effect only to the scrollable it is attached to, and one effect's node cannot be attached to several layouts).

Give the rows no overscroll effect: replace `Modifier.bounceHorizontalScroll(horizontalScrollState)` with
`Modifier.horizontalScroll(horizontalScrollState, overscrollEffect = null)` (Foundation's overload taking an
`OverscrollEffect?`), keeping the comment above it on the shared state. The rows then stop at their ends as they do on
the desktop and the web; the page's own vertical scroll keeps its stretch. One shared effect drawn over the whole grid
would stretch the track heads with the cells and needs the rows split into a heads column and one scrolled column of
cells, which is more than this is worth.

`workbench/CLAUDE.md`, where it says the rows scroll together (the "All of a pattern's bars in one sideways row" bullet:
"the rows scrolling sideways together, never paged"): add that they have no overscroll, which would pull one row out of
line. `BackingStepGrid`'s KDoc ("every row together (a plain scroll, never paged by the bar)") says the same.

The overload is Foundation's `Modifier.horizontalScroll(state: ScrollState, overscrollEffect: OverscrollEffect?, enabled, flingBehavior, reverseScrolling)`,
present in the Compose Multiplatform 1.13.0 this repository uses (`gradle/libs.versions.toml`'s `jetbrains-compose`).
`bounceHorizontalScroll` (`ContentOverscroll.kt`) is unchanged and keeps its other callers; the rows lose only its
`bounceScrollableContent` part (the short-content bounce and its clip), and `horizontalScroll`'s own clip along the
row stays.

## Tests

None can be written: the offscreen harness runs Compose's desktop, whose `rememberOverscrollEffect()` is null, so a
row's stretch is never drawn there. The UI test that swipes the rows (`BackingFlowTest`: "time runs
from the left on the Backing screen in Hebrew", which swipes a row and checks it moved) keeps passing.
