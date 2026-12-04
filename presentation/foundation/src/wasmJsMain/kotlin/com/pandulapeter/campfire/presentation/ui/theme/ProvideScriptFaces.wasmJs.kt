/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.InternalComposeApi
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.UnresolvedSymbolsRegistry
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.WebUnresolvedSymbolsRegistry
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.inter_regular
import com.pandulapeter.campfire.presentation.resources.jetbrains_mono_regular
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.preloadFont

/**
 * Compose downloads a font from Google for every character no font of the window has ([WebUnresolvedSymbolsRegistry]), so
 * the bundled faces are all in before any text is laid out, and Inter and JetBrains Mono are registered along with those
 * of the other scripts: each falls back to the other's characters whichever was drawn first.
 *
 * They are registered with the window's own resolver, and the app must be drawn with no other: what Compose downloads
 * is registered there alone, so text of another resolver would never get it, and would ask for it again without end.
 */
@OptIn(ExperimentalResourceApi::class, InternalComposeApi::class)
@Composable
internal actual fun ProvideScriptFaces(
    content: @Composable (areScriptFacesIn: Boolean) -> Unit,
) {
    val fontFamilyResolver = LocalFontFamilyResolver.current
    val fonts = fallbackFonts.map { font -> key(font) { preloadFont(font).value } }
    val arrived = fonts.filterNotNull()
    remember(fontFamilyResolver, arrived) { arrived.forEach { fontFamilyResolver.resolve(FontFamily(it)) } }
    val hasWaitedLongEnough by produceState(initialValue = false) {
        delay(SCRIPT_FACE_DEADLINE_MILLIS)
        value = true
    }
    var fallbackFontGeneration by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) {
        val listener = object : UnresolvedSymbolsRegistry.Listener {
            override fun onNewFontInstalled() {
                fallbackFontGeneration++
            }
        }
        WebUnresolvedSymbolsRegistry.addListener(listener)
        onDispose { WebUnresolvedSymbolsRegistry.removeListener(listener) }
    }
    // A face that missed the deadline: the texts laid out without it are laid out again.
    LaunchedEffect(arrived.size) { if (hasWaitedLongEnough) WebUnresolvedSymbolsRegistry.onNewFontInstalled() }
    CompositionLocalProvider(LocalFallbackFontGeneration provides fallbackFontGeneration) {
        content(arrived.size == fonts.size || hasWaitedLongEnough)
    }
}

private val fallbackFonts = listOf(Res.font.inter_regular, Res.font.jetbrains_mono_regular) + scriptFaces.map { it.font }

/**
 * How long the launch screen waits for a face, as it does for Inter: Compose resources never reports a fetch that
 * failed, and the app opens without the face rather than stay covered.
 */
private const val SCRIPT_FACE_DEADLINE_MILLIS = 5_000L
