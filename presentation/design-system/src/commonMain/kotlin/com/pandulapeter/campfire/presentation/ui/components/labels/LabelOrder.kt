/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.labels

import com.pandulapeter.campfire.data.model.song.SongLanguage
import com.pandulapeter.campfire.data.model.song.Tag
import com.pandulapeter.campfire.data.model.preferences.LabelSortingMode
import com.pandulapeter.campfire.data.model.library.isCombiningMark
import com.pandulapeter.campfire.data.model.library.withoutAccent
import com.pandulapeter.campfire.domain.api.text.NaturalOrder

/**
 * The order the tags and the languages of one song are shown in: alphabetical by what the chip reads, without regard
 * to case or accents, so that an `Ő` is among the `O`s rather than after `Z` and `blues` does not follow `Rock` only
 * for having been typed in lowercase. The file's own order is somebody's typing order, which says nothing a reader
 * looking for one label among many can use.
 */
fun <T> List<T>.sortedAlphabeticallyBy(label: (T) -> String): List<T> =
    sortedWith(compareBy<T, String>(NaturalOrder) { alphabeticalKey(label(it)) }.thenBy(label))

/**
 * The library's tags in the order the user picked for them. They arrive most used first (`ScreenData.tags`), so only
 * the alphabet has anything to do. [Tag.NONE] stays last either way, and the marks of the followed songs first: they are not
 * tags.
 */
fun List<Tag>.orderedBy(sortingMode: LabelSortingMode) = when (sortingMode) {
    LabelSortingMode.BY_USAGE -> this
    LabelSortingMode.ALPHABETICAL -> filter { it.isMark } + filterNot { it.isMark || it.isNone }.sortedAlphabeticallyBy { it.name } + filter { it.isNone }
}

/**
 * The library's languages in the order the user picked for them, alphabetical by [label], which is the name the
 * platform gives each one in the language the app is set to. [SongLanguage.UNKNOWN] stays last either way: it is not
 * a language, and "No language" among the N's would read as one.
 */
fun List<SongLanguage>.orderedBy(
    sortingMode: LabelSortingMode,
    label: (code: String) -> String,
) = when (sortingMode) {
    LabelSortingMode.BY_USAGE -> this
    LabelSortingMode.ALPHABETICAL -> partition { !it.isNone }.let { (languages, unknown) ->
        languages.sortedAlphabeticallyBy { label(it.code) } + unknown
    }
}

private fun alphabeticalKey(text: String) = buildString(text.length) {
    text.lowercase().forEach { character -> if (!character.isCombiningMark()) append(character.withoutAccent()) }
}
