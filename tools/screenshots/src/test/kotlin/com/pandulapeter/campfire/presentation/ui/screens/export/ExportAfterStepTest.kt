/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.export

import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.repository.api.UserPreferencesRepository
import com.pandulapeter.campfire.domain.api.preferences.UpdateUserPreferencesUseCase
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.print_as_played
import com.pandulapeter.campfire.presentation.resources.print_format_chordpro
import com.pandulapeter.campfire.presentation.resources.print_save
import com.pandulapeter.campfire.presentation.resources.share_or_export
import com.pandulapeter.campfire.presentation.resources.song_details_transpose_up
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openPlayingSheet
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.coroutines.CompletableDeferred
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertTrue

/** A song shared right after it was transposed, on a device whose storage is still writing the step. */
@OptIn(ExperimentalTestApi::class)
internal class ExportAfterStepTest {

    /** Completed once the write under way is to end; null while writes end at once. */
    @Volatile
    private var written: CompletableDeferred<Unit>? = null

    private val slowDisk = module {
        factory<UpdateUserPreferencesUseCase> {
            val repository = get<UserPreferencesRepository>()
            object : UpdateUserPreferencesUseCase {
                override suspend fun invoke(update: (UserPreferences) -> UserPreferences) {
                    written?.await()
                    repository.updateUserPreferences(update)
                }
            }
        }
    }

    @Test
    fun `a song saved while its last step is still being written is saved in the key asked for`() = runAppTest(extraFakes = listOf(slowDisk)) {
        openSong()
        openPlayingSheet()
        val writing = CompletableDeferred<Unit>()
        written = writing
        repeat(2) { tap(hasContentDescription(string(Res.string.song_details_transpose_up))) }
        pressBack()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.share_or_export)) and hasClickAction())
        val chordPro = hasText(string(Res.string.print_format_chordpro)) and hasClickAction()
        // Whatever the screen offers before the step is written is taken at once, as a quick hand would.
        val isOfferedEarly = try {
            awaitNode(chordPro, EARLY_MILLIS)
            true
        } catch (_: ComposeTimeoutException) {
            false
        }
        if (!isOfferedEarly) writing.complete(Unit)
        awaitNode(chordPro)
        tap(chordPro)
        if (!isOfferedEarly) awaitNode(hasText(string(Res.string.print_as_played)))
        tap(hasContentDescription(string(Res.string.print_save)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { savedFiles.isNotEmpty() }
        writing.complete(Unit)
        val saved = savedFiles.values.single().decodeToString()
        assertTrue("[Bm]" in saved && "[Am]" !in saved, saved)
    }

    private fun AppTestScope.awaitNode(matcher: SemanticsMatcher, timeoutMillis: Long = TIMEOUT_MILLIS) =
        waitUntil(timeoutMillis = timeoutMillis) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
}

private const val EARLY_MILLIS = 3_000L
private const val TIMEOUT_MILLIS = 30_000L
