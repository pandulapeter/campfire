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

import androidx.compose.ui.unit.IntSize
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.fetch.SourceFetchResult
import coil3.request.ImageRequest
import coil3.request.Options
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okio.Buffer
import okio.use

/**
 * What the picture called [name] is asked of Coil by, read through [loader] and decoded at [decodeSize] where one is
 * given (else at the size it is laid out at). Its decoded copies are kept in Coil's memory cache under the loader's
 * [SongImageLoader.cacheKey] and the name, with a fetcher of their own on the request rather than on the app's image
 * loader, so a screen that brings its own loader needs nothing registered. One [isDrawnInMemory] goes onto a canvas over a
 * bitmap rather than onto the screen.
 */
fun songPictureRequest(context: PlatformContext, loader: SongImageLoader, name: String, decodeSize: IntSize? = null, isDrawnInMemory: Boolean = false) =
    ImageRequest.Builder(context)
        .data(SongPictureData(name))
        .fetcherFactory(SongPictureFetcher.Factory(loader))
        .memoryCacheKey("${loader.cacheKey}/$name")
        .apply { decodeSize?.let { size(it.width, it.height) } }
        .apply { if (isDrawnInMemory) decodedForMemoryCanvas() }
        .build()

/** Two, so that a song of many still fills in quickly. */
private val decodings = Semaphore(permits = 2)

/** What a song's picture is asked of Coil by. */
private class SongPictureData(val name: String)

private class SongPictureFetcher(
    private val data: SongPictureData,
    private val options: Options,
    private val loader: SongImageLoader,
    private val imageLoader: ImageLoader,
) : Fetcher {

    /**
     * Read and decoded in one step, a few pictures at a time ([decodings]), whichever loader or screen asks: Skia decodes a
     * picture whole before it scales it down, a hundred megabytes for a phone's photo, and a song's are all asked for as it
     * opens, which on iOS ends an app holding a few dozen of them at once. Decoded by Coil after the fetch, the files of all
     * of them would wait in memory together too.
     *
     * A picture with nothing to show is an error to Coil, which leaves its room as it is.
     */
    override suspend fun fetch(): FetchResult = decodings.withPermit {
        val bytes = loader.loadImage(data.name) ?: throw IllegalStateException("No picture called ${data.name}.")
        ImageSource(source = Buffer().write(bytes), fileSystem = options.fileSystem).use { source ->
            val file = SourceFetchResult(source = source, mimeType = null, dataSource = DataSource.DISK)
            val decoded = imageLoader.components.newDecoder(file, options, imageLoader)?.first?.decode() ?: throw IllegalStateException("${data.name} cannot be decoded.")
            ImageFetchResult(image = decoded.image, isSampled = decoded.isSampled, dataSource = DataSource.DISK)
        }
    }

    class Factory(private val loader: SongImageLoader) : Fetcher.Factory<SongPictureData> {
        override fun create(data: SongPictureData, options: Options, imageLoader: ImageLoader) = SongPictureFetcher(data, options, loader, imageLoader)
    }
}
