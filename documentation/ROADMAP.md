<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Roadmap

What's planned for Campfire, grouped by area.

## Short-term

- **Notes and breaks in a setlist**: a short note on a song's place in a setlist ("Transpose", "Switch to sound XY"),
  shown in the setlist and on arriving at the song from it. Promised to a user for January 2027. With it, named breaks
  between the songs ("Break", "Second set"), each with a length, and the running time of each set beside the whole
  setlist's. The two are designed together, so that the setlist's format, which sync shares, changes once.
- **Private notes on a followed song**: notes, pictures, and drawings of the reader's own on a song followed through a
  shared link, kept apart from the sender's copy, so that the sender's changes still arrive. An idea so far: how they
  stay in place as the song changes under them is open.
- **MIDI messages sent as a song opens**: a keyboard, an effects unit, or lights follow the song on screen, whatever
  their make. A song has a number per device, and the device's setup turns it into messages. Started: all that sends,
  on every platform but Linux, and a simulator of devices are in `libs/midi`; no screen uses it yet. Linux next, then the
  screens on all of them, one list of every song with its number, learning the message a device sends, the song's tempo,
  and a footswitch turning Campfire's pages.
  Plan: [midi-output.md](plans/midi-output.md)
- **The audience screen on a Chromecast**: the song's page on a TV over Google Cast, beside the connected screens and
  windows it is shown on already. Not in the next release, and begins with a test on a real TV that may end it.
  Plan: [audience-screen.md](plans/audience-screen.md)

## Long-term

- **Column editing in the editor**, on the desktop and desktop browsers: a column of a tab selected, typed over, copied,
  and pasted at once, and carets added by a click. Waits for the web's typing fix under Blocked.
  Plan: [multi-caret-editor.md](plans/multi-caret-editor.md)
- **The sync engine as a library**: sync, its providers, and the storage they need moved into
  app-agnostic `:libs:sync:*` modules, so later apps (a diary, a notes app) could share it and a new provider would be
  one library module. Parked: not to be started until a second app
  that syncs exists.
  Plan: [sync-library-extraction.md](plans/sync-library-extraction.md)

## Blocked

Waiting for a fix in Compose, never worked around unless the entry says so. Each entry starts with its ticket's status
(as of 2026-12-29); the details and the steps to reproduce are in the tickets.

- **Fixed in 1.14.0-alpha01** ([CMP-11034]): an iPhone's suggestions and autocorrection do nothing on the web.
- **Fixed in 1.14.0-alpha01** ([CMP-11116]): a tap that closes the share sheet on an iPad also presses what is under it.
  The ticket is about UIKit's menus: check on that bump that the share sheet is covered too.
- **Fixed in 1.14.0-alpha01** ([CMP-10674]): an iOS crash where the keyboard changes the text by itself as a finger lifts
  off the app. Met on the Visual pane by typing, turning the device, and at once pressing the line's buttons and turning
  back: about one time in ten. Also met there, once, by tapping elsewhere in the words right after typing one that the
  keyboard then corrects.
- **In review, targeted at 1.13.1** ([CMP-11242]): an iOS crash where a text field loses focus while text is still being
  composed (Japanese and Chinese keyboards).
- **In review, targeted at 1.14.0** ([CMP-11241]): an iOS crash on returning to the app.
- **Open, targeted at 1.14.0-alpha02** ([CMP-11260], [CMP-11268]; [CMP-11238] is submitted, with no target): letters
  change places while typing in long songs on the web. The fix lets the page's own scripts go (`app/web/CLAUDE.md`).
- **Open, targeted at 1.14.0** ([CMP-8621]): radio buttons and segmented buttons read as unchecked on the web.
- **Submitted, no target** ([CMP-11291]): a letter typed as the Visual pane moves to another line can be lost in Chrome.
- **Submitted, no target** ([CMP-11299]): autocorrection stays on in web fields that switch it off. Once CMP-11034's fix
  is in, check that iOS does not rewrite chords and directives in the editor.
- **Submitted, no target** ([CMP-11324]): on the web, a word still being composed (phone keyboards, Korean) is written twice
  in the editor's Text pane when a button is pressed, Save among them.
- **Submitted, no target** ([CMP-11331]): the iPhone's keyboard drops on every Enter in the Visual pane, losing letters.
- **Submitted, no target** ([CMP-11349]): the date calendar's heading puts the month before the year on the desktop in
  every language.
- **Submitted, asked for in 1.13.1** ([CMP-11358]): holding the space bar to move the cursor in the editor's Visual pane
  closes the iPhone app. The cause is fixed in 1.14.0-alpha01 ([CMP-10073]), read in its source, not run.
- **Submitted, no target** ([CMP-11359]): typing a long song's title or artist in the editor fills the memory with copies
  of the song (iOS, desktop, and the web).
