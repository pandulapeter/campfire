/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.pictures

import com.pandulapeter.campfire.chordpro.svg.SvgSource

/**
 * The drawings of one song, each read once however many blocks write it. What they draw is kept with the song and may be
 * hundreds of times what they are written in, so a song is read no more of them than any page draws: past [MAX_LENGTH]
 * in all, the rest are as those that cannot be drawn.
 */
internal class SongDrawings {

    private val read = HashMap<SvgSource, SvgSource?>()
    private var length = 0

    /** [source], or the one of the same text read before it; null where it is not drawn. */
    fun drawn(source: SvgSource): SvgSource? {
        // Asked by the key, as null is an answer too.
        if (source in read) return read[source]
        val drawing = if (length > MAX_LENGTH) null else source.takeIf { it.picture != null }
        if (length <= MAX_LENGTH) length += drawing?.picture?.textLength ?: REFUSED_LENGTH
        read[source] = drawing
        return drawing
    }

    private companion object {

        /** In the characters `SvgPicture.textLength` counts in: as many as the song view lays out of a whole song. */
        const val MAX_LENGTH = 200_000

        /** What one that cannot be drawn counts as, since finding that out may take as long as reading one that can. */
        const val REFUSED_LENGTH = 5_000
    }
}
