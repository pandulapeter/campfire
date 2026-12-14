<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Keep the Visual pane's place when the window turns while a line is typed into

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** Android, iOS (a phone turned with the keyboard up)
**Files:** `presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/visual/KeptAboveKeyboard.kt`,
possibly `presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/VisualSongHost.kt`
(`KeepPagePlace`), and a test as step 3 decides. Lane V, after lane P; no file shared with plans 09 to 12.
**Challenged:** sound

## Problem

On the Android emulator, turning the phone while a line is typed into on Visual ends the typing (expected: the keyboard
goes away) and the pane jumps to the song's end, losing the place. Reproduced twice. The cause is not settled by
reading; two candidates:

- **The keyboard's room.** `rememberKeptAboveKeyboard` restarts with the window's height
  (`LaunchedEffect(requester, windowHeight, isBelowShown)`), and on the first inset it sees brings into view a rect of
  `height + keyboard + margin` under the field, `keyboard` being whatever inset is current mid-rotation (the portrait
  keyboard, or a landscape one taking most of a 360 dp window). That scrolls the pane deep into the room the keyboard's
  inset makes under the song; once typing ends and the keyboard leaves, that room goes and the scroll is clamped to the
  song's end.
- **A scroll kept in pixels.** In landscape the lines wrap less, the song is shorter, and the same scroll offset lands
  further down, at the end where it is near it.

The first fits "the song's end" best and is specific to typing; the second would happen without typing too.

## Fix

1. Find which (the `platform-verification` skill's Android recipe): turn the emulator with a line typed into, then
   without; log in a scratch build `KeptAboveKeyboard`'s `windowHeight`, `keyboard`, and the rect it brings into view,
   and the pane's scroll value and max before and after. Remove the logging before committing.
2. If it is the keyboard's room: bring the line into view only once the inset has settled for the window it is in, and
   never with a rect taller than the room above the keyboard. Concretely, skip a run whose `keyboard` exceeds what the
   window leaves (`keyboard >= windowHeight - top`, a rotation's in-between frames), and in the request use
   `min(keyboard, windowHeight - keyboardTop)` so the rect never asks for more than the window has. If it is the
   pixels: keep the part at the top across a change of the pane's width, as the Visual / Text toggle already does
   through `VisualPagePlace` (`KeepPagePlace` reads the part at the top; jump back to it with `PartJumps` once the new
   width is laid out). `presentation/CLAUDE.md`: "A resized window moves nothing abruptly".
3. Tests: the keyboard case has no desktop test (no keyboard inset there); extract the "what to bring into view" sum
   into a pure function and test the rotation's numbers. The pixels case is a UI test in `tools/screenshots`
   (`tools/screenshots/CLAUDE.md` for resizing the offscreen window): a long song on Visual scrolled to its middle part,
   the window made wider, the same part at the top.

Drop this plan if neither candidate reproduces on the emulator: report what the logging showed instead.
