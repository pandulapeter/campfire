/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.update

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import com.pandulapeter.campfire.data.model.update.LatestVersionAnswer
import com.pandulapeter.campfire.data.model.update.UpdatePlatform
import com.pandulapeter.campfire.data.repository.api.UpdateCheckRepository
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.app_update_later
import com.pandulapeter.campfire.presentation.resources.app_update_new_version
import com.pandulapeter.campfire.presentation.resources.app_update_requires_os
import com.pandulapeter.campfire.presentation.resources.app_update_update
import com.pandulapeter.campfire.presentation.resources.settings
import com.pandulapeter.campfire.presentation.resources.settings_about
import com.pandulapeter.campfire.presentation.resources.settings_features
import com.pandulapeter.campfire.presentation.resources.settings_update_check
import com.pandulapeter.campfire.presentation.ui.handleKeyEvent
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.flipSwitch
import com.pandulapeter.campfire.screenshots.openSettingsTab
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/**
 * The update check's prompt on a desktop build, which has no store of its own to ask: a newer version the website names
 * is offered once the app is on screen, Later keeps it from being offered again however often the app starts that
 * day, a prompt put away without an answer comes back with the next start, and Update puts it away as well, resting
 * nothing. Settings' About offers that version all the while, Later or not.
 */
@OptIn(ExperimentalTestApi::class)
internal class UpdatePromptFlowTest {

    private val requests = mutableListOf<Pair<UpdatePlatform, String>>()

    private var minimumOs: String? = null

    private val answeringRepository = module {
        single<UpdateCheckRepository> {
            object : UpdateCheckRepository {
                override suspend fun loadLatestVersion(platform: UpdatePlatform, versionName: String): LatestVersionAnswer {
                    requests += platform to versionName
                    return LatestVersionAnswer.Version(NEWER_VERSION, minimumOs)
                }
            }
        }
    }

