<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Keep the editor's pane choice clear of the screen edge, and whole-size, when the Shortcuts toggle is gone

**Challenged:** amended — the same-line test now runs with a song that names no key (the stepper's narrowest, "?"), since the editor's stepper has no `widestValues` and its width moves with the key; the arithmetic for 360dp is stated so the executor knows the expected outcome; wider windows are checked unchanged; a re-locate line for the parallel `editor-grooves` rework is added.

**Kind:** layout bug  ·  **Severity:** low  ·  **Platforms:** all (seen on Android at 360dp and iOS at 375pt)
**Files:** `presentation/feature-editor/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/EditorControlRow.kt`,
`presentation/design-system/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/components/controls/SegmentedChoice.kt`,
`presentation/feature-editor/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/CLAUDE.md`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/EditorControlRowFitTest.kt` (new)

## Problem

At 360dp in English, the editor's Visual and Preview panes put the key stepper and the Text / Visual / Preview choice on
one row, and "Preview" ends about 5dp from the screen's edge. The Text pane (which also has the Shortcuts toggle) and the
Hebrew translation wrap the choice onto a line of its own and fit. On an iPhone at 375pt the one-row form fits only by
shrinking the labels.

`EditorControlRow.kt` pads the row by only 4dp at the end, because that end padding is meant to be the toggle's alone:

```kotlin
.padding(
    start = contentPadding.calculateStartPadding(layoutDirection) + 16.dp,
    end = contentPadding.calculateEndPadding(layoutDirection) + 4.dp,
    bottom = 8.dp,
),
```

`ControlRowLayout` then decides one line or two with the toggle's measured width, which is 0 in Visual and Preview
(the toggle has left through `AnimatedVisibility`):

```kotlin
val toggleSpacing = minOf(spacing, toggle.width)
val roomBeside = constraints.maxWidth - stepper.width - toggle.width - spacing - toggleSpacing
val isOnItsOwnLine = roomBeside < choiceMinWidth.roundToPx()
// The row's end padding is the toggle's alone, whose touch target reaches past its chevron: a line of segments
// ends as far from the edge as the stepper starts from the other.
val choiceWidth = minOf(if (isOnItsOwnLine) constraints.maxWidth - TOGGLE_END_INSET.roundToPx() else roomBeside, PANE_CHOICE_MAX_WIDTH.roundToPx()).coerceAtLeast(0)
```

With no toggle, the one-line branch gives the choice everything up to the 4dp padding: the `TOGGLE_END_INSET` (12dp)
the two-line branch keeps is not kept there. The comment's own intent ("a line of segments ends as far from the edge as
the stepper starts from the other") is only met in the two-line branch.

Second, `choiceMinWidth` comes from `inlineSegmentedChoiceMinWidth` (`SegmentedChoice.kt`), which measures the labels at
`MIN_LABEL_SCALE` (0.75) of their size:

```kotlin
val style = MaterialTheme.typography.labelLarge.let { it.copy(fontSize = it.fontSize * MIN_LABEL_SCALE) }
```

So the one-line form is chosen even where it fits only with every label shrunk to three quarters. Those labels are then
smaller than the stepper beside them, and smaller than the same labels on the Text pane's second line. Because the
decision changes with the pane, switching Text to Visual also moves the choice from the second line up to the first.

## Fix

In `ControlRowLayout`:

1. Reserve the end inset whenever the toggle does not cover it. The room the end of the row needs is
   `max(toggle.width + toggleSpacing, TOGGLE_END_INSET)`, which closes smoothly as the toggle shrinks away:
   `roomBeside = maxWidth - stepper.width - spacing - maxOf(toggle.width + toggleSpacing, TOGGLE_END_INSET.roundToPx())`.
   With this, a one-line choice never ends nearer the edge than a two-line one.
2. Decide one line versus two with the labels at their **full** size. Options:
   - (a) Add a `scale`/`atFullSize` parameter to `inlineSegmentedChoiceMinWidth`, or a second function
     `inlineSegmentedChoiceWholeWidth`, and use it here. The shrink stays as the fallback for a two-line choice that is
     still too narrow (a long translation at a large text size). **Recommended.**
   - (b) Keep the shrunk measure and accept smaller labels on one line. This is rejected: it is the iOS symptom.

   `EditorControlRow` is the function's only caller (`grep inlineSegmentedChoiceMinWidth`), so (a) may simply change
   the function to measure at full size and update its KDoc.
3. Update the `ControlRowLayout` KDoc and the comment above `choiceWidth`. In `ui/screens/songEditor/CLAUDE.md` (App bar),
   the sentence "where its labels would not fit whole beside the stepper (360dp), it takes a line of its own under it"
   already states the intent and stays true. Add "at their full size, and clear of the edge" only if it reads better.

Keep the row's chrome at the window edges (no centring or capping beyond `PANE_CHOICE_MAX_WIDTH`), and add no padding
beyond the inset the two-line form already keeps.

What this does where:

- **360dp, English.** The row is 340dp (16dp start, 4dp end). With a stepper of about 120 to 130dp, the room beside it
  in Visual becomes about 340 − 125 − 8 − 12 ≈ 195dp, under the full-size minimum of about 3 × ("Preview" ≈ 54dp + 12dp
  padding + 1dp) ≈ 201dp, so Visual and Preview take the two-line form as Text already does. This is what
  `ui/screens/songEditor/CLAUDE.md` says ("where its labels would not fit whole beside the stepper (360dp), it takes a
  line of its own"). The margin is small, so the test below decides, not this estimate.
- **Wider windows (tablet, desktop).** On the Text pane the toggle is wider than 12dp, so step 1 changes nothing there.
  On Visual and Preview the choice is at most 12dp narrower where it is not already capped at `PANE_CHOICE_MAX_WIDTH`;
  nothing moves to another line unless the labels at full size did not fit, which is the point.
- **Large font scale and long translations** ("Previzualizare", "Vista previa", "תצוגה מקדימה"). These take the
  two-line form sooner, where the segments get (row − 12dp) / 3 each; `SegmentedChoice`'s own `ShrinkToFit` (down to
  0.75) stays the fallback there, unchanged.
- **RTL.** The layout places with `placeRelative` and the padding is taken by `layoutDirection`, so the inset mirrors.
- **The toggle's exit animation.** `maxOf(toggle.width + toggleSpacing, TOGGLE_END_INSET)` stays continuous as the
  toggle shrinks, so the choice does not jump at the end of the animation.

Drop or re-locate if the parallel `editor-grooves` branch has landed first and moved the Preview pane's new backing
playback controls into this row, or reshaped `ControlRowLayout`: re-locate by the quoted `roomBeside` and
`choiceWidth` lines and re-check that the row still has exactly the three children this layout destructures.

## Tests

A UI test in `tools/screenshots` (`EditorControlRowFitTest`), with `runAppTest(window = TestWindow.PHONE)` (360 × 640dp)
and one song, opening the editor:

- For each of Text, Visual, and Preview, and in English and Hebrew (`TestAppearance(language = ...)`), the right edge of
  the pane choice's last segment (left edge in Hebrew) is at least 12dp from the window's edge.
- No segment's label has visual overflow, and each is drawn at the full `labelLarge` size. If reading the drawn font
  size is awkward, assert instead that the choice's width is at least `inlineSegmentedChoiceMinWidth` at full size.
- At 360dp in English the choice sits on the same line (same top) in Text and in Visual, so switching panes does not move
  it. Use a song whose stepper is narrowest for this case: one with no `{key}` and no chords, so the stepper shows "?".
  The editor's `TextTranspositionControls` passes no `widestValues`, so its width moves with the key, and the narrowest
  stepper is where Visual would most likely still take one line. If even this fails with step 1 and step 2 in place,
  measure before changing anything else: the move between panes is then by design (only Text has the toggle), and the
  assertion goes, not the fix.

Follow `EditorVisualSectionsTest` for opening the editor and switching panes.
