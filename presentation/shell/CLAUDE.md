<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation:shell

The shell: the `ui` package itself (`CampfireApp`, `CampfireScreens`, the view model, the holders each screen gets) and
`chrome`, on top of the shared modules and every feature module (`presentation/CLAUDE.md`). The apps depend on this
module alone.

- **Platform shells** (the `ui` package of each platform source set) only do what common Compose cannot; anything
  non-trivial belongs in `commonMain` (`expect`/`actual`, `:presentation:foundation`'s `ui/platform/`). Each provides
  `LocalFilePicker` (on Android and iOS with the photo library too), a `Flow` of files the OS handed over ("open with",
  share), and drops; Android's also shared texts, iOS's the share extension's `InboxShare`s.
