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

import androidx.lifecycle.viewModelScope
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportReportState

/** The import screen's state over the view model's own holders, those declared before it. */
internal fun CampfireViewModel.importReportState() = ImportReportState(
    scope = viewModelScope,
    dialogHost = dialogHost,
    backStack = navigator.backStack,
    updateBackStack = { navigator.updateBackStack(update = it) },
    songTexts = songTextStore.songTexts,
    editorDraft = editorSession.editorDraft,
    hasUnsavedEditorText = { editorSession.hasUnsavedEditorText() },
    onWaitingForEditor = { messageSink.sendMessageOnce(Message.ImportWaitsForEditor) },
)
