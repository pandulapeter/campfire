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
- **A pick of several is not said as checked by screen readers**: the cards and chips of which any number can be picked
  (`ChoiceCard` and `SelectableChip` with `Role.Checkbox`, the onboarding's features among them) are `selectable`, so the
  web reads each as unchecked, picked or not. Make them `toggleable`, on every platform.
- **Radio buttons read as unchecked on the web**, picked or not, segmented buttons included: Compose writes
  `aria-checked` only from a `ToggleableState`, never from `Selected` (CMP-8621, open, targeted at 1.14.0). Not to be
  worked around: it waits for a Compose release that fixes it.
- **A whole song pasted into a new song keeps the template too**: the header is then there twice (two titles, tempos,
  and time signatures). Pasted into a new song's untouched template, a text with a title of its own should replace the
  template, as one undo step, and be given only the header lines it lacks, as Paste from clipboard already does
  (`DraftSongFromTextUseCase`). Its title and artist win over the ones typed in the New song form, whose artist is kept
  where the text names none. Lyrics or chords alone still land at the caret.
- **Adding the demo library back asks about its setlist**: deleting a demo song takes it out of the setlist, which the
  import then finds changed and offers to replace or keep twice. Import only the files that are missing, by file name,
  and leave a setlist that is still there as it is. The demo stays in English in every language.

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
