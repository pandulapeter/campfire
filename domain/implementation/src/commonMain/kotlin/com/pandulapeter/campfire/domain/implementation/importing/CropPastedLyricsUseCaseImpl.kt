/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.importing

import com.pandulapeter.campfire.chordpro.convert.ChordSheetConverter
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.domain.api.importing.CropPastedLyricsUseCase
import com.pandulapeter.campfire.domain.api.importing.PageCropper
import org.koin.core.annotation.Factory

@Factory
internal class CropPastedLyricsUseCaseImpl(
    private val pageCropper: PageCropper,
    private val logger: Logger,
) : CropPastedLyricsUseCase {

    override suspend operator fun invoke(text: String): String {
        if (ChordSheetConverter.isChordPro(text)) return text
        val cropped = PageTextCrop.cropped(text = text, marks = null, cropper = pageCropper, logger = logger) ?: return text
        return cropped.body ?: cropped.text
    }
}
