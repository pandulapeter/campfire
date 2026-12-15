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
import com.pandulapeter.campfire.presentation.ui.theme.ProvideScriptFaces
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.Image
import java.io.File

/**
 * Frames the listing's renders in [renders] (`<device folder>/<language>/<shot id>.png`) into [output]: every image of
 * the [listing] on every listing device, in every language whose texts are in [texts]
 * (`documentation/store-listings/screenshot-texts`), as `<store>/<language>/<device>-<n>.png`, numbered by its place in
 * the listing, or only those of [stores]. Returns how many images were missing a render or their text.
 */
internal suspend fun frameListing(renders: File, texts: File, output: File, stores: Set<String>?, languages: Set<String>?): Int {
    val byLanguage = readAllListingTexts(texts).filterKeys { languages == null || it in languages }
    val devices = Device.entries.filter { it.isInListing && (stores == null || it.listingCanvas?.store in stores) }
    var missing = 0
    devices.forEach { device ->
        val canvas = checkNotNull(device.listingCanvas)
        byLanguage.forEach { (language, byEntry) ->
            for (entry in device.listingEntries) {
                val sources = entry.screens(device).map { it to File(renders, "${it.device.folder}/$language/${it.shot.id}.png") }
                val text = byEntry[entry.id]
                val unrendered = sources.map { it.second }.filterNot(File::isFile)
                if (unrendered.isNotEmpty() || text == null) {
                    missing++
                    println("missing: ${device.folder}/$language/${entry.id}${unrendered.joinToString("") { " (no ${it.relativeTo(renders)})" }}${if (text == null) " (no text)" else ""}")
                    continue
                }
                val file = File(output, "${canvas.store}/$language/${canvas.name}-${listing.indexOf(entry) + 1}.png")
                file.parentFile.mkdirs()
                val screens = sources.map { (screen, source) ->
                    FramedScreen(
                        bitmap = Image.makeFromEncoded(source.readBytes()).use { it.toComposeImageBitmap() },
                        kind = checkNotNull(screen.device.listingCanvas).frame,
                    )
                }
                val framed = frame(canvas = canvas, entry = entry, text = text, language = language, screens = screens, isLight = entry.isLight(device))
                file.writeBytes(framed.use { encodeImage(image = it, extension = "png") })
            }
            println("framed ${device.folder} / $language")
        }
    }
    return missing
}

/**
 * The image of [entry] on [canvas], with [text]'s headline and chips over [screens], in [language] (its id). The
 * bundled script faces are registered as the app's own renders register them, since Inter has no Hebrew.
 */
private suspend fun frame(
    canvas: ListingCanvas,
    entry: ListingEntry,
    text: ListingText,
    language: String,
    screens: List<FramedScreen>,
    isLight: Boolean,
): Image {
    val icons = listingChipIcons[entry.id].orEmpty()
    require(icons.size == text.chips.size) { "${entry.id} has ${text.chips.size} chip texts for ${icons.size} chips." }
    val isRightToLeft = isRightToLeft(language)
    val scene = ImageComposeScene(
        width = canvas.widthPx,
        height = canvas.heightPx,
        density = Density(1f),
        coroutineContext = Dispatchers.Main,
    ) {
        ProvideScriptFaces {
            ListingImage(
                headline = if (canvas.isLandscape) text.headline.replace('\n', ' ') else text.headline,
                screens = screens,
                isLight = isLight,
                chips = text.chips.zip(icons, ::ListingChip),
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
