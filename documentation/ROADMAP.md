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

## Bugs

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
- **What is picked is never said by a screen reader on the web**: every radio button and every chip or card with a
  checkbox's role (the theme, Visual / Text, the onboarding's answers) reads as unchecked, picked or not. Compose's web
  accessibility says `Selected` as `aria-selected`, which those roles do not take, and writes `aria-checked` only from a
  `ToggleableState` (1.13.0, and still so on its main branch in December 2026). Report it, and until it is fixed say the
  state both ways on the web, from one shared modifier. A pick of several (`ChoiceCard`, `SelectableChip` with
  `Role.Checkbox`) should be a `toggleable` on every platform.
- **A whole song pasted into a new song keeps the template too**: the header is then there twice (two titles, tempos,
  and time signatures). Pasted into a new song's untouched template, a text that declares a header of its own should
  replace the template, as one undo step, and be given only the lines it lacks, as Paste from clipboard already does
  (`DraftSongFromTextUseCase`). Lyrics or chords alone still land at the caret.
- **The demo setlist is in English in every language**: plant its title and description in the app's language, under the
  same file name, with the planted hash sync compares taken from what was written. A language picked later leaves the
  setlist as it is: by then it is the user's file.

## Website

- **Say what sets Campfire apart in the hero**: the backing band that plays a song's own chords is one word in the line
  above the headline and a section further down; the headline and the sentence under it speak only of a songbook. Name
  it there, in every language, and show it in one of the hero's screenshots.

## Long-term

- **Notes and markups on music**: the ability to make notes and markups on a song's music.
- **External monitor support**: an audience screen (a projector, a TV, or a monitor) showing the song in big text,
  with the app as the controller. Plan: [audience-screen.md](plans/audience-screen.md)
- **Multi-cursor support in the editor**: multiple carets and column selection.
  Plan: [multi-caret-editor.md](plans/multi-caret-editor.md)
- **The sync engine as a library**: sync, its providers, and the storage they need moved into
  app-agnostic `:libs:sync:*` modules, so later apps (a diary, a notes app) could share it and a new provider would be
  one library module. Parked until a second app is being built.
  Plan: [sync-library-extraction.md](plans/sync-library-extraction.md)
