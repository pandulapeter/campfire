<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Say why nothing plays when Play is pressed on a backing with no chord to play

**Kind:** ux  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingPlayer.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/CLAUDE.md`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/metronome/MetronomeController.kt` (the one place a `BackingPlayer` is built),
`presentation/state/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/messages/Message.kt`, the file that
turns a `Message` into its text (grep `SongGrooveNotWritten`, which the new message follows everywhere), all 15
`presentation/resources/src/commonMain/composeResources/values*/strings.xml`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingPlayerTest.kt`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/SongGrooveEditingTest.kt`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/SongBackingPlaybackTest.kt`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingSessionTest.kt`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/` (one UI test)
**Challenged:** amended — named every place a `BackingPlayer` is built (`MetronomeController.kt`, at 498 of its 500
lines: the new argument is one line and `Message` is already imported there, so nothing else may be added to it; and
the four test builders, each passing `onNothingToPlay = {}` or a counter), and corrected the claim that it can never fire
on song details (it can, for a part whose bars name no chord, and says the truth there).

## Problem

In the song editor's Visual pane, a song with chords and no chart shows the floating pill's Play enabled beside the offer
"A chart of bars… can be made". Pressing it does nothing the user can see: the button shows playing for the moment the
arranger runs, then goes back to Play. The same happens on the Backing screen once its draft holds no bar with a chord
(its Text view can clear the chart). The only trace is a log line. Picture:
`/private/tmp/claude-501/s/645932374384/scratchpad/ux/p-light-05-visual-play.png`.

`BackingPlayer.apply`:

```kotlin
private fun apply(arranged: BackingLoop?) {
    if (!_isPlaying.value) return
    if (arranged == null) {
        val wasOnEngine = isOnEngine
        println("Backing stopped: no chord to play")
        if (wasOnEngine) stop() else end()
        return
    }
```

Disabling Play instead was tried during the review and reverted: the button is the shared tab-chrome button with no
disabled look, the flag would thread through `BackingWorkbench`, `BackingTopControls`, and `BackingControls`, and the M
key would need the same guard.

## Fix

Say it once, where it happens, in the app's snackbar:

1. A new `Message.BackingNothingToPlay` beside `Message.SongGrooveNotWritten`, mapped to a new string
   `backing_nothing_to_play`: "Nothing to play yet. Add a bar with a chord first." (added to all 15 locales, translated;
   the `code-style` skill says how `strings.xml` is read and written).
2. `BackingPlayer` takes one more constructor parameter, `onNothingToPlay: () -> Unit` (no default: a definition's
   constructor has none), called in the branch above only where `!wasOnEngine`, that is, where a press of Play found
   nothing to play. A loop that was playing and lost its last chord to an edit stops as today, without a message: the
   user sees why. `MetronomeController.kt`, the one place the player is built, passes
   `onNothingToPlay = { messageSink.sendMessage(Message.BackingNothingToPlay) },` (it already holds `messageSink` and
   imports `Message`): one line, which leaves the file at 499 of its 500 lines, so write it on one line and add nothing
   else there. The four test builders (`BackingPlayerTest`'s, `SongGrooveEditingTest.player()`,
   `SongBackingPlaybackTest.player()`, `BackingSessionTest`'s) pass `onNothingToPlay = {}`, `BackingPlayerTest`'s a
   counter for the tests below; `tools/screenshots` builds none.
3. The log line stays as the breadcrumb.
4. `ui/backing/CLAUDE.md`: one sentence where the player's stop reasons are listed.

The message is shown by every host (the Backing screen, the editor's pane, song details' groove sheet, song details
itself) since they share the player. On song details it can show only where a play chip's part arranges to nothing (bars
that name no chord), which is the same truth: a chord is what the editor adds; nothing there needs a guard.

## Tests

- Unit, in the player's test: starting a source whose arrangement is null calls `onNothingToPlay` once and leaves
  `isPlaying` false; a playing loop whose update arranges to null stops without calling it.
- UI (`tools/screenshots`, the song editor's package): open a song with chords and no chart on the Visual pane, press
  Play, assert the snackbar's text and that the button reads Play again.
