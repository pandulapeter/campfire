<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Hunt in shared links and in saves that are cut off

- Shared links: the song renamed, deleted, or without its pictures since; opened twice; its folder gone; another account connected.
- A save, rename, import, and delete, each ended at every write in turn (a `FileStorage` that fails from the nth call on) and started again: no song,
  setlist, picture, or attachment may be lost or doubled without a word.
- A full and a read-only disk at the same points.
