<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation:feature-backing

The Backing screen (`ui/screens/backing`): the groovebox, a backing track played over a chord grid while its style is
edited as a step grid (the song editor's Backing pane shows the same workbench on a song's own file). The chord lane
and its sheets are `:presentation:song-view`'s `ui/chart`, and the workbench is its `ui/workbench`. The draft it edits, the arranger, and the player are `:presentation:music`'s
`ui/backing`, whose `CLAUDE.md` holds their rules; the plan is `documentation/plans/backing-track.md` (steps 7 and 8).
