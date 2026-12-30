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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import com.pandulapeter.campfire.presentation.localization.currentLanguage
import kotlin.js.ExperimentalWasmJsInterop

/**
 * Keeps the page's `lang` on the language the app is shown in, which is what a screen reader picks its voice by and the
 * browser offers its translation from. index.html can only name the browser's own language, since the preferences are in
 * OPFS and nothing reads them before the app does.
 */
@Composable
internal fun PageLanguageEffect() = LaunchedEffect(Unit) { followAppLanguage() }

/** [PageLanguageEffect]'s work, which goes on until it is cancelled. */
internal suspend fun followAppLanguage() = snapshotFlow { currentLanguage.value.code }.collect(::setPageLanguage)

private fun setPageLanguage(code: String): Unit = js("{ document.documentElement.lang = code; }")
