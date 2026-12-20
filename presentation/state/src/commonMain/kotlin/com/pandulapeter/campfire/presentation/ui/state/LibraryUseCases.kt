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
import com.pandulapeter.campfire.domain.api.styles.DeleteStyleUseCase
import com.pandulapeter.campfire.domain.api.styles.GetStyleUseCase
import com.pandulapeter.campfire.domain.api.styles.GetStylesUseCase
import com.pandulapeter.campfire.domain.api.styles.RenameStyleUseCase
import com.pandulapeter.campfire.domain.api.styles.SaveStyleUseCase
import com.pandulapeter.campfire.domain.api.library.GetScreenDataUseCase
import com.pandulapeter.campfire.domain.api.library.LoadScreenDataUseCase
import com.pandulapeter.campfire.domain.api.songs.CreateSongFromTextUseCase
import com.pandulapeter.campfire.domain.api.preferences.GetUserPreferencesUseCase
import com.pandulapeter.campfire.domain.api.songs.GetSungLyricsUseCase
import org.koin.core.annotation.Factory

/**
 * The use cases [LibraryState] reads the library, its styles, and its songs' words for whoever plays with, those the Backing screen's draft and Edit
 * backing's working text are kept on the device with, and those its style is saved into the library with and a library
 * style renamed or deleted with (`BackingStyles`), which the view model passes on as one.
 */
@Factory
class LibraryUseCases(
    val getScreenData: GetScreenDataUseCase,
    val loadScreenData: LoadScreenDataUseCase,
    val getStyles: GetStylesUseCase,
    val getBackingDraft: GetBackingDraftUseCase,
    val saveBackingDraft: SaveBackingDraftUseCase,
    val getStyle: GetStyleUseCase,
    val saveStyle: SaveStyleUseCase,
    val renameStyle: RenameStyleUseCase,
    val deleteStyle: DeleteStyleUseCase,
    val createSongFromText: CreateSongFromTextUseCase,
    val getSungLyrics: GetSungLyricsUseCase,
    val getUserPreferences: GetUserPreferencesUseCase,
)
