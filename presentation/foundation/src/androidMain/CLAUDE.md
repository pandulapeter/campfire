<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation:foundation — androidMain

- **Install referrer**: read once, on a first launch only, off the main thread, given up on after ten seconds. Only a
  `campfire_link=<payload>` that `ShareLinks` reads is taken; Play's own `utm_source` and campaigns are ignored, as is a
  device without Play. No flag is kept: the first run's preferences write already ends first launches.
- `platform/SyncNotificationPermission.kt` lives here rather than in `:app:android` because a composable can get the
  activity, a result launcher, and the lifecycle itself.
- **Notification permission** is asked the moment sync becomes connected: a foreground service started without it keeps
  the run alive but silently drops its notification, so the run can't be followed or stopped. The answer is ignored (a
  refusal costs only the notification); asked once per launch while connected and missing, and Android stops showing it
  after a second refusal. The metronome's media session notification is exempt.
- **Microphone refusal for good** is kept in a `SharedPreferences` file of its own (`microphone_permission`), which the
  backup rules' allow-lists leave behind: it belongs to this installation, and a restore carrying it would offer only
  the settings for a question the new phone would still show.
- **File picker**: a singleton the launchers of every composition attach to, so a result survives Activity recreation
  under the picker. Launchers are taken at launch time, not when the pick began (a recreated Activity has unregistered
  the old ones). A result after *process* recreation is still acted on: picks join `filesToImport`, exports are filled
  from `cacheDir/pending_export`, which is the export's own file moved there (a rename, no copy), as a share's is moved
  into `cacheDir/shared`. A song is exported as `application/octet-stream`: storage providers append `.txt` to a
  `.cho` saved as text.
- **Archives are staged** (`ImportedFiles.android.kt`): each URI is opened once through
  `acquireUnstableContentProviderClient(uri).openFile`, never `openInputStream`, whose stable reference takes Campfire
  down with a dying provider; its head decides, and an archive's copy starts at once from that open stream, which reads
  on after the grant (the activity's, or a drop's permissions) is gone. A copy shorter than `OpenableColumns.SIZE` is
  unreadable (a dead provider's pipe reads as a clean end).
