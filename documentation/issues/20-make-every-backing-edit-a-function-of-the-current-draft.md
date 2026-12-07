<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Make every Backing screen edit a function of the draft as it is when the edit runs

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingDraft.kt`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingDraftTest.kt`,
`presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingScreen.kt`,
`.../screens/backing/BackingChordLaneHost.kt`, `.../screens/backing/BackingStepGrid.kt`, `.../screens/backing/StepTrackCells.kt`
(the drum toggle), `presentation/music/.../ui/backing/CLAUDE.md` ("The draft")

## Problem

`BackingScreen.kt` builds every edit from the text captured by the last composition:

```kotlin
val draft = text ?: return
val changeDraft = { changed: String ->
    controller.backingDraft.update(changed)
    player.update(changed)
}
val style = remember(draft) { BackingDraftText.styleOf(draft) }
...
val changeStyle = { edited: BackingStyle -> changeDraft(BackingDraftText.withEditedStyle(draft, edited)) }
```

and `BackingDraft.update` is `preference.set(BackingDraftText.withKeyNamed(text))`. `draft` only changes after
`preference.pending` has gone through `combine(...).asState(scope)` and the screen has recomposed, so two edits handled
before that (two fingers on two drum cells, Add bar pressed twice quickly, a key step and a cell tap in one frame) both
start from the same `draft`: the second write replaces the first, which is lost from the draft and from the player.
`BackingChordLaneHost.kt` does the same with its `draft` parameter (`change(lane.withBarAdded(draft))`). Verified by
reading; `DebouncedPreference` already has an atomic `update(change: (T?) -> T)` that nothing here uses.

## Fix

1. `BackingDraft`: replace `update(text: String)` with

   ```kotlin
   /** Changes the draft as it is now, not as a screen last drew it; the text written, or null where unchanged. */
   fun update(change: (String) -> String): String?
   ```

   reading the current text synchronously as `preference.pending.value ?: text.value` (null: return null), applying
   `change`, then `BackingDraftText.withKeyNamed`, and writing it with `preference.set` only when it differs. All
   callers are on the main thread, so read-modify-write is atomic for them; keep `change` pure.
2. `BackingScreen`: `changeDraft` takes `(String) -> String` and hands the returned text to `player.update`. Every
   caller becomes a function of `current`, re-deriving what it needs from it, e.g.
   `changeDraft { current -> BackingDraftText.withTempo(current, value) }`, and for the step grid
   `changeStyle { style, grid -> style.withCell(grid, ...) }`, where `changeStyle` reads
   `BackingDraftText.styleOf(current)` and `stepGridOf(it)` inside the lambda (skip the edit where the style is gone).
   The drum toggle must also be computed from the current cell: `onCellChanged` passes the tapped cell's position and
   the screen computes `drumStepTapped(currentCell)`, or the second of two quick taps on the same cell re-sets the
   same value; keep the dropdown choices as absolute values.
3. `BackingChordLaneHost`: `onDraftChanged: ((String) -> String) -> Unit`; each edit re-reads
   `chordLaneOf(current)` (the lane's `bar` indices stay those the user tapped). `onPlayStop` keeps
   `player.start(draft)`.
4. Update `ui/backing/CLAUDE.md`'s "The draft": an edit is a function of the current text.

Plans 21, 23, and 22 build on this API: carry this one out first.

## Tests

`BackingDraftTest`: `two edits made before the draft is read again both reach it` — build the draft, set stored
preferences, call `update { it + "a" }` and `update { it + "b" }` without letting `text` emit between, and assert the
pending text ends in `"ab"`; and `an edit that changes nothing writes nothing` (`pending` stays null). The screen's
callers are covered by the existing `BackingFlowTest` cases; no UI test can make two edits land in one frame reliably.
