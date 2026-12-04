<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Show the labels still cut short on phones

**Kind:** bug  ·  **Severity:** low  ·  **Platforms:** all

A sweep of the offscreen app in all 15 languages at 360 dp found these cut with an ellipsis. Sheet titles now shrink (`SheetHeader`), so only
these are left; check each still happens first, and fix it by a shorter translation where one is natural, else with `ShrinkToFit`:

- `duplicate` in Greek, as a menu entry and as a sheet's button;
- `import_review_tags_subtitle` in Portuguese, Polish, Slovak, German, Czech, and Spanish (about a third of it shows);
- the search hint `scales_search` in French, Dutch, German, Spanish, Portuguese, Hungarian, and Slovak;
- in Hebrew on the desktop, the entries of the editor's Insert menu and the scale families, which are a pixel short.

`checklist_selected` was reported too, by the same share in every language: probably measured while its bar animates in, so look before fixing it.
