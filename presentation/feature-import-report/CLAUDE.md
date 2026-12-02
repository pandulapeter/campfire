<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation:feature-import-report

The import screen (`ui/screens/importReport`): its loading and failure stages, the review, and the report of what was
imported, and the sheet that brings a page left unread over by hand (`ui/dialogs/pageLink`). The import itself (the
queue, the preparation, the write) is `:presentation:state`'s `ui/state/importing`; `presentation/CLAUDE.md` holds the
text and document imports' rules, the screen's own are in `ui/screens/importReport/CLAUDE.md`.
