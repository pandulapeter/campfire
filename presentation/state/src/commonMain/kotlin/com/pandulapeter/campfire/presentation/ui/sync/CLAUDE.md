<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation — ui/sync

- A consent's answer is shown only onto a stack nobody has built on since start (home, Settings, or an owed onboarding
  still on page one, moved to its Sync page), where Connect was tapped (`SyncConsentOrigin`). The export screen (`SyncConsentOrigin.Export`)
  is reopened on Link over whatever stack the start has, once the library holds the item. The origin is kept in the
  web's session storage, where every consent ends in a fresh start, and in the saved state, where Android restores the
  back stack but not the export screen, a dialog. The answer's screen is shown when the redirect is found, not when the
  exchange ends, and shows `Connecting` until it does.
- `rememberSyncNotifications` only reports "nothing to show" after showing something; otherwise opening the app onto a
  background run would stop the Android service.
- A run on every ON_START but the process's first (the launch's run is the restore's), counted in saved state keyed
  to the process (`AppReturnEffect`), so an activity recreated by a configuration change still runs on its first start
  and one restored after process death does not; the folder watched while STARTED.
- The window's progress bar (`ui/progress`) is the only sign of a run outside Settings, for every run with files to
  transfer or absences to confirm (`SyncProgress.isChecking`, "Checking 120 of 2,700 files…" in Settings and the
  notifications), automatic ones included.
- On a first run the stored credentials are forgotten inside `startRestoring`'s coroutine,
  before `restore` reads them.
