/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollTo
import com.pandulapeter.campfire.data.model.preferences.PreferenceCategory
import com.pandulapeter.campfire.data.model.preferences.PreferenceSync
import com.pandulapeter.campfire.data.repository.api.SyncRepository
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.preference_sync_on
import com.pandulapeter.campfire.presentation.resources.preference_sync_question
import com.pandulapeter.campfire.presentation.resources.preference_sync_song_layout
import com.pandulapeter.campfire.presentation.resources.preference_sync_switch
import com.pandulapeter.campfire.presentation.resources.preference_sync_title
import com.pandulapeter.campfire.presentation.resources.preference_sync_use_shared
import com.pandulapeter.campfire.presentation.resources.preference_sync_waiting
import com.pandulapeter.campfire.presentation.resources.settings_group_sync
import com.pandulapeter.campfire.presentation.resources.settings_sync_connect_dropbox
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.ConnectingSyncRepository
import com.pandulapeter.campfire.screenshots.flipSwitch
import com.pandulapeter.campfire.screenshots.openSettingsCategory
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import org.koin.dsl.module
import kotlin.test.Test

/** Sharing the preferences, from its one row in the Sync section to the sheet it opens; what a run makes of it is `PreferenceSyncTest`'s. */
@OptIn(ExperimentalTestApi::class)
internal class PreferenceSyncFlowTest {

    @Test
    fun `sharing is switched on and a category added in the sheet, and the row says so`() = runAppTest {
        openSheet()
        onNode(hasText(string(Res.string.preference_sync_song_layout))).assertDoesNotExist()

        flipSwitch(Res.string.preference_sync_switch)
        waitForLibrary { sync()?.get("isEnabled")?.jsonPrimitive?.boolean == true }
        flipSwitch(Res.string.preference_sync_song_layout)
        waitForLibrary { "songLayout" in categories() && "dock" in categories() && "lightOrDark" !in categories() }

        onNode(hasText(string(Res.string.preference_sync_on)), useUnmergedTree = true).assertExists()
    }

    @Test
    fun `where the devices differ the sheet asks which to use, and the answer ends the question`() = runAppTest {
        viewModel.preferencesController.changeUserPreferences {
            copy(preferenceSync = PreferenceSync(isEnabled = true, categories = PreferenceCategory.DEFAULTS, undecided = setOf(PreferenceCategory.TEXT)))
        }
        openSheet()
        onNode(hasText(string(Res.string.preference_sync_waiting)), useUnmergedTree = true).assertExists()
        // Up to the names, which the app puts in a direction isolate of their own.
        val question = hasText(string(Res.string.preference_sync_question, NAMES).substringBefore(NAMES), substring = true)
        waitUntil(timeoutMillis = 10_000) { onAllNodes(question).fetchSemanticsNodes().isNotEmpty() }

        tap(hasText(string(Res.string.preference_sync_use_shared)) and hasClickAction())

        waitForLibrary { sync()?.get("answer")?.jsonPrimitive?.contentOrNull == "shared" }
        waitUntil(timeoutMillis = 10_000) { onAllNodes(question).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun `an account just connected brings the sheet up, unless the preferences are shared already`() {
        listOf(false, true).forEach { isShared ->
            val repository = ConnectingSyncRepository(isConnected = false)
            runAppTest(extraFakes = listOf(module { single<SyncRepository> { repository } })) {
                viewModel.preferencesController.changeUserPreferences { copy(preferenceSync = preferenceSync.withEnabled(isShared)) }
                openSettingsCategory(string(Res.string.settings_group_sync))
                val connect = hasText(string(Res.string.settings_sync_connect_dropbox)) and hasClickAction()
                onNode(connect).performScrollTo()
                tap(connect)
                repository.consent.complete(Unit)

                val row = hasText(string(Res.string.preference_sync_title)) and hasClickAction()
                waitUntil(timeoutMillis = 10_000) { onAllNodes(row).fetchSemanticsNodes().isNotEmpty() }
                waitForIdle()
                val switch = onAllNodes(hasText(string(Res.string.preference_sync_switch)))
                if (isShared) switch.assertCountEquals(0) else waitUntil(timeoutMillis = 10_000) { switch.fetchSemanticsNodes().isNotEmpty() }
            }
        }
    }

    private fun AppTestScope.openSheet() {
        openSettingsCategory(string(Res.string.settings_group_sync))
        val row = hasText(string(Res.string.preference_sync_title)) and hasClickAction()
        onNode(row).performScrollTo()
        tap(row)
    }

    private fun AppTestScope.sync() = storedPreferences()["preferenceSync"] as? JsonObject

    private fun AppTestScope.categories() = sync()?.get("categories")?.jsonArray.orEmpty().map { it.jsonPrimitive.content }

    private companion object {
        const val NAMES = "|"
    }
}
