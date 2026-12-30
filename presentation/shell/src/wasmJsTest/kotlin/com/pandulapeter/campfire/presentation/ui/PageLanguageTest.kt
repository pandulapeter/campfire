/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalWasmJsInterop::class)

package com.pandulapeter.campfire.presentation.ui

import androidx.compose.runtime.snapshots.Snapshot
import com.pandulapeter.campfire.presentation.localization.AppLocale
import com.pandulapeter.campfire.presentation.localization.currentLanguage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class PageLanguageTest {

    @Test
    fun `the page is in the language the app is shown in and follows it as it changes`() = runTest {
        val language = currentLanguage.value
        val pageLanguage = pageLanguage()
        val following = launch { followAppLanguage() }
        try {
            listOf(AppLocale.HU, AppLocale.HE, AppLocale.DEFAULT).forEach { chosen ->
                currentLanguage.value = chosen
                Snapshot.sendApplyNotifications()
                advanceUntilIdle()
                assertEquals(chosen.code, pageLanguage())
            }
        } finally {
            following.cancel()
            currentLanguage.value = language
            setPageLanguage(pageLanguage)
        }
    }
}

private fun pageLanguage(): String = js("document.documentElement.lang")

private fun setPageLanguage(code: String): Unit = js("{ document.documentElement.lang = code; }")
