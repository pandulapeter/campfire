<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation:feature:widget

What the home screen widgets (Android, iOS) are given (`ui/widget`): the snapshot the app writes in its language and
theme, the cover thumbnails it names, the decisions the widgets call (`randomPicksContent`, `setlistContent`), and on
Android the widgets' setup screens. The shell exposes it (`api`), since the platforms hand the app their widget files.
The rules are in `ui/widget/CLAUDE.md`.
