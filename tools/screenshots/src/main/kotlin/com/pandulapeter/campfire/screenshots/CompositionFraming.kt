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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.Density
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.theme.ProvideScriptFaces
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.emptyFlow
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import java.io.File
import kotlin.math.roundToInt

/**
 * Draws the stores' [Composition]s, or where not [isForStores] the README's and the website's, from the banners' renders
 * in [renders] and writes their files: the README's banners into [readme], the others into [output]. One whose banner
 * is for the stores is drawn in every language whose texts are in [texts], from that language's renders, and so is one
 * whose output path names `{language}` without a banner (a store that keeps the same image per listing). With [stores],
 * only theirs are drawn. Returns how many images were missing a render.
 */
internal suspend fun frameCompositions(
    renders: File,
    texts: File,
    output: File,
    readme: File,
    isForStores: Boolean,
    stores: Set<String>?,
    onlyLanguages: Set<String>?,
): Int {
    val byLanguage = readAllListingTexts(texts)
    var missing = 0
    compositions.filter { composition ->
        composition.isForStores == isForStores && (stores == null || composition.outputs.any { it.path.substringBefore('/') in stores })
    }.forEach { composition ->
        val banner = composition.banner?.let(::banner)
        val isPerLanguage = banner?.isForStores == true || composition.outputs.any { "{language}" in it.path }
        val languages = if (isPerLanguage) byLanguage.keys.filter { onlyLanguages == null || it in onlyLanguages } else listOf(ENGLISH)
        languages.forEach { language ->
            val folder = if (banner?.isForStores == true) "${banner.folder}/$language" else banner?.folder
            val slots = composition.elements.filterIsInstance<Composition.Screen>().map { it.slot }
            val sources = slots.associateWith { slot -> File(renders, "$folder/${checkNotNull(banner).fileName(slot)}.png") }
            val absent = sources.values.filterNot(File::isFile)
            if (absent.isNotEmpty()) {
                missing++
                absent.forEach { println("missing: ${it.relativeTo(renders)}") }
                return@forEach
            }
            val image = draw(
                composition = composition,
                screens = sources.mapValues { (_, file) -> Image.makeFromEncoded(file.readBytes()).toComposeImageBitmap() },
                lightSlots = slots.filter { banner?.slots?.get(it)?.second?.uiMode == UserPreferences.UiMode.LIGHT }.toSet(),
                texts = byLanguage[language].orEmpty(),
                isRightToLeft = isRightToLeft(language),
            )
            val partWidth = image.width / composition.outputs.size
            composition.outputs.forEachIndexed { index, target ->
                val file = File(if (target.isReadme) readme else output, target.path.replace("{language}", language))
                file.parentFile.mkdirs()
                file.writeBytes(encodeImage(image = image.part(left = index * partWidth, width = partWidth), extension = file.extension, hasAlpha = target.hasAlpha))
                println("composed $file")
            }
        }
    }
    return missing
}

/** [composition]'s image, with the bundled script faces registered as the app's own renders register them, since Inter has no Hebrew. */
private suspend fun draw(
    composition: Composition,
    screens: Map<Int, ImageBitmap>,
    lightSlots: Set<Int>,
    texts: Map<String, ListingText>,
    isRightToLeft: Boolean,
): Image {
    val scene = ImageComposeScene(
        width = (composition.widthPx * composition.scale).roundToInt(),
        height = (composition.heightPx * composition.scale).roundToInt(),
        density = Density(composition.scale),
        coroutineContext = Dispatchers.Main,
    ) {
        ProvideScriptFaces(neededScriptFaces = emptyFlow()) {
            CompositionImage(composition = composition, screens = screens, lightSlots = lightSlots, texts = texts, isRightToLeft = isRightToLeft)
        }
    }
    return try {
        scene.renderLoaded()
    } finally {
        scene.close()
    }
}

private fun Image.part(left: Int, width: Int): Image {
    if (left == 0 && width == this.width) return this
    val surface = Surface.makeRasterN32Premul(width, height)
    surface.canvas.drawImageRect(this, Rect.makeXYWH(left.toFloat(), 0f, width.toFloat(), height.toFloat()), Rect.makeWH(width.toFloat(), height.toFloat()))
    return surface.makeImageSnapshot()
}

private const val ENGLISH = "en"
