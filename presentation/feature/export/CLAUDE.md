<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation:feature:export

The export screen (`ui/screens/export`): the print preview and its options, a song's or a setlist's files, the
library's archive, and the shared link with its QR code, shown over the app by `ExportHost`. `ExportController` is its
state, built by the view model and reached by Settings through `SettingsHolders`' two function fields.
`PresentationExportModule` holds its use case bundle (`ExportUseCases`) for `:app:di`. The screen's rules are in
`ui/screens/export/CLAUDE.md`.
