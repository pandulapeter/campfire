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

- **Top priority: releases prepared before they are published**: tests, store builds, and screenshots are finished ahead of
  time, so that publishing takes minutes, needs no macOS runner, and can be repeated store by store.
  Plan: [release-preparation.md](plans/release-preparation.md)
- **The full gate of the plain page model**: five held-out folds of the two-model ensemble that now crops pastes and
  documents, as the baseline for later retrains; about ten hours on the GPU, started from a copy-paste prompt.
  Plan: [page-model-full-gate.md](plans/page-model-full-gate.md)
- **Releasing Slovak, Ukrainian, and Dutch**: the owner's steps around the release that ships them (titles to
  reserve, the website to push, images to upload by hand).
  Plan: [release-new-languages.md](plans/release-new-languages.md)
- Add ability to make notes / markups on music
- **External monitor support**: an audience screen (a projector, a TV, or a monitor) showing the song in big text,
  with the app as the controller. Plan: [audience-screen.md](plans/audience-screen.md)
- **Google Drive sync**, as a second provider beside Dropbox. The groundwork landed for v5.1.0; spikes S1–S5 are next.
  Plan: [google-drive-sync.md](plans/google-drive-sync.md)

## Long-term

- **Importing sheet music from MusicXML** (`.musicxml` and `.mxl`, which every notation app exports) as a song with
  its notation and, where the score has lyrics, a chord sheet of its verses; PDF sheet music stays out (it needs OMR).
  Plan: [musicxml-import.md](plans/musicxml-import.md)
- **Multi-cursor support in the editor**: multiple carets and column selection.
  Plan: [multi-caret-editor.md](plans/multi-caret-editor.md)
- **The sync engine as a library**: sync, its providers, and the storage they need moved into
  app-agnostic `:libs:sync:*` modules, so later apps (a diary, a notes app) could share it and a new provider would be
  one library module. Parked until a second app is being built.
  Plan: [sync-library-extraction.md](plans/sync-library-extraction.md)
