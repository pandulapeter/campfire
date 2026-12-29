/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.text

import com.pandulapeter.campfire.domain.api.text.NormalizeTextUseCase
import com.pandulapeter.campfire.data.model.library.isCombiningMark
import com.pandulapeter.campfire.data.model.library.normalizedToNfc
import com.pandulapeter.campfire.data.model.library.withoutAccent
import org.koin.core.annotation.Factory

@Factory
internal class NormalizeTextUseCaseImpl : NormalizeTextUseCase {

    /**
     * Sorting, grouping and searching all run this over every song, so it walks the text once and only allocates a
     * new string when there is actually an accent to replace or a combining mark to drop - a chain of [String.replace] calls allocated one for
     * every accent the app knows about, whether the text contained it or not. The marks and letter forms of other
     * scripts are folded from [ScriptFolding]'s table, which file names do not share.
     */
    override fun invoke(text: String): String {
        // Composed first, as a file name is (`LibraryFiles.normalizedName`): й typed on a phone and as a Mac's file names
        // spell it is one letter, and only a composed one can be told from a letter that carries a mark to drop.
        val composed = if (text.any { it >= FIRST_COMBINING_MARK }) text.normalizedToNfc() else text
        val lowercase = composed.trim().lowercase()
        var builder: StringBuilder? = null
        for (index in lowercase.indices) {
            val character = lowercase[index]
            val isCombiningMark = character.isCombiningMark() || character.isFoldableMark() || character.isFoldableFiller()
            val replacement = character.withoutAccent().withBaseLetterForm()
            if (replacement == character && !isCombiningMark) {
                builder?.append(character)
            } else {
                if (builder == null) {
                    builder = StringBuilder(lowercase.length).append(lowercase, 0, index)
                }
                if (!isCombiningMark) {
                    builder.append(replacement)
                }
            }
        }
        return builder?.toString() ?: lowercase
    }

    private companion object {
        /** Below it nothing composes with what stands before it, which is every text of the Latin languages. */
        const val FIRST_COMBINING_MARK = '\u0300'
    }
}
