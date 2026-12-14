<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Hand a typed line's typing straight to the tab or tune its Add writes, so the keyboard stays up and the item opens typed

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** Android, iOS (touch keyboards); desktop and web unaffected
**Files:** `presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/visual/PartLines.kt`
(`typedLineEditsOf`), `presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/visual/VisualSourceField.kt`
(only if step 2 is needed), `tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/EditorVisualAddTest.kt`.
Lane V, after lane P (no file shared with P).
**Challenged:** amended — the UI test now fails before the fix: it raises the test's keyboard and checks, as Tab is
tapped and before a frame, that the line's field still holds the focus (before the fix the editor's target takes it, which
on a phone drops the keyboard), instead of a test that passes either way.

## Problem

`ui/visual/CLAUDE.md`: Add's "what is added is selected at once (… a tab or tune typed as written)". From the Add at
the song's end it is. From the Add under a line typed into (keyboard up) the tab is written but its field does not stay
open, and the keyboard closes.

The line's Add runs (`PartLines.kt`, `typedLineEditsOf`):

```kotlin
onAdded = { addition ->
    // A note's sheet takes the focus, and whatever is written moves the written lines after it.
    endTyping()
    when (addition) {
        PartAddition.Note -> actions.typed.onNoteAdded(place)
        is PartAddition.Change -> actions.typed.onChangeAdded(place, addition.setting)
        else -> songActions.onAdded(place.block, addition)
    }
},
```

`endTyping()` (`rememberTypingEnd`) moves the focus to the editor's own target, which ends the touch keyboard's input
session; `songActions.onAdded` then writes the tab and calls `editing.startSource(…)` (`VisualSongHost.kt`). The new
`VisualSourceField` composes in the next frame, still with the keyboard's inset up (it is on its way down), so its
watch sees the keyboard visible and then going away:

```kotlin
LaunchedEffect(isImeVisible) {
    if (isImeVisible) hasImeBeenVisible = true else if (hasImeBeenVisible) endTyping()
}
```

and takes that for the player putting the keyboard away: typing ends. From the song's end no keyboard was up, so the
inset only rises. (Read from the code; the desktop has no keyboard inset, which is why its UI tests never showed it.)

The pane already hands typing from one field to the next without the focus passing through the editor's target: a
split, a move, an arrow, and an item's Move start the next session directly (`editing.start` / `editing.startSource`),
and the old field's focus loss ends nothing, since `editing.end(session)` ignores a session that is no longer current.
Only the Add path ends first.

## Fix

1. In `typedLineEditsOf`'s `onAdded`, do not end typing before an addition that is typed as written
   (`is PartAddition.Written`): call `songActions.onAdded(place.block, addition)` first, then
   `if (editing.source == null) endTyping()` (nothing written, or nothing to type: typing ends as today). The new
   session started by `startSource` makes the line field's focus loss a no-op, and the source field's
   `LaunchedEffect(state) { focusRequester.requestFocus(); keyboard?.show() }` takes the focus field to field, as the
   pane's other handovers do. Keep `endTyping()` first for a note, a change, and Bars (their sheets or menus take the
   focus). Update the comment: a tab or tune is typed at once, the focus handed straight to its field.
2. Only if the keyboard still drops on the emulator after step 1 (the line field leaves the composition a frame before
   the source field asks for the focus): make `VisualSourceField` count the keyboard as put away only once it has seen
   it while holding the focus: set `hasImeBeenVisible` only `if (isImeVisible && hasBeenFocused)`, which is the
   contract its KDoc states ("as a touch keyboard is put away"). Verify on the Android emulator with Gboard
   (`platform-verification` skill): select a line, Add → Tab, the tab's field is focused with the keyboard up.

## Tests

`EditorVisualAddTest`: `a tab added from a line typed into takes the focus straight from the line`. Tap the line's words
(`onNode(hasContentDescription(LINE)).performTouchInput { click(…) }` over the words, so a field opens), wait for the
focused set-text node outside any dialog, raise the keyboard (`keyboardHeight = KEYBOARD_HEIGHT`, as
`EditorVisualKeyboardTest` does; `tools/screenshots/CLAUDE.md`, "The keyboard is the test's to raise"), tap the line's own
Add (as the picture test does), then with `mainClock.autoAdvance = false` tap Tab in the menu and, before any frame
is advanced (the focus moves synchronously, the composition does not), assert that the line's field (a set-text node outside any dialog whose text holds `LINE`'s
words) is still focused. Before the fix the tap itself hands the focus to the editor's target (`endTyping()`), so this
fails; it is the desktop's stand-in for Android dropping the keyboard as the focus leaves the text fields. Then restore
`autoAdvance`, wait for a focused set-text node outside any dialog holding `{start_of_tab}` with the keyboard still
raised (the source field's watch then sees no keyboard leaving), save, and assert one `{start_of_tab}` line after
`LINE`'s verse. Whether a frame passes between the line field leaving and the tab's field asking for the focus, and
the keyboard half on a device, stay the emulator check in step 2.
