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
- **Page model retrained with Indian songs, and with more pages in every app language** (about 100 song pages each,
  Hungarian 150): both models gated over two seeds each (about 3 days on the GPU), shipped only if Ultimate Guitar and
  every language hold up and the Indian pages crop well.
  Plan: [page-model-indian-retrain.md](plans/page-model-indian-retrain.md)
- **The song editor's Visual pane at parity with Text**: everything Text can do done on the song as it is drawn,
  reviewed for what is still Text's alone (lines continued over several, a chord row's marks, a block holding a grid
  and lyrics, directives, comments, tabs, and pictures).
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
- **External monitor support**: an audience screen (a projector, a TV, or a monitor) showing the song in big text,
  with the app as the controller. Plan: [audience-screen.md](plans/audience-screen.md)
- **Batched Dropbox uploads**: a first upload sends one request per file and is slowed by Dropbox's rate limits
  (measured 2026-12-09: about 1.9 files a second, a quarter of the uploads refused and retried, 1,050 files in 554 s
  against 308 s on Google Drive). Upload sessions (`upload_session/start` per file, then `upload_session/finish_batch_v2`
  per hundred or so, each entry keeping its own add-or-update revision, so conflicts stay per file) would remove most of
  that. It adds a batch upload to the provider contract and records a file in the index only once its batch commits, so
  it comes after 6.0.0, measured again first, since the back-off is now shared by all requests.
- **Google Drive: a library folder restored from the trash repaired faster and visibly**: measured after the fixes, each
  device took 80–275 s and 775–2,472 requests to repair about 1,300 restored deleted songs, showed no progress during
  the listing, and every connected device made the same repair at once. Progress during the listing's repairs, trash
  calls through Drive's `/batch` endpoint, and no repeating of a repair another device is making.
- **A device following another device's large upload runs once, not per file**: while 1,000 files were uploaded
  elsewhere, a follower started about 540 full runs, each with a listing, one per change-feed event. A burst of file
  events should settle as deletions already do (`SyncRemoteWatcher.awaitQuietFeed`), with a threshold so that a single
  song edited elsewhere still arrives in seconds.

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
