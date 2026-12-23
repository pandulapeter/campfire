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

- **Drawings over several lines or words**, before drawing is first released, since it adds to what a song file stores: a circle
  around two lines, or a bracket beside a verse, no longer fits once the line spacing changes, the chords are hidden, or a
  line wraps differently, and a circle around several words does not widen with them. Such a stroke has to remember the first
  and the last thing it covers and stretch between them. It starts with checking drawings against everything that changes a
  song's layout, in the PDF too, as line spacing was missed so far.
  Plan: [drawing-tall-strokes.md](plans/drawing-tall-strokes.md)
- **Choosing what a ChordPro export contains**: options on the export screen to leave out what mostly matters to
  Campfire, so the files are clean for other apps: tags, attachments, images, drawings, and backing information, each on
  its own. For one song's file and for the zip of several songs, a setlist, or the whole library. Everything is kept
  unless switched off, and the songs in the library are never changed.
- **Preferences of the audience screen's own**: an Audience page in Settings, opened from the screen's pill too, with a light
  or dark background and switches for the section names, the sections with nothing to sing, and the song's title.
  Plan: [audience-screen-preferences.md](plans/audience-screen-preferences.md)
- **An audience screen read from a distance**: the section or the lines being played instead of the whole page, following
  the performer, with motion between lines.
  Plan: [audience-screen-views.md](plans/audience-screen-views.md)
- **The audience screen on a Chromecast**: the song's page on a TV over Google Cast, beside the connected screens and
  windows it is shown on already. Plan: [audience-screen.md](plans/audience-screen.md)
- **A background behind chords**: a switch in the Song preferences, off by default, that draws each chord above the
  lyrics on a rounded background in the song's `{chordcolour}`, else the theme's accent color, its name in whichever
  color reads on that. The chord a backing is playing has to stand out from the rest, and words should move apart as
  little as possible. The onboarding's setup asks about it too, together with Show chords inline (in Settings only so
  far), on the page about chords, whose preview shows both.
  Asked for in [#37](https://github.com/pandulapeter/campfire/issues/37).

## Long-term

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
  order in a song of 2,000 lines.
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
