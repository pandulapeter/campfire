<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->


# :presentation — ui/dialogs/labels

- **No Save**: Manage tags / languages write every tap as it happens, on the file as on disk (into the editor's text
  when opened from the editor), and a tap again undoes it; closing just closes. What is typed into the tag field is
  only a search until entered (Done or the create row), so letters left there write nothing. No success snackbar:
  the ticks say it; a failure still has one.
- They run on `BulkLabelDraft`: a half-ticked row cycles on → off → half, and half puts each song back as it was when
  the sheet opened (`BulkRowWrite`), `NonCancellable` once started.
- `ImportTagsSheet`'s taps change the review's choice; the import writes them.
- A tag's color is written at once too: it belongs to the tag library-wide.
- Rows hold their order while open (`inHeldOrder`, until the sort is changed): a tap's write moves its label up the
  library's usage order, and a row reordering under the finger that ticked it is worse than a stale order. Language
  search matches names and codes (`HUN`, `hu-HU`).
