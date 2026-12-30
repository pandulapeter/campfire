/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import com.pandulapeter.campfire.presentation.ui.navigation.closeScreensShowing
import com.pandulapeter.campfire.presentation.ui.state.editor.unsavedTextsOf
import com.pandulapeter.campfire.presentation.ui.state.songs.SongDeletionController
import com.pandulapeter.campfire.presentation.ui.state.songs.SongDeletionUseCases

/** The view model's [SongDeletionController], over the holders built before it. */
internal fun CampfireViewModel.songDeletionController(useCases: SongDeletionUseCases) = SongDeletionController(
    messageSink = messageSink,
    songTextStore = songTextStore,
    writeWaitingOverrides = overrides::writeWaiting,
    closeScreensShowing = { fileName ->
        editorSession.clearEditorDraft(fileName)
        editorSession.reopening.onSongDeleted(fileName)
        editorSession.drawing.onDeleted(fileName)
        overrides.onSongDeleted(fileName)
        navigator.closeScreensShowing(fileName)
    },
    unsavedTextsOf = editorSession::unsavedTextsOf,
    takeBackUnsavedTexts = editorSession.reopening::takeBack,
    followReportedFileNames = importReportState::followReportedFileNames,
    useCases = useCases,
)