    @Test
    fun `a newer version is offered once and Later keeps it from being offered again after a restart`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
        extraFakes = listOf(answeringRepository),
    ) {
        val prompt = hasText(string(Res.string.app_update_new_version, NEWER_VERSION))
        waitUntil(timeoutMillis = 10_000) { onAllNodes(prompt).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(UpdatePlatform.WINDOWS, requests.single().first)
        tap(hasText(string(Res.string.app_update_later)))
        onNode(prompt).assertDoesNotExist()
        waitUntil(timeoutMillis = 10_000) { storedDismissedVersion() == NEWER_VERSION }

        restart()
        waitForIdle()
        onNode(prompt).assertDoesNotExist()
        // The day was stored with the answer, so the second start that day sends nothing.
        assertEquals(1, requests.size)

        // Settings' About still names the version Later rested, as the way back to it.
        tap(hasText(string(Res.string.settings)) and hasClickAction())
        tap(hasText(string(Res.string.settings_about)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
        val row = hasText(string(Res.string.app_update_update)) and hasText(text(Res.string.app_update_new_version, NEWER_VERSION)) and hasClickAction()
        waitUntil(timeoutMillis = 10_000) { onAllNodes(row).fetchSemanticsNodes().isNotEmpty() }
        tap(row)
    }

    @Test
    fun `a prompt put away without an answer is offered again after a restart, where Update puts it away resting nothing`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
        extraFakes = listOf(answeringRepository),
    ) {
        val prompt = hasText(string(Res.string.app_update_new_version, NEWER_VERSION))
        waitUntil(timeoutMillis = 10_000) { onAllNodes(prompt).fetchSemanticsNodes().isNotEmpty() }
        pressBack()
        waitUntil(timeoutMillis = 10_000) { onAllNodes(prompt).fetchSemanticsNodes().isEmpty() }
        waitUntil(timeoutMillis = 10_000) { storedLatestVersion() == NEWER_VERSION }

        restart()
        waitUntil(timeoutMillis = 10_000) { onAllNodes(prompt).fetchSemanticsNodes().isNotEmpty() }
        // Offered from the version stored with the day's answer, so the second start sends nothing.
        assertEquals(1, requests.size)

        // Update opens the store's page and puts the prompt away for this run, resting nothing as Later does.
        tap(hasText(string(Res.string.app_update_update)))
        waitUntil(timeoutMillis = 10_000) { onAllNodes(prompt).fetchSemanticsNodes().isEmpty() }
        waitForIdle()
        assertNull(storedDismissedVersion())
    }

    @OptIn(InternalComposeUiApi::class)
    @Test
    fun `Escape is left to the prompt rather than asking to close the app over it`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
        extraFakes = listOf(answeringRepository),
    ) {
        val prompt = hasText(string(Res.string.app_update_new_version, NEWER_VERSION))
        waitUntil(timeoutMillis = 10_000) { onAllNodes(prompt).fetchSemanticsNodes().isNotEmpty() }
        // The window's own key handler, which the scene has none of: a key it does not take goes on to the dialog as a back.
        val isTakenByWindow = runOnIdle { viewModel.handleKeyEvent(KeyEvent(key = Key.Escape, type = KeyEventType.KeyDown), onExit = {}) }
        assertFalse(isTakenByWindow)
        assertNull(viewModel.dialogHost.visibleDialog.value)

        pressBack()
        waitUntil(timeoutMillis = 10_000) { onAllNodes(prompt).fetchSemanticsNodes().isEmpty() }
        assertNull(viewModel.dialogHost.visibleDialog.value)
    }

    @Test
    fun `with the Update check off nothing is asked and a version already found is hidden until it is on again`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
        extraFakes = listOf(answeringRepository),
        extraPreferences = mapOf("isUpdateCheckEnabled" to JsonPrimitive(false), "latestUpdateVersion" to JsonPrimitive(NEWER_VERSION)),
    ) {
        val prompt = hasText(string(Res.string.app_update_new_version, NEWER_VERSION))
        val row = hasText(string(Res.string.app_update_update)) and hasText(text(Res.string.app_update_new_version, NEWER_VERSION)) and hasClickAction()
        openSettingsTab(string(Res.string.settings_about))
        onNode(prompt).assertDoesNotExist()
        onNode(row).assertDoesNotExist()
        openSettingsTab(string(Res.string.settings_features))
        assertEquals(emptyList(), requests)

        flipSwitch(Res.string.settings_update_check)
        waitUntil(timeoutMillis = 10_000) { onAllNodes(prompt).fetchSemanticsNodes().isNotEmpty() }
        waitForLibrary { storedPreferences()["isUpdateCheckEnabled"] == null }

        restart()
        waitUntil(timeoutMillis = 10_000) { requests.size == 1 && onAllNodes(prompt).fetchSemanticsNodes().isNotEmpty() }
        pressBack()
        waitUntil(timeoutMillis = 10_000) { onAllNodes(prompt).fetchSemanticsNodes().isEmpty() }
        openSettingsTab(string(Res.string.settings_about))
        waitUntil(timeoutMillis = 10_000) { onAllNodes(row).fetchSemanticsNodes().isNotEmpty() }
        openSettingsTab(string(Res.string.settings_features))
        flipSwitch(Res.string.settings_update_check)
        openSettingsTab(string(Res.string.settings_about))
        waitUntil(timeoutMillis = 10_000) { onAllNodes(row).fetchSemanticsNodes().isEmpty() }
        assertEquals(NEWER_VERSION, storedLatestVersion())
    }

    @Test
    fun `a version this operating system is too old for is never prompted for and Settings names what it needs`() {
        minimumOs = "999.0"
        runAppTest(
            window = TestWindow.DESKTOP,
            platform = ImpersonatedPlatform.MACOS,
            extraFakes = listOf(answeringRepository),
        ) {
            waitUntil(timeoutMillis = 10_000) { storedLatestVersion() == NEWER_VERSION }
            openSettingsTab(string(Res.string.settings_about))
            val row = hasText(string(Res.string.app_update_update)) and hasText(text(Res.string.app_update_requires_os, NEWER_VERSION, "macOS 999"))
            waitUntil(timeoutMillis = 10_000) { onAllNodes(row).fetchSemanticsNodes().isNotEmpty() }
            onNode(row and hasClickAction()).assertDoesNotExist()
            onNode(hasText(string(Res.string.app_update_new_version, NEWER_VERSION))).assertDoesNotExist()
        }
    }

    private fun AppTestScope.storedLatestVersion() =
        storedPreferences()["latestUpdateVersion"]?.jsonPrimitive?.content

    private fun AppTestScope.storedDismissedVersion() =
        storedPreferences()["dismissedUpdateVersion"]?.jsonPrimitive?.content

    private companion object {
        const val NEWER_VERSION = "99.0.0"
    }
}
