<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Fold the Visual pane's development note into its hint card while the hint shows, so the song starts higher on a phone

**Kind:** ux (layout)  ·  **Severity:** low  ·  **Platforms:** all
**Files:**
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/visual/VisualSong.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/visual/VisualHintCard.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/visual/VisualDevelopmentNote.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/visual/CLAUDE.md`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/EditorVisualHintTest.kt`

## Problem

On a 360 × 640 dp phone, the song editor's Visual pane of a song with chords and no grid starts its first part at about
545 dp (`/private/tmp/claude-501/s/645932374384/scratchpad/ux/e-plain-03-visual.png`): under the app bar and the key and
pane row (pinned), the floating pill, the folded Groove / meter / tempo pills, the Chart from chords offer (three
lines), the development note (a `WarningCard`, three lines), and the one-time hint (a `VisualHintCard`, four lines), all
of which scroll with the song. Two cards in a row, each with its own 8 dp margins and padding, are about 190 dp of the
first screen, and the player opened the pane to see the song.

The development note is the owner's own (`a99484703`, "Add a note above the song editor's Visual pane saying that the
Visual editor is still being worked on"): it stays, with its text, for as long as the pane is unfinished. The hint is
dismissible once per device (`UserPreferences.isVisualHintDismissed`). Both are drawn together in `VisualSong.kt`:

```kotlin
LocalVisualHint.current?.let { hint ->
    VisualDevelopmentNote()
    AnimatedVisibility(visible = hint.isShown) { VisualHintCard(onDismiss = hint.onDismissed) }
}
```

## Fix

1. **One card while the hint shows**: `VisualHintCard` gains a `note: String?` drawn as its first paragraph (the
   development note's text, `visual_development_note`, unchanged, in `bodyMedium` with `onSurface` so it reads first,
   the hint's text under it, 8 dp apart), keeping its `ic_info` icon and its close button (`visual_hint_dismiss`, "Hide
   this tip"), which dismisses the hint as today. In `VisualSong.kt`, while `hint.isShown` the hint card is drawn with
   the note and no `VisualDevelopmentNote`; once dismissed, the `VisualDevelopmentNote` (`WarningCard`) stands alone as
   today. The swap is one `AnimatedContent` (or a crossfade of the two forms with `animateContentSize`), so the dismissal
   is animated as the UI rules ask, and nothing differs on the first frame (the hint's state is read before the first
   frame: `LocalVisualHint`).
2. Plan 38 shortens the Chart from chords offer above them to one line at 360 dp ("Make a backing chart from this
   song’s chords."); together the first part starts about 100 dp higher. Nothing else moves: the folded pills stay
   (`GrooveFold` is the owner's), and nothing new is pinned.
3. `ui/visual/CLAUDE.md`'s hint and development note lines: "while the hint shows, the note is its first paragraph, one
   card; dismissed, the note stands alone".

Checked: 200 % font and Hebrew (one card of two paragraphs wraps as the two did; the cards are at most
`PART_HEAD_MAX_WIDTH` wide); wide window (one card at 560 dp); read only mode (no hint there, the note alone); Backing
tracks off (the hint and note do not depend on it). Only `VisualSong.kt` is shared, with plan 40 (which changes the
suggestion's `gridTitle` lines, not these).

## Tests

`EditorVisualHintTest`: while the hint shows, `visual_development_note` and `visual_hint` are both drawn and are in one
card (the note's node has the hint card as an ancestor, or both lie inside the close button's parent's bounds); after
Hide this tip the hint is gone and the note is still drawn. The existing "shows until dismissed and stays dismissed
after a restart" test keeps passing.
