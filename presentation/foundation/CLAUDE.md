<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation:foundation

What every screen stands on and that draws nothing of its own: the app's scope and version (the root package), the
`mapper`s from the domain models, the theme and its fonts (`ui/theme`), the platform's answers behind `expect`/`actual`
(`ui/platform`: files, pictures, the clipboard, links, haptics, the log), search matching (`ui/search`), and progress
tracking (`ui/progress`). Each package's rules are in its own `CLAUDE.md`.

- `PresentationFoundationModule` (`Module.kt`) builds the `ApplicationScope` and scans this module's platform
  definitions; `:app:di` names it beside the other `:presentation` modules' own.
- `CAMPFIRE_VERSION_NAME` is generated from `campfire.versionName` (`generateVersionFile` in `build.gradle.kts`).
