/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.deletion

import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.song.EditorDraft
import com.pandulapeter.campfire.domain.api.deletion.RecentlyDeletedItems
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/**
 * The songs and setlists deleted on this device, each brought back or deleted for good from Settings.
 *
 * @param takeBackUnsavedTexts Keeps what was typed in a song that is back and never saved, see `RestoreSongUseCase`.
 */
class RecentlyDeletedController(
    scope: CoroutineScope,
    private val messageSink: MessageSink,
    private val useCases: RecentlyDeletedUseCases,
    private val takeBackUnsavedTexts: suspend (List<EditorDraft>) -> Unit,
) {

    val items = useCases.getRecentlyDeleted().stateIn(scope, SharingStarted.Eagerly, RecentlyDeletedItems())

    private val _restoringIds = MutableStateFlow(emptySet<String>())

    /** The entries on their way back, which can take as long as an import that is writing. */
    val restoringIds = _restoringIds.asStateFlow()

    fun restore(entry: RecentlyDeleted) = messageSink.launchLibraryChange("restore a deleted ${entry.kind}") {
        _restoringIds.update { it + entry.id }
        try {
            val isWhole = when (entry) {
                is RecentlyDeleted.Song -> useCases.restoreSong(entry, takeBackUnsavedTexts)
                is RecentlyDeleted.Setlist -> true.also { useCases.restoreSetlist(entry) }
            }
            println("Library: the deleted ${entry.kind} is back" + if (isWhole) "" else ", but not everything that named it")
            if (!isWhole) messageSink.sendMessage(Message.SongRestoredPartly)
        } finally {
            _restoringIds.update { it - entry.id }
        }
    }

    /** @param id Of the entry deleted for good, or null for every one. */
    fun forget(id: String?) = messageSink.launchLibraryChange(if (id == null) "delete everything deleted recently for good" else "delete for good") {
        useCases.forget(id)
    }

    private val RecentlyDeleted.kind
        get() = when (this) {
            is RecentlyDeleted.Song -> "song"
            is RecentlyDeleted.Setlist -> "setlist"
        }
}
