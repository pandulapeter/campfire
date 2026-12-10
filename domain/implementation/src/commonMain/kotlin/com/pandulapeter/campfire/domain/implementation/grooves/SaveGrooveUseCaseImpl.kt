/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.grooves

import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.data.model.groove.Groove
import com.pandulapeter.campfire.data.repository.api.GrooveRepository
import com.pandulapeter.campfire.domain.api.grooves.SaveGrooveUseCase
import org.koin.core.annotation.Factory

@Factory
internal class SaveGrooveUseCaseImpl(
    private val grooveRepository: GrooveRepository,
) : SaveGrooveUseCase {

    override suspend operator fun invoke(style: BackingStyle, fileName: String?, expectedText: String?): Groove? = if (fileName == null) {
        require(style.name.isNotBlank()) { "A new groove needs a name." }
        grooveRepository.createGroove(grooveTextOf(style))
    } else {
        val written = expectedText ?: grooveRepository.loadGroove(fileName)?.text
        grooveRepository.saveGroove(fileName, grooveTextOf(style, over = written), expectedText)
    }

    /**
     * What a groove file holds: written [over] the text the file holds where that has a style of [style]'s name, only the
     * lines that differ changed (`ChordProBacking.withStyle`), so that a line or an attribute a later version wrote there
     * survives a save of this one; else the style block alone, as `ChordProBacking.linesOf` writes it, each line ended.
     */
    private fun grooveTextOf(style: BackingStyle, over: String? = null) = over?.takeIf { ChordProBacking.styleIn(it, style.name) != null }
        ?.let { ChordProBacking.withStyle(it, style) }
        ?: ChordProBacking.linesOf(style).joinToString(separator = "\n", postfix = "\n")
}
