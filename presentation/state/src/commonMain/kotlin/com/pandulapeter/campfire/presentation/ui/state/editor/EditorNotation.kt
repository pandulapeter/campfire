/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.editor

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.state.SavedStateStore
import com.pandulapeter.campfire.presentation.ui.state.SavedStateStore.Companion.EDITOR_NOTATION_KEY
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first

/**
 * The notation the editor's field is typed in: the reader's own as the first editor is opened, held until none is left. The
 * preference may change under an open editor (another device's arrives through sync), while what the field holds is still
 * spelled in the notation it was opened in, and read in any other its chords would be saved as different ones.
 *
 * It is kept in [savedStateStore] too: an Android process restored on the editor has its field in the notation of the process
 * before it, while the preference that arrived in that one is on the disk already.
 *
 * @param arePreferencesLoaded Whether [preferences] have been read, see [awaitPreferences].
 * @param preferences The preferences as the repository last read them, rather than a copy that may lag behind the change of
 *   the stack that opens an editor.
 */
class EditorNotation(
    private val backStack: List<CampfireDestination>,
    private val savedStateStore: SavedStateStore,
    private val arePreferencesLoaded: StateFlow<Boolean>,
    private val preferences: () -> UserPreferences?,
) {
    private val hasEditor get() = backStack.any { it is CampfireDestination.SongEditor }

    private var held: UserPreferences.Notation? = if (hasEditor) {
        savedStateStore.restore<String>(EDITOR_NOTATION_KEY)?.let { id -> UserPreferences.Notation.entries.firstOrNull { it.id == id } }
    } else {
        null
    }

    /**
     * The held notation, else the preference's. It never asks the stack: what is asked as the last editor leaves (whether its
     * text was saved) is still about a text in the held one, see [release].
     *
     * Under a numbering it is the standard notation, and only the Visual pane is in numbers: a field in numbers would make
     * correcting a wrong `{key}` move every chord of the song at Save, the numbers staying where they are, and a key
     * half typed would leave every number with nothing to count from (see [UserPreferences.Notation.forTyping]).
     */
    val current get() = held ?: preferred ?: UserPreferences.Notation.STANDARD

    /** Waited for before a file's text is converted for an editor not open yet: only the preferences name its notation. */
    suspend fun awaitPreferences() {
        arePreferencesLoaded.first { it }
    }

    private val preferred get() = preferences()?.chordSpelling?.notation?.forTyping

    /** Holds the preference's notation where an editor has just been opened and none is held; called before anything else reads it. */
    fun take() {
        if (held != null || !hasEditor) return
        held = preferred?.also { savedStateStore.persist(EDITOR_NOTATION_KEY, it.id) }
    }

    /**
     * Lets go of the notation once no editor is left; called after everything that asks about the text of the last one. Its
     * screen is still composed as it slides away, so it remembers [current] rather than reading it again.
     */
    fun release() {
        if (!hasEditor) held = null
    }
}
