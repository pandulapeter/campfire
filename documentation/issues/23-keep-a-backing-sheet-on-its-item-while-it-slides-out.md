<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Keep a removed track's or bar's sheet on what it showed while it slides out

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** all
**Files:** `presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingScreen.kt`,
`.../screens/backing/BackingChordLaneHost.kt`, `tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingFlowTest.kt`
**Challenged:** amended — the snapshot also holds the track's mix level: `BackingTrackSheetHost` reads
`trackMix.of(track.index)` live, and `withoutTrack` moves the next track's level into that place, so the sheet's Mute,
Solo, and volume would still show the next track's while sliding out. A second Remove during the slide needs nothing:
`BottomSheetConfirmButton` already ignores a press once the sheet is closing (`LocalIsSheetClosing`).

## Problem

Both sheets look their item up by index on every composition:

```kotlin
// BackingScreen.kt
val openedGridTrack = openedTrack?.let { grid?.tracks?.getOrNull(it) }
if (style != null && openedGridTrack != null) { BackingTrackSheetHost(track = openedGridTrack, ...) }
// BackingChordLaneHost.kt
val bar = opened?.let(lane.bars::getOrNull)
if (opened != null && bar != null) { BackingBarSheet(...) }
```

Remove (`BackingTrackSheet` / `BackingBarSheet`) calls `onRemove()` then `close()`; the sheet slides out and only
then `onDismiss` clears the index. Meanwhile the draft has lost the item, so the index names the next track or bar
(its title, instrument, cells, and mix switches shown while sliding out) or, for the last one, nothing: the sheet
leaves the composition at once, with no animation. Verified by reading.

## Fix

Draw the item as it was when Remove was pressed until the sheet is dismissed:

- `BackingScreen`: beside `openedTrack`, `var removedTrack by remember { mutableStateOf<StepGridTrack?>(null) }`. The
  host's `onRemove` sets it to the track before removing it; the sheet is drawn for `removedTrack ?: openedGridTrack`
  (and while `removedTrack` is set, its mix and instrument callbacks do nothing, since its index is now another
  track's); `onDismiss` clears both. The snapshot is the track **and its `BackingTrackLevel`** as they were before
  `withoutTrack` (`removedTrack: Pair<StepGridTrack, BackingTrackLevel>?`, or `BackingTrackSheetHost` taking the
  level from the snapshot): the live `trackMix.of(track.index)` names the next track's mute, solo, and volume once the
  place is dropped. `canRemove` comes from the snapshot's moment too (keep the value it had).
- `BackingChordLaneHost`: the same with `removedBar: Pair<Int, GridLaneBar>?` (its number and its bar), the sheet's
  `cells`, `chordBefore`, and `canRemove` taken from the lane as it was (keep the `ChordLane` with it), and its
  callbacks inert.

Live lookups stay for every other edit, so an instrument or a chord picked still shows in the open sheet. With plan
20 the callbacks are `changeDraft { current -> … }`; this plan does not depend on it, but both edit the same lines:
carry it out after 20 and 21, before 22.

## Tests

`BackingFlowTest`: `a removed track's sheet slides out showing that track` — add a kick to the first built-in (bass,
guitar, kick), open the guitar's head, press Remove with `mainClock.autoAdvance = false`, advance a frame or two, and
assert the sheet's title is still the guitar's name (not the kick's) and, with the kick muted beforehand and the
guitar not, that the sheet's Mute switch is still off; then let the clock run and assert the rows are
bass and kick. And `the last bar's sheet slides out after its removal` — open the last lane bar, Remove, advance a
frame with the clock paused, and assert the sheet's Repeat bar entry still exists (it would be gone at once today).
`SongCardAnimationsTest` shows the paused-clock pattern.
