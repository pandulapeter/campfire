<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Read the review's fixes for regressions

**Kind:** regression read  ·  **Severity:** high  ·  **Platforms:** all

55 commits landed at once, `git log --reverse 9d6279c5e..b71ecc660`. The first 27 had one independent read. The later ones had none, and one of them (the first visit to the web app) made the
onboarding return at every start; the last commit of the range fixes it. Read the unread ones first, each with every caller of what
it changes:

- the web app's first visit (`IsFirstRunUseCase`, `RandomPicksDraw`): an installation updated from an older version, a library
  restored without its preferences, a sync connection that must be forgotten or kept;
- Back on Android 12 and older, the short menus, and the search fields on the web;
- keys, chords, tempos, and titles in Hebrew, where a wrong direction mark could reach a file, an export, or a search;
- the editor's pictures kept for an Undo after Save (`ImageRepositoryImpl`), and the draft shelf's tidying, which now waits for the app;
- the photo's place removed from pictures (`XmpLocation`): no other byte of the picture may change;
- chord names a song defines itself, the key written when a capo changes, and songs twice in a setlist on import.

Skip commits changing only translations. Fix what breaks, as EXECUTION.md says.
