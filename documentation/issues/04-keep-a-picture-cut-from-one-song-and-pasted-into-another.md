<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Keep a picture cut from one song and pasted into another

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `data/repository/implementation/…/ImageRepositoryImpl.kt`, its tests and `CLAUDE.md`; `presentation/state/…/state/editor/EditorImages.kt`

## Problem
Open a song with a picture in the editor, cut its `{image: …}` line, and save. Open another song, paste the line, and save: the picture is
gone, since the first save deleted the file nothing named any more, and its copy on the draft shelf went as the first editor closed.

## Fix
Keep what a save prunes on the draft shelf until the process ends or the next launch tidies it, instead of only while that editor is open, and
take it from there on any save that names it. Never bring a picture back for a song deleted on purpose. Drop this plan if the shelf's budget or
sync makes that wrong; say why in the report.

## Tests
`ImageRepositoryImplTest`: prune by saving one song, then save another naming the same picture.
