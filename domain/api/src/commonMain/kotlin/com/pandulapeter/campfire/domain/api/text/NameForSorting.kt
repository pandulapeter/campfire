/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.text

import com.pandulapeter.campfire.data.model.song.Song

/**
 * [name], a song's title or an artist's, as the lists are sorted by it where its song says nothing else: "The Beatles" as
 * "Beatles", under B. The article is left out rather than moved to the end, where it would put "The Weight" after "The
 * Weight (Live)". Any other name as it is, "The" alone included. To be folded for sorting
 * ([NormalizeTextUseCase]) only after this, since the French "Thé" is no article and folds into one.
 *
 * Only "The": most songs do not say what language they are in, and an artist's is never known, so an article of any other
 * language would misfile the names that merely start like one ("Die Another Day", "Los Angeles").
 */
fun nameForSorting(name: String): String {
    val trimmed = name.trim()
    if (!trimmed.startsWith(ARTICLE, ignoreCase = true) || trimmed.getOrNull(ARTICLE.length)?.isWhitespace() != true) return name
    return trimmed.substring(ARTICLE.length).trimStart()
}

/** What the song is listed by among titles: its `{sorttitle}`, else its title as [nameForSorting] has it. */
val Song.titleForSorting get() = sortTitle ?: nameForSorting(title)

private const val ARTICLE = "The"
