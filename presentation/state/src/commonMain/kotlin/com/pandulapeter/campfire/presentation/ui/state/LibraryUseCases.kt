/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state

import com.pandulapeter.campfire.domain.api.backing.GetBackingDraftUseCase
import com.pandulapeter.campfire.domain.api.backing.SaveBackingDraftUseCase
import com.pandulapeter.campfire.domain.api.grooves.DeleteGrooveUseCase
import com.pandulapeter.campfire.domain.api.grooves.GetGrooveUseCase
import com.pandulapeter.campfire.domain.api.grooves.GetGroovesUseCase
import com.pandulapeter.campfire.domain.api.grooves.RenameGrooveUseCase
import com.pandulapeter.campfire.domain.api.grooves.SaveGrooveUseCase
import com.pandulapeter.campfire.domain.api.library.GetScreenDataUseCase
import com.pandulapeter.campfire.domain.api.library.LoadScreenDataUseCase
import com.pandulapeter.campfire.domain.api.songs.CreateSongFromTextUseCase
import org.koin.core.annotation.Factory

/**
 * The use cases [LibraryState] reads the library and its grooves with, those the Backing screen's draft and Edit
 * backing's working text are kept on the device with, and those its groove is saved into the library with and a library
 * groove renamed or deleted with (`BackingGrooves`), which the view model passes on as one.
 */
@Factory
class LibraryUseCases(
    val getScreenData: GetScreenDataUseCase,
    val loadScreenData: LoadScreenDataUseCase,
    val getGrooves: GetGroovesUseCase,
    val getBackingDraft: GetBackingDraftUseCase,
    val saveBackingDraft: SaveBackingDraftUseCase,
    val getGroove: GetGrooveUseCase,
    val saveGroove: SaveGrooveUseCase,
    val renameGroove: RenameGrooveUseCase,
    val deleteGroove: DeleteGrooveUseCase,
    val createSongFromText: CreateSongFromTextUseCase,
)
