<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation:shell — desktopMain

## `ui/CampfireDesktopApp.kt`

- Dropped files are imported (a folder stands for the files in every folder inside it, to
  `ImportLimits.MAX_FOLDER_DEPTH`; hidden entries left out; unknown names peeked at and read only as an archive or a
  text, never a photo or a recording by its name, else reported as skipped). A drop whose file list can't be read is
  refused, never thrown: an exception out of the target skips the end of the drag session and the window refuses every
  later drag. An archive (picked, dropped, or opened with) is received from
  `Files.newInputStream`, never `FileInputStream`, which Windows opens without delete sharing. Dropped text is a
  pasted song, only where `isNewSongDropAvailable` (read only mode too); a file list wins.

## Warm-up (`ui/SongViewWarmUp.kt`)

- The first song details open of a JVM session costs several times a later one, most of it loading classes. Once the
  library is read, what needs no composition (the song view's classes, the back stack serializer, a demo song's lyrics
  model) runs on `Dispatchers.Default`, sharing no state with the window and only printing a failure. Desktop only:
  Android has its Baseline Profile, iOS and the web are compiled ahead of time.
- The classes are loaded, never initialized, beside the window: two threads initializing classes that need each other
  wait for one another forever.
- Lambdas are compiled as classes on the desktop (`-Xlambdas=class` in `gradle/build-logic`), or the JVM makes each on its
  first use, on the window's thread, where nothing can load it ahead.
- Never warm up by composing the song view offscreen: two scenes on two threads race within Compose, and the app's own
  shared measurements are the main thread's alone.

## Keys (`CampfireViewModel.handleKeyEvent`)

The shortcuts are the common root handler's (`ui/AppKeyboardShortcuts.kt`); the window answers only Escape, which only
it turns into a back event.

- **Escape**, in order: dismiss what is open on top, close the top screen's search, pop the back stack, reset the
  filters of a songs screen left last (`EscapeStep.CLEAR_FILTERS`), or ask `DialogType.ConfirmExit` (an extra Escape is
  a habit, not a decision; the close button and system quit don't ask). Not with Ctrl / Cmd or Alt (`KeyShortcut.BACK`).
  - "Open on top" is `visibleDialog` plus `overlayState.isAnyMenuOpen` (`LocalOverlayState`, also given to sheets a
    screen hosts itself, like the editor's search). A window key handler runs before Compose turns Escape into a back
    event, so missing one here pops the stack behind the modal.
  - Search before the back stack (the Chords tab's query included, which is emptied): selecting a tab rebuilds the stack
    with the songs under it, so Escape would otherwise leave the tab with its search open.
  - `handlePreviewKeyEvent` swallows held-Escape repeats, which would close every screen and then the app.
