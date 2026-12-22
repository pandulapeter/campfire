<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation:feature-editor

The song editor (`ui/screens/songEditor`): its bar and control row over `:presentation:song-view`'s text field
(`ui/chordProField`), quick button rows (`ui/chordProToolbar`), and search (`ui/chordProSearch`), the Visual pane, and the
pictures and attachments it adds. The editor's session (its draft, kept against process death, and Save) is
`:presentation:state`'s `ui/state/editor`; the screen's rules are in `ui/screens/songEditor/CLAUDE.md` and the packages
under it.
