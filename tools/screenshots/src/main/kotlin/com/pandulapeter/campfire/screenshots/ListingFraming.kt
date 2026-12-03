/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.Density
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.theme.ProvideScriptFaces
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.emptyFlow
import org.jetbrains.skia.Image
import java.io.File

/**
 * Frames the listing's renders in [renders] (`<device folder>/<language>/<shot id>.png`) into [output]: every listing
 * image of every store, in every language whose texts are in [texts] (`documentation/store-listings/screenshot-texts`),
 * as `<store>/<language>/<device>-<n>.png`, numbered by the shot's place in the listing, or only those of [stores].
 * Returns how many images were missing their render or their text.
 */
internal suspend fun frameListing(renders: File, texts: File, output: File, stores: Set<String>?, languages: Set<String>?): Int {
    val byLanguage = readAllListingTexts(texts).filterKeys { languages == null || it in languages }
    val devices = Device.entries.filter { it.isInListing && (stores == null || it.listingCanvas?.store in stores) }
    var missing = 0
    devices.forEach { device ->
        val canvas = checkNotNull(device.listingCanvas)
        byLanguage.forEach { (language, byShot) ->
            for (shot in device.listingShots) {
                val source = File(renders, "${device.folder}/$language/${shot.id}.png")
                val text = byShot[shot.id]
                if (!source.isFile || text == null) {
                    missing++
                    println("missing: ${source.relativeTo(renders)}${if (text == null) " (no text)" else ""}")
                    continue
                }
                val file = File(output, "${canvas.store}/$language/${canvas.name}-${shots.indexOf(shot) + 1}.png")
                file.parentFile.mkdirs()
                val framed = Image.makeFromEncoded(source.readBytes()).use { screen -> frame(canvas = canvas, shot = shot, text = text, language = language, screen = screen) }
                file.writeBytes(framed.use { encodeImage(image = it, extension = "png") })
            }
            println("framed ${device.folder} / $language")
        }
    }
    return missing
}

/**
 * One listing image of [shot] on [canvas], with [text]'s headline and chips around [screen], in [language] (its id). The
 * bundled script faces are registered as the app's own renders register them, since Inter has no Hebrew.
 */
private suspend fun frame(canvas: ListingCanvas, shot: Shot, text: ListingText, language: String, screen: Image): Image {
    val styles = listingChipStyles[shot.id].orEmpty()
    require(styles.size == text.chips.size) { "${shot.id} has ${text.chips.size} chip texts for ${styles.size} chips." }
    val bitmap = screen.toComposeImageBitmap()
    val isRightToLeft = isRightToLeft(language)
    val scene = ImageComposeScene(
        width = canvas.widthPx,
        height = canvas.heightPx,
        density = Density(1f),
        coroutineContext = Dispatchers.Main,
    ) {
        ProvideScriptFaces(neededScriptFaces = emptyFlow()) {
            ListingImage(
                headline = if (canvas.isLandscape) text.headline.replace('\n', ' ') else text.headline,
                frame = canvas.frame,
                screen = bitmap,
                isLight = shot.uiMode == UserPreferences.UiMode.LIGHT,
                chips = text.chips.zip(styles) { chip, style -> ListingChip(chip, style.icon, style.accent, style.corner) },
                isRightToLeft = isRightToLeft,
            )
        }
    }
    return try {
        scene.renderLoaded()
    } finally {
        scene.close()
    }
}

/** Whether the language whose id is [language] is set from the right. */
internal fun isRightToLeft(language: String) =
    AppLanguage.entries.first { it.id == language }.layoutDirection == AppLanguage.Direction.RIGHT_TO_LEFT
