/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.state.DebouncedPreference
import com.pandulapeter.campfire.presentation.ui.state.asState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * The Backing screen's draft ([BackingDraftText]), kept on the device as `UserPreferences.backingDraft` so that it
 * survives a restart, written once it holds still like every dragged preference ([preference]), and never synced or
 * written into the library. Before anything is changed on the screen it is the first built-in style of 4/4 over the
 * starting grid, written nowhere.
 *
 * @param readBuiltInStyle Reads a built-in style by id, [BuiltInBackingStyles.read] outside the tests.
 */
class BackingDraft(
    scope: CoroutineScope,
    userPreferences: StateFlow<UserPreferences?>,
    private val preference: DebouncedPreference<String>,
    readBuiltInStyle: suspend (String) -> BackingStyle?,
) {
    private val startingText = MutableStateFlow<String?>(null)

    /** The draft's text, or null until the preferences are read and the starting style with them. */
    val text: StateFlow<String?> = combine(userPreferences, preference.pending, startingText) { preferences, pending, starting ->
        pending ?: preferences?.backingDraft ?: starting.takeIf { preferences != null }
    }.asState(scope, null)

    /**
     * Changes the draft as it is now, not as a screen last drew it, so that two edits handled before the screen draws
     * again both reach it; returns the text written, or null where nothing changed (or there is no draft yet). The text
     * is written once it has held still, naming its key where it names none ([BackingDraftText.withKeyNamed]): every
     * edit of a draft kept from before it had one writes it. Called on the main thread only, which makes the
     * read-modify-write atomic for its callers; [change] must be pure.
     */
    fun update(change: (String) -> String): String? {
        val current = preference.pending.value ?: text.value ?: return null
        val changed = BackingDraftText.withKeyNamed(change(current))
        if (changed == current) return null
        preference.set(changed)
        return changed
    }

    init {
        scope.launch {
            // A missing or unreadable file only costs the starting style: the draft then plays the automatic one.
            val style = BuiltInBackingStyles.ids.firstNotNullOfOrNull { id ->
                try {
                    readBuiltInStyle(id)?.takeIf { it.fits(TimeSignature.COMMON_TIME) }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    null
                }
            }
            startingText.value = BackingDraftText.of(bpm = MetronomePattern.DEFAULT_BPM, style = style)
        }
    }
}
