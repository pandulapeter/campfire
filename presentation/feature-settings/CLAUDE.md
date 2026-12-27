<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation:feature-settings

Settings (`ui/screens/settings`: its categories, the Sync, Library, Features, and About pages, the Preferences' drawn from
`:presentation:music`'s pages), the About dialogs and the open source licenses (`ui/dialogs/about`), the keyboard
shortcuts sheet (`ui/dialogs/shortcuts`), and the update gate (`ui/update`: Play's in-app update flow on Android, and
the daily update check of every native build, whose `UpdateChecker` is this module's one Koin definition,
`PresentationSettingsModule`). Each package's rules are in its own `CLAUDE.md`. The export screen Settings opens is
the export feature's, reached through two function fields of `SettingsHolders`.

- `update/AppUpdate.android.kt` lives here rather than in `:app:android` because a composable can get the activity, a
  result launcher, and the lifecycle itself.
