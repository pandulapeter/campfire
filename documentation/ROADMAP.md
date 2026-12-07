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
- Fast scroller glitch when the scrollable area is too small (fresh install for example on a mobile device)
- **Google Drive sync**, as a second provider beside Dropbox. The spikes passed, and the provider's folders, files,
  change feed, and shared copies are on `main`, offered nowhere yet; sign-in is next, then the picker, the strings, and
  the new link format.
  Plan: [google-drive-sync.md](plans/google-drive-sync.md)
- **Page model retrained with Indian songs**: the full recipe, both models gated over two seeds each (about 43 hours on
  the GPU), shipped only if Ultimate Guitar and every language hold up and the Indian pages crop well.
  Plan: [page-model-indian-retrain.md](plans/page-model-indian-retrain.md)
- **Backing tracks**: synthesized guitar, bass, pad, and drums playing a grid's chords in any style, on the metronome's
  clock; built-in styles and custom ones, stored as standard ChordPro (a grid) with the style in Campfire's own
  directives; played first on a Backing screen of its own, a groovebox where a style is built step by step while it
  loops, then inside a song. Plan: [backing-track.md](plans/backing-track.md)
- **Auto scroll through a setlist**: a song scrolling by itself keeps playing when the setlist moves on to the next
  song (by a swipe or a step past the end), never moving on by itself at a song's end
  ([#17](https://github.com/pandulapeter/campfire/issues/17)).
- **A lead-in before auto scroll**: a song started from its top holds still while the lines above the reading line
  are played at its pace, so nothing moves before it is read and a written intro is waited out; the countdown includes
  the hold and the button shows playing throughout, so it never looks stuck. It works from the song's pace and needs no
  setting; an extra lead-in per song only if the hold proves too short for unwritten intros
  ([#17](https://github.com/pandulapeter/campfire/issues/17)).

## Short-term

- Add ability to make notes / markups on music
- **External monitor support**: an audience screen (a projector, a TV, or a monitor) showing the song in big text,
  with the app as the controller. Plan: [audience-screen.md](plans/audience-screen.md)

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
