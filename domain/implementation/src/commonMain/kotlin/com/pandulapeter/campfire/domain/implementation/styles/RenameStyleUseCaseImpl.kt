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

import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.data.model.style.LibraryStyle
import com.pandulapeter.campfire.data.repository.api.StyleRepository
import com.pandulapeter.campfire.domain.api.styles.RenameStyleUseCase
import org.koin.core.annotation.Factory

@Factory
internal class RenameStyleUseCaseImpl(
    private val styleRepository: StyleRepository,
) : RenameStyleUseCase {

    /** Renamed in the file's own text, so a style written by hand or by a later version keeps every other byte. */
    override suspend operator fun invoke(fileName: String, name: String): LibraryStyle? {
        if (name.isBlank()) return styleRepository.loadStyle(fileName)?.takeIf { ChordProBacking.stylesIn(it.text).isNotEmpty() }
        return styleRepository.renameStyle(fileName) { text ->
            ChordProBacking.stylesIn(text).firstOrNull()?.let { style -> ChordProBacking.withStyleRenamed(text, style.name, name) }
        }
    }
}
