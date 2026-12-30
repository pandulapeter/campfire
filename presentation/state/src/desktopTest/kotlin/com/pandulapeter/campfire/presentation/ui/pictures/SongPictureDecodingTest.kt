/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.pictures

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.asImage
import coil3.decode.DecodeResult
import coil3.decode.Decoder
import coil3.request.SuccessResult
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Bitmap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A song of many large pictures asks for all of them at once, and holds only a few of their files and whole pictures. */
internal class SongPictureDecodingTest {

    private val held = AtomicInteger()
    private val mostHeld = AtomicInteger()

    /** Counts a picture as held from the reading of its file on, until its decoder is done with it. */
    private inner class Pictures : SongImageLoader {
        override val cacheKey = "many"
        override val sizes = MutableStateFlow(emptyMap<String, SongImageSize>())
        override suspend fun loadSizes(names: Set<String>) = Unit
        override suspend fun loadImage(name: String): ByteArray? {
            if (name == MISSING) return null
            val now = held.incrementAndGet()
            mostHeld.updateAndGet { maxOf(it, now) }
            return ByteArray(1)
        }
    }

    private val imageLoader = ImageLoader.Builder(PlatformContext.INSTANCE)
        .components {
            add(
                Decoder.Factory { _, _, _ ->
                    Decoder {
                        delay(5)
                        held.decrementAndGet()
                        DecodeResult(image = Bitmap().apply { allocN32Pixels(1, 1) }.asImage(), isSampled = false)
                    }
                },
            )
        }
        .build()

    @Test
    fun `a song of forty pictures holds only a few of them at once`() = runBlocking {
        val pictures = Pictures()
        val results = (1..40).map { async { imageLoader.execute(songPictureRequest(PlatformContext.INSTANCE, pictures, "$it.jpg")) } }.awaitAll()
        assertTrue(results.all { it is SuccessResult }, "Not every picture was decoded.")
        assertTrue(mostHeld.get() in 1..2, "${mostHeld.get()} pictures were held at once.")
    }

    @Test
    fun `pictures that are missing keep no other from being decoded`() = runBlocking {
        val pictures = Pictures()
        val results = List(10) { imageLoader.execute(songPictureRequest(PlatformContext.INSTANCE, pictures, MISSING)) } +
            imageLoader.execute(songPictureRequest(PlatformContext.INSTANCE, pictures, "there.jpg"))
        assertEquals(1, results.count { it is SuccessResult })
    }

    private companion object {
        const val MISSING = "missing.jpg"
    }
}
