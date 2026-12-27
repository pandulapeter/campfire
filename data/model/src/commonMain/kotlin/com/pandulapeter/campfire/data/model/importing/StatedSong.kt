/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.importing

/**
 * A song a web page states for search engines, in its JSON-LD rather than in its text: its [title], and its [artist]
 * (whoever wrote it where no performer is stated, null for neither). It may as well be another song the page links to.
 */
data class StatedSong(
    val title: String,
    val artist: String?,
)
