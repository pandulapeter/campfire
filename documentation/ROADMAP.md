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
- Section expand / collapse: bring back single-click folding. Folding should be disabled in Performance mode
- Chords bottom sheet - FAB side padding should be improved
- Drive sync test: Remove the Google account from an Android device while connected; it may retry as "network" forever instead of
  showing a failed connection.
- Check debug build Dropbox redirect on Android from the Onboarding screen (with process death too)
- Inactive Tuner / Metronome FABs on the Song detail screen don't have enough contrast with some light themes
- Drive sync test: Permanently delete the Campfire folder in Drive while the desktop app is open; sync may fail until restart.
- **Google Drive sync**, as a second provider beside Dropbox. Built and on `main`, offered by every build with its keys
  (the next release ships it, with the website's `drive-links` branch); every live check done.
  Plan: [google-drive-sync.md](plans/google-drive-sync.md)
- **Page model retrained with Indian songs, and with more pages in every app language** (about 100 song pages each,
  Hungarian 150): both models gated over two seeds each (about 3 days on the GPU), shipped only if Ultimate Guitar and
  every language hold up and the Indian pages crop well.
  Plan: [page-model-indian-retrain.md](plans/page-model-indian-retrain.md)
- **Backing tracks**: a synthesized band (drums, bass, plucked strings, keys, mallets, and a pad) playing a grid's
  chords in any style, on the metronome's
  clock; built-in styles and custom ones, stored as standard ChordPro (a grid) with the style in Campfire's own
  directives; played first on a Backing screen of its own, a groovebox where a style is built step by step while it
  loops, then inside a song. Custom grooves are saved in the library and synced, a song holding a copy of the one it
  plays. Left before the release (the plan's steps 9c and 10): the words heard lit, a folded section's pill showing its
  progress, Edit backing joined with Edit song, the Play chip's spacing, then fills, swing, and a tempo and meter per
  section. Plan: [backing-track.md](plans/backing-track.md)
- **ABC tunes played**: a song's `abc` block heard at its place in the backing, its notes on a melody voice and the
  band on its chord symbols, timed by the bundled abc2svg; played from its heading, the note heard lit, and a lyric
  section sung over it with its guide melody. Plan: [abc-playback.md](plans/abc-playback.md)
- **Tabs played**: a tab heard on its own instrument where its bars are written evenly enough to read their rhythm (a
  bar that is not stays silent), at its place in the song when its file asks, or looped by itself to practice a
  picking pattern; the note heard lit. Plan: [tab-playback.md](plans/tab-playback.md)
- **A lead-in before auto scroll**: a song started from its top holds still while the lines above the reading line
  are played at its pace, so nothing moves before it is read and a written intro is waited out; the countdown includes
  the hold and the button shows playing throughout, so it never looks stuck. It works from the song's pace and needs no
  setting; an extra lead-in per song only if the hold proves too short for unwritten intros
  ([#17](https://github.com/pandulapeter/campfire/issues/17)).

## Short-term

- Add ability to make notes / markups on music
- **An interactive editor beside the text**: the editor's Preview (or a tab of its own beside it) becomes a place to
  edit the song as it is drawn, reusing the controls built for the Backing screen's chart and the chord pickers: a
  chord picked, moved over another syllable, or removed; a section renamed, repeated, moved, or removed; a line or a bar
  added; every change written into the ChordPro text the other tab shows, with Undo and Redo shared between the two.
  The text field it reuses lives in `:presentation:song-view` already; the chart's controls move there when Edit
  backing is joined with Edit song (step 9c of the backing plan), which is this editor's first part.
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
