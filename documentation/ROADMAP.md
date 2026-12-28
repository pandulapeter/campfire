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

## In progress
- **A song's fullscreen mode filling the screen on Windows**, where it only hides Campfire's own bars so far. Plan:
  [song-fullscreen.md](plans/song-fullscreen.md)
- Text size and layout mode should be saved by screen size (foldable support)
- **The website after the Settings redesign**, with the release that ships it: sync, Sync preferences, and shared links are
  now under Settings → Sync, no longer Settings → Library (importing, deleting the library, and Recently deleted stay
  there). The sync guide (`support/sync-devices`) and the privacy policy's "Stop sharing everything" still say Library, in
  every language (`i18n`), and the guide's picture (`guide-sync-devices`) shows the old tabs.

## Short-term

- **MIDI messages sent as a song opens**: a keyboard, an effects unit, or lights follow the song on screen, whatever
  their make. A song has a number per device, and the device's setup turns it into messages. Started: all that sends,
  macOS's and Windows' MIDI included, and a simulator of devices are in `libs/midi`; no screen uses it yet. iOS, Android,
  the web, and Linux next, then the screens on all of them, learning the message a device sends, the song's tempo, and a
  footswitch turning Campfire's pages.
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

Waiting for a fix in Compose Multiplatform.

- **Typing in long songs on the web**: letters can change places on slow computers, as they also did before 6.1.0: a
  regression of Compose 1.13, reported and reproduced there (CMP-11260, CMP-11268, CMP-11238). Not to be worked around
  any further: it waits for a Compose release that fixes it, which then lets the page's own scripts go
  (`app/web/CLAUDE.md`). Safari on a Mac and on an iPhone (simulator) keeps every letter, line break, and Backspace in
  order in a song of 2,000 lines. In Chrome, a letter typed the moment the Visual pane moves to
  another line can also be lost: the browser's field behind Compose's has no height yet (CMP-11291, reproduced there).
- **An iPhone's suggestions and autocorrection on the web**: a suggestion tapped above the keyboard, or a word iOS
  corrects on a space, stays as it was typed, and what is typed next can land in the wrong place, inside a chord too.
  A regression of Compose 1.13 (CMP-11034), fixed in 1.14 and not expected in 1.13.1. Not to be worked around: it
  waits for 1.14. Compose also leaves autocorrection on in fields that switch it off (reported as CMP-11299), which
  1.14.0-alpha01 does not change: once corrections apply again, check on that bump that iOS does not rewrite chords and
  directives in the editor.
- **Memory while a long song's title or artist is typed in the editor** (iOS, desktop, and the web): every letter leaves a
  laid-out copy of the whole song in a cache of Skia's that counts 128 texts, whatever their length, because the title
  above the editor changes with it; typing in the lyrics no longer does. A plain text field with a letter counter does
  the same (reported as [CMP-11359](https://youtrack.jetbrains.com/issue/CMP-11359)). Not to be worked around: it waits
  for a Compose release that fixes it.
- **Compose 1.13.1, once it is released**: it fixes a crash on iOS where a text field loses focus with text still being
  composed, as Japanese and Chinese keyboards do (CMP-11242, met by about 1% of another app's users). Take it with the
  Skiko it names; the sibling crash on returning to the app (CMP-11241) waits for 1.14.
- **Radio buttons read as unchecked on the web**, picked or not, segmented buttons included: Compose writes
  `aria-checked` only from a `ToggleableState`, never from `Selected` (CMP-8621, open, targeted at 1.14.0). Not to be
  worked around: it waits for a Compose release that fixes it.
- **The iPhone's keyboard dropping on every Enter in the editor's Visual pane**, and coming back, so that what is typed
  meanwhile is lost: Compose closes the keyboard at once when the field that has it leaves the page, instead of after the
  moment it otherwise leaves the next field to take over (`TextInputHolder.remove()`; reported as CMP-11331). In 6.2.0
  too. Compose's native text input does not have it, but is off by default in releases. Not to be worked around: it waits
  for a Compose release that fixes it.
- **A tap that closes the share sheet on an iPad also presses what is under it**: Compose does not give way to the tap
  UIKit closes a popover with. Reported for UIKit's menus and fixed in 1.14 (CMP-11116): check on that bump that the share
  sheet is covered too. Not to be worked around.
- **Most two-digit days of a setlist's date calendar losing their second digit at the largest text size** (20 and 22 to 26
  all read 2): Material's `DatePicker` lays every day out in a fixed 40 dp, where a wider number breaks between its digits.
  Google's code, reported in Google's Issue Tracker (issuetracker.google.com/issues/600040408). Not to be worked around: it
  waits for a Material release that fixes it.
- **The month above a setlist's date calendar in the wrong order on the desktop** where the language writes the year first
  ("október 2026" for "2026. október" in Hungarian): Compose's desktop code writes it as month and year in every language
  (`PlatformDateFormat.formatWithSkeleton`, with a TODO on it; reported as CMP-11349). Not to be worked around: it waits
  for a Compose release that fixes it.