- **In review, no target** ([skiko#1400]): on macOS the dock stands still in the growing window as a song goes fullscreen,
  since macOS animates a picture of the frame before it. `skiko.rendering.macos.metalSynchronousLiveResize` draws the new
  size in time for the picture, but makes dragging the window's edge stutter. Once the fix is in, measure an edge drag
  with it on and off; if it is as smooth, switch it on, and on macOS have the bars and the song at their rest at once from
  `windowEnteringFullScreen` to `windowEnteredFullScreen` (and on the way out) instead of gliding (`ProvideWindowPhase`).
- **Submitted, no target** ([CMP-11364]): on a Mac, Ctrl+K in a text field with the caret after trailing spaces closes the
  app (`IllegalArgumentException`, "Expected lengthBeforeCursor and lengthAfterCursor to be non-negative"). Only a field
  that holds its text as a value does it, one with a `TextFieldState` does not.
- **Submitted, no target** ([CMP-11366]): on the desktop, Japanese, Chinese, and Korean input stops working in a text
  field once a sheet or dialog with a text field closes over it (Find in the editor, New song over the songs search).
- **Submitted, no target** ([CMP-11371], a sibling of [CMP-11366]): on the desktop, and by its source on the web, an accent
  or a letter from an input method is written into a focused text field under a sheet or dialog that has no focused field
  of its own, where plain keys are not. Seen with the filter sheet opened by code over the songs search. Pressing its
  button takes the focus from the field first, so it should be rare.
- **Submitted, no target** ([CMP-11367]): with VoiceOver on iOS, one swipe up or down on a slider without steps jumps to
  the end of its range (tempo, scrolling speed). Read in Compose's source, not run.
- **Submitted, asked for in 1.13.x** ([CMP-11368]): each visit to the editor's Text pane keeps a whole closed song page
  in memory until the song is left (57 MB of a 2,800-line song on the desktop, up to 190 MB on iOS). Fixed in androidx
  1.14.0-alpha03; once a JetBrains release has it, repeat ten visits on iOS.
- **Submitted, no target** ([CMP-11372]): on the web, a pen's stroke can end halfway with a dot, as Chrome sends a mouse's
  event under the pen and Compose takes the pen for lifted. Met once, by the web flows on a slow machine, which wait for
  a screen standing still since.
- **Submitted, no target** ([Google 601553069]): a composable that returns early from what an inline call is made on
  crashes (`Start/end imbalance`) where that call's lambda is composable, as in
  `ifEmpty { return }.map { stringResource(it.label) }`. The one entry here that is worked around, on the owner's word: it
  closed the app on opening the keyboard shortcuts with Songs, Setlists, Chords, and Scales switched off. Once the fix is
  in, remove the workaround: `ShortcutRowItem` (`KeyboardShortcutsSheet.kt`) goes back to that form, which
  `AppKeyboardShortcutsTest` holds.
- **Assigned, no target** ([Google 600040408]): the date calendar's two-digit days lose their second digit at the largest
  text size.

[skiko#1400]: https://github.com/JetBrains/skiko/pull/1400
[CMP-8621]: https://youtrack.jetbrains.com/issue/CMP-8621
[CMP-10073]: https://youtrack.jetbrains.com/issue/CMP-10073
[CMP-10674]: https://youtrack.jetbrains.com/issue/CMP-10674
[CMP-11034]: https://youtrack.jetbrains.com/issue/CMP-11034
[CMP-11116]: https://youtrack.jetbrains.com/issue/CMP-11116
[CMP-11238]: https://youtrack.jetbrains.com/issue/CMP-11238
[CMP-11241]: https://youtrack.jetbrains.com/issue/CMP-11241
[CMP-11242]: https://youtrack.jetbrains.com/issue/CMP-11242
[CMP-11260]: https://youtrack.jetbrains.com/issue/CMP-11260
[CMP-11268]: https://youtrack.jetbrains.com/issue/CMP-11268
[CMP-11291]: https://youtrack.jetbrains.com/issue/CMP-11291
[CMP-11299]: https://youtrack.jetbrains.com/issue/CMP-11299
[CMP-11324]: https://youtrack.jetbrains.com/issue/CMP-11324
[CMP-11331]: https://youtrack.jetbrains.com/issue/CMP-11331
[CMP-11349]: https://youtrack.jetbrains.com/issue/CMP-11349
[CMP-11358]: https://youtrack.jetbrains.com/issue/CMP-11358
[CMP-11359]: https://youtrack.jetbrains.com/issue/CMP-11359
[CMP-11364]: https://youtrack.jetbrains.com/issue/CMP-11364
[CMP-11366]: https://youtrack.jetbrains.com/issue/CMP-11366
[CMP-11367]: https://youtrack.jetbrains.com/issue/CMP-11367
[CMP-11368]: https://youtrack.jetbrains.com/issue/CMP-11368
[CMP-11371]: https://youtrack.jetbrains.com/issue/CMP-11371
[CMP-11372]: https://youtrack.jetbrains.com/issue/CMP-11372
[Google 600040408]: https://issuetracker.google.com/issues/600040408
[Google 601553069]: https://issuetracker.google.com/issues/601553069
