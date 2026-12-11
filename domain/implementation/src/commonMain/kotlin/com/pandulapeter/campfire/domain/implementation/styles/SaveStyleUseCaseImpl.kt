/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.styles

import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.data.model.style.LibraryStyle
import com.pandulapeter.campfire.data.repository.api.StyleRepository
import com.pandulapeter.campfire.domain.api.styles.SaveStyleUseCase
import org.koin.core.annotation.Factory

@Factory
internal class SaveStyleUseCaseImpl(
    private val styleRepository: StyleRepository,
) : SaveStyleUseCase {

    override suspend operator fun invoke(style: BackingStyle, fileName: String?, expectedText: String?): LibraryStyle? = if (fileName == null) {
        require(style.name.isNotBlank()) { "A new style needs a name." }
        styleRepository.createStyle(styleTextOf(style))
    } else {
        val written = expectedText ?: styleRepository.loadStyle(fileName)?.text
        styleRepository.saveStyle(fileName, styleTextOf(style, over = written), expectedText)
    }

    /**
     * What a style file holds: written [over] the text the file holds where that has a style of [style]'s name, only the
     * lines that differ changed (`ChordProBacking.withStyle`), so that a line or an attribute a later version wrote there
     * survives a save of this one; else the style block alone, as `ChordProBacking.linesOf` writes it, each line ended.
     */
    private fun styleTextOf(style: BackingStyle, over: String? = null) = over?.takeIf { ChordProBacking.styleIn(it, style.name) != null }
        ?.let { ChordProBacking.withStyle(it, style) }
        ?: ChordProBacking.linesOf(style).joinToString(separator = "\n", postfix = "\n")
}
