<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Hunt for data loss in the editor and the library's files

**Kind:** hunt  ·  **Severity:** high  ·  **Platforms:** all

The review found three ways to lose a song's pictures and attachments here, so there may be more. With the UI tests of
`tools/screenshots` and the unit tests, try: Save, Undo, and Redo in every order with pictures and attachments; a rename while a save
is running; two songs whose titles give the same file name; the app ended during each of them and its draft restored; a full or
read-only disk; a setlist naming a song that is renamed, duplicated, and deleted; the clear and paste buttons in every form.
