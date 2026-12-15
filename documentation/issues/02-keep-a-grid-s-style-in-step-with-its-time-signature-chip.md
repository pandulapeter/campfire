<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Take away a bars part's style that no longer fits when its time signature chip changes or removes the meter

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/VisualChangeSheetHost.kt`, `.../ui/workbench/LyricSheetHosts.kt` and
its caller `.../ui/workbench/VisualSongHost.kt` (to hand the built-in styles down), `.../ui/chart/ChordLane.kt`
(`withTimeSignature`), a new `.../ui/workbench/ChangeTimeOpening.kt` beside `SectionTimeSignatureOpening.kt`, and a new
test beside `presentation/song-view/src/commonTest/.../ui/workbench/SectionTimeSignatureOpeningTest.kt`.
**Challenged:** amended — the picks of one opening of the chip's sheet are worked from the draft as it opened, as the
head's (`SectionTimeSignatureOpening`) are, so a meter picked and picked back keeps the style; `builtInOf` is not
reachable from `LaneEdits` and is threaded from `VisualSongHost`'s `styles`; the named lane edit tests do not exist, so
the rule is a pure class with its own test.

## Problem

Reviewed at `5c7fcc1c71`. Since `8667d4101c` the `{tempo}` and `{time}` lines in a part's lead are `Change` contents
(`ChordProSongBlocks.contentsBetween` no longer leaves out what `ChordProSectionTimings.kindOf` names), so the Visual pane
draws a chip over a bars (grid) part's own timing lines too, and the part's head hides its own timing for it. The chip's
sheet writes through the plain change edits:

```kotlin
internal fun LaneEdits.changeWritten(change: SongBlockContent.Change, value: String, run: Any) {
    println("Visual ${change.setting.name.lowercase()} change set")
    changeTextMerged(run) { current -> ChordProBlockChanges.withChangeWritten(current, change, value) ?: current }
}

internal fun LaneEdits.changeRemoved(change: SongBlockContent.Change) {
    println("Visual ${change.setting.name.lowercase()} change removed")
    changeText { current -> ChordProBlockChanges.withChangeRemoved(current, change) ?: current }
}
```

The head's own path, which the chip replaced for such a part, also drops a style of another meter
(`ChordLane.withTimeSignature`):

```kotlin
val style = it.styleName?.let { name -> ChordProBacking.styleIn(text, name) ?: builtInOf(name) }
if (style == null || style.fits(timeSignature)) timed else ChordProGridSections.withSectionStyle(timed, it.environment, null)
```

"rather than a style its head names but the loop cannot play". So with

```
{time: 3/4}
{start_of_grid: Waltz}
{x_campfire_style: waltz34}
| G . . | C . . |
{end_of_grid}
```

as a part that is not the song's first, picking 4/4 on the 3/4 chip, or Remove, leaves `{x_campfire_style: waltz34}`:
the head still names the 3/4 style and the loop plays the automatic one. Confirmed by reading; not run in the app.

## Fix

The head's path for a grid section's meter is `SectionTimeSignatureOpening` (`SectionSheetHost`): every pick of one
opening of its sheet is worked out from the draft **as it was when the sheet opened**, "so that a meter the section's
style is not of, picked and picked back, takes nothing away" (its KDoc; `SectionTimeSignatureOpeningTest` holds it, on
the Backing screen too, where `LaneEdits.keepsStyles` is false and a style no section plays is deleted). The chip's
picks are one merged run (`VisualChangeSheetHost`'s `run`), so they follow the same rule:

- `ChordLane.kt`: extract from `withTimeSignature` the style rule into one function both paths call, the style read
  from the text **before** the meter changed:

  ```kotlin
  /** [timed] (a [section] of [before] now in [timeSignature]) without the style the section names where it is not of that meter. */
  fun withStyleFitting(before: String, timed: String, section: Int, timeSignature: TimeSignature, builtInOf: (id: String) -> BackingStyle?): String
  ```

  `withTimeSignature` becomes `withStyleFitting(text, ChordProSectionTimings.withTime(…), section, timeSignature, builtInOf)`.
- New `internal class ChangeTimeOpening(private val opened: String)` beside `SectionTimeSignatureOpening`, with
  `fun written(change: SongBlockContent.Change, value: String?, builtInOf: …): String`: `value` null is Remove. It
  writes `ChordProBlockChanges.withChangeWritten(opened, change, value)` (or `withChangeRemoved`), returning `opened`
  where that is null; then, only for `Setting.TIME`, finds the grid section the change leads (the block of
  `ChordProSongBlocks.blocksOf(opened)` with `change.line` in `leadLine until firstLine`, its first of `grids`, and
  the lane section of `chordLaneOf(BackingDraftReading(opened), tabs = null)` with that `environment`), reads the meter
  then in force for it from the edited text (`BackingDraftReading(edited).sectionTimings[environment].time`, 4/4 where
  none), and returns `lane.withStyleFitting(opened, edited, section, meter, builtInOf)`. A change that leads no grid
  section, and every other setting, is the plain edit.
- `VisualChangeSheetHost`: `remember(opened) { ChangeTimeOpening(text) }` beside `run`; for a `TIME` change, `onValue`
  is `found?.let { edits.changeTextMerged(run) { _ -> opening.written(it, value, builtInOf) } }` and Remove
  `edits.changeText { current -> ChangeTimeOpening(current).written(change, null, builtInOf) }` (one step, from the
  current text); other settings keep `changeWritten` / `changeRemoved` as they are. The host gains a
  `builtInOf: (String) -> BackingStyle?` parameter, passed through `LyricSheetHosts` from `VisualSongHost`'s `styles`
  as `SectionSheetHost` reads them (`styles.builtIns.value?.firstOrNull { it.first == id }?.second`).

A section naming a style that resolves to nothing keeps the name, as today. The opening section (the song's first part)
is left as the chip writes it today: its `{time}` is the header's, which the song's meter pill owns.

Drop this plan if the chip is no longer drawn over a grid part's own `{time}` at execution time.

## Tests

A `ChangeTimeOpeningTest` beside `SectionTimeSignatureOpeningTest` (same fixture style: a 3/4 style `Waltz` written
in the text, a first verse grid, then the grid above with `{time: 3/4}` before it), driving a `LaneEdits` as that test
does: picking 4/4 on the chip leaves no `{x_campfire_style}` in that section and `{time: 4/4}` before it; picking 4/4
then 3/4 in one opening keeps the style and its definition (with `keepsStyles = false`); Remove drops the style where
the meter then in force (the song's) is not 3/4 and keeps it where the song is in 3/4; a tempo change never touches the
style; a style that resolves to nothing keeps its name. The existing `ChordLaneTest` cases of `withTimeSignature` must
pass unchanged. See each new one fail once without the fix. `./gradlew :presentation:song-view:desktopTest` and
`:app:desktop:compileKotlin`.
