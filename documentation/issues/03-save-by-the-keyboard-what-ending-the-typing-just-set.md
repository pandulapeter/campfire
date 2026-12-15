<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Save on the first Ctrl/Cmd + S when ending a stepper's typing is what made the sheet savable

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** desktop, web, tablets with a keyboard
**Files:** `presentation/state/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/dialogs/sheet/BottomSheetConfirmButton.kt`
only, and a UI test in
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/dialogs/songDefaults/SongPlayingDialogTest.kt`.
**Challenged:** amended — no `OverlayState` change (`isValueBeingTyped`, read before `endValueTyping()`, already says
whether a typing was open); the apply notification is sent before the frame is awaited, so the recomposition that
enables the button is in that frame; the test file is named.

## Problem

Reviewed at `5c7fcc1c71` (`2732840158`):

```kotlin
val currentOnClick by rememberUpdatedState(onClick)
val isEnabled by rememberUpdatedState(enabled)
DisposableEffect(saveShortcut) {
    val action = {
        // A press on the button ends the typing into a stepper on its way; the key has to, or the digits typed on
        // the way to a number (45 of 450) would be what is saved.
        overlayState.endValueTyping()
        if (isEnabled && !isClosing()) currentOnClick()
    }
```

`isEnabled` and `currentOnClick` are what the last composition passed. Where the value `endValueTyping()` sets is the
sheet's only change, the button was disabled before it and still reads disabled in the same call. A song with no
tempo: open Song defaults, select the tempo's number, type `25` (under the range, so nothing is set while typing), press
Ctrl+S: the tempo becomes 30, nothing is saved, and the sheet stays open; a second press saves. Confirmed by reading.

## Fix

Two forms:

- **A (recommended):** where a typing was open, run the click after the next composition rather than in the same
  call. `OverlayState.isValueBeingTyped` (`:presentation:design-system`, already public) says whether one was, read
  before ending it; no other module changes:

  ```kotlin
  val scope = rememberCoroutineScope()
  …
  val action = {
      val wasTyping = overlayState.isValueBeingTyped
      overlayState.endValueTyping()
      if (wasTyping) {
          // What ending the typing set may be what enables this button, and its onClick may read it: both are the next
          // composition's, so the click waits for it.
          Snapshot.sendApplyNotifications()
          scope.launch {
              withFrameNanos { }
              if (isEnabled && !isClosing()) currentOnClick()
          }
      } else if (isEnabled && !isClosing()) {
          currentOnClick()
      }
  }
  ```

  `Snapshot.sendApplyNotifications()` hands the state `endValueTyping()` wrote (outside any composition) to the
  recomposer at once, so its recomposition is scheduled for the frame the coroutine waits for rather than a later one.
  `isClosing()` is read when the click runs, so a second Ctrl+S pressed meanwhile (with no typing open, so clicking at
  once if the button is enabled by then) leaves the delayed one refused; with the button still disabled the second
  press does nothing, and the delayed one saves. The scope is the button's composition's, so a sheet dismissed in that
  frame cancels the click with it. With no typing open the click is immediate, as today.
- B: `enabled: () -> Boolean` on the button, read after `endValueTyping()`. Seventeen callers change, and `onClick`
  may still capture the draft of the last composition, so it does not cover every caller.

While here, check the same scenario with a press on the button itself (the tempo typed as `25`, then one click on
Save): the press ends the typing while the button is still disabled, so the click may be dropped the same way (the
challenge's reading, not verified). If it is, the same deferred click cures it; say so in the lane report.

## Tests

In `SongPlayingDialogTest` (its `runHostileSongTest` opens the sheet over a song with far-out values; this needs a
song **without** a tempo, so open the Song defaults sheet the way that helper does, over such a song): the tempo's
field typed `25`, Ctrl+S pressed once (`performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.S) } }`, as the
existing tempo test does): `waitForLibrary { metadata().tempo == "30" }` and the sheet closed. The existing test there
(`45`, `0`, Ctrl+S, `300`) must still pass. See the new one fail once without the fix.
`./gradlew :tools:screenshots:test --tests '*SongPlayingDialogTest'`.
