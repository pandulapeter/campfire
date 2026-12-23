/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.audience

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.ui.audience.AudienceController
import com.pandulapeter.campfire.presentation.ui.audience.AudienceFrame
import com.pandulapeter.campfire.presentation.ui.audience.AudienceView
import com.pandulapeter.campfire.presentation.ui.audience.parts

/**
 * The parts of the song the audience can be shown, for the performer to see which one is, and to pick another without
 * leaving their own page: that page never moves the audience by being touched, as a tap on it already turns it.
 *
 * It is there while the audience sees less than the performer's page.
 */
@Stable
internal class AudiencePreview(isShown: Boolean) {

    /** @param heading The name of the part, null for one without any, whose [words] are then all there is to know it by. */
    data class Part(val heading: String?, val words: String, val firstSection: Int)

    val visibility = MutableTransitionState(isShown)

    /** Whether the room the preview takes from the song's page is no longer changing, which a page is laid out anew for. */
    val isSettled get() = visibility.isIdle

    var parts by mutableStateOf(emptyList<Part>())
        private set

    /** Which of the [parts] the audience sees, null while it sees the performer's page after all. */
    var shownPart by mutableStateOf<Int?>(null)
        private set
    private var song: Pair<String, String>? = null
    private var pickSection: (Int) -> Unit = {}

    /**
     * Shows what [frame] is made of, whose sections [pick] moves the audience to by their index. A page of a song whose
     * parts are known already leaves them all there to be picked, with none of them shown.
     */
    fun show(frame: AudienceFrame, pick: (Int) -> Unit) {
        val place = frame.place
        val isSameSong = song == frame.title to frame.artist
        shownPart = place?.let { frame.parts.indexOfFirst { part -> it.section in part } }
        if (place == null && isSameSong && parts.isNotEmpty()) return
        song = frame.title to frame.artist
        pickSection = pick
        parts = frame.parts.mapNotNull { part ->
            val sections = frame.sections.slice(part)
            val words = sections.flatMap { it.lines }.firstOrNull()?.text ?: return@mapNotNull null
            Part(heading = sections.firstNotNullOfOrNull { it.heading }, words = words, firstSection = part.first + sections.indexOfFirst { it.lines.isNotEmpty() })
        }
    }

    fun clear() {
        song = null
        parts = emptyList()
        shownPart = null
    }

    fun pick(part: Part) {
        println("Audience screen: moved on the preview")
        pickSection(part.firstSection)
    }
}

/** @param isImportPreview Whether the songs are an import's, of which the audience sees nothing. */
@Composable
internal fun rememberAudiencePreview(controller: AudienceController, isImportPreview: Boolean): AudiencePreview {
    val target by controller.target.collectAsStateWithLifecycle()
    val view by controller.view.collectAsStateWithLifecycle()
    val isShown = target != null && view != AudienceView.PAGE && !isImportPreview
    return remember { AudiencePreview(isShown) }.apply { visibility.targetState = isShown }
}
