/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.metronome

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.domain.api.catalogue.GetStoredCoverArtUseCase
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.ui.platform.LocalMetronomeNotifier
import com.pandulapeter.campfire.presentation.ui.platform.MetronomeNotifier
import com.pandulapeter.campfire.presentation.ui.platform.pictureThumbnail
import com.pandulapeter.campfire.presentation.ui.theme.appIconColor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * The picture the platform's media controls show for what plays (`MetronomeNotification.artwork`) while [isShown]: the
 * cover at [coverArtUrl], null for a song without one or a click of no song, else the app's icon in [logoColor], see
 * [mediaArtworkOf]. Null until it is known, and at once again for another cover, so that a song never shows the one before it;
 * known from the start where [memory] has it.
 */
@Composable
internal fun rememberMediaArtwork(
    isShown: Boolean,
    coverArtUrl: String?,
    logoColor: UserPreferences.ThemeColor,
    getStoredCoverArt: GetStoredCoverArtUseCase,
    memory: MediaArtworkMemory,
): ByteArray? {
    val notifier = LocalMetronomeNotifier.current
    var artwork by remember(coverArtUrl) { mutableStateOf(memory.recall(coverArtUrl, logoColor)) }
    if (isShown) {
        LaunchedEffect(coverArtUrl, logoColor) {
            mediaArtworkOf(
                coverArtUrl = coverArtUrl,
                storedCoverArt = getStoredCoverArt::invoke,
                makeThumbnail = { pictureThumbnail(bytes = it, sides = ARTWORK_SIDES, maxBytes = MAX_ARTWORK_BYTES) },
                readLogo = { readLogo(logoColor, notifier) },
            ).collect { read ->
                // The same picture read again keeps the copy handed over, which the platform does not draw again.
                if (!read.contentEquals(artwork)) artwork = read
                memory.keep(coverArtUrl, logoColor, read)
            }
        }
    }
    return artwork
}

/**
 * The cover at [coverArtUrl] where the device has a copy of it, else Campfire's logo, and then the cover once the app has
 * downloaded it for a screen of its own: nothing is downloaded for the media controls.
 */
internal fun mediaArtworkOf(
    coverArtUrl: String?,
    storedCoverArt: (url: String) -> Flow<ByteArray?>,
    makeThumbnail: suspend (ByteArray) -> ByteArray?,
    readLogo: suspend () -> ByteArray,
): Flow<ByteArray> = flow {
    val logo = readLogo()
    emitAll((if (coverArtUrl == null) flowOf(null) else storedCoverArt(coverArtUrl)).map { cover -> cover?.let { makeThumbnail(it) } ?: logo })
}.distinctUntilChanged()

private suspend fun readLogo(color: UserPreferences.ThemeColor, notifier: MetronomeNotifier) =
    (if (color == UserPreferences.ThemeColor.SYSTEM) notifier.systemColorLogo() else null) ?: Res.readBytes(logoPathOf(color))

/** The app's icon in [color], as wide as the largest of [ARTWORK_SIDES], written by `tools/icons/generate_theme_icons.py`. */
internal fun logoPathOf(color: UserPreferences.ThemeColor) = "files/media_logo/${color.appIconColor.id}.jpg"

/** Sharp where an iPhone's lock screen opens the cover over its whole width, and the smaller one where a detailed cover is too much. */
private val ARTWORK_SIDES = listOf(1024, 512)

/** Small enough to be handed to Android's service in an intent, whose buffer every running call of the app shares. */
private const val MAX_ARTWORK_BYTES = 256L * 1024
