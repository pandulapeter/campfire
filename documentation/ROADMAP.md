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

## Top priority

All three are to be done in the coming days, in this order, each in a session of its own.

- **Every page of the corpus read as the song it becomes**: the page model is scored on the lines it keeps, but nobody
  has read what the converter then makes of some 2,700 pages. Agents judge each against its page, and the causes behind
  the failures are fixed. Plan: [import-quality.md](plans/import-quality.md)
- **The translations read on the screens they are drawn on**, in all 15 languages, after the correction of 2026-12-22
  read them as text. Plan: [translations-in-context.md](plans/translations-in-context.md)
- **The real Android and iOS apps driven further**: the most serious bugs of the last reviews showed only there, where
  four short flows drive the app. More flows, a random walk on the emulator and the simulator, and live sync on both.
  Plan: [device-testing.md](plans/device-testing.md)

## Long-term

- **The audience screen on a Chromecast**: the song's page on a TV over Google Cast, beside the connected screens and
  windows it is shown on already. Plan: [audience-screen.md](plans/audience-screen.md)
- **Multi-cursor support in the editor**: multiple carets and column selection.
  Plan: [multi-caret-editor.md](plans/multi-caret-editor.md)
- **The sync engine as a library**: sync, its providers, and the storage they need moved into
  app-agnostic `:libs:sync:*` modules, so later apps (a diary, a notes app) could share it and a new provider would be
  one library module. Parked until a second app is being built.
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
  Google's code, so its ticket goes to Google's Issue Tracker (Jetpack Compose, Material3): written, not yet posted. Not to
  be worked around: it waits for a Material release that fixes it.
- **The month above a setlist's date calendar in the wrong order on the desktop** where the language writes the year first
  ("október 2026" for "2026. október" in Hungarian): Compose's desktop code writes it as month and year in every language
  (`PlatformDateFormat.formatWithSkeleton`, with a TODO on it). No ticket found in CMP: written, not yet posted. Not to be
  worked around: it waits for a Compose release that fixes it.
