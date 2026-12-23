/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

/**
 * What a song's file may say besides the song itself, each of which an export can leave out ([ChordProExtras]): what
 * mostly matters to the library the song is kept in, and nothing another ChordPro program needs to show or play it.
 */
public enum class ChordProExtra {

    /** The song's tags, `{tag}` and `{meta: tag …}`. */
    TAGS,

    /** The pictures of its `{image}` directives and its `{meta: cover …}`. */
    IMAGES,

    /** The files of its `{meta: attachment …}` lines. */
    ATTACHMENTS,

    /** The strokes drawn on it. */
    DRAWINGS,

    /**
     * What only the backing reads: its styles and what names them, what each section is sung over, how its tabs and tunes
     * play, and the grids hidden from its page, which are written to be played alone. A grid the page shows is the song's.
     */
    BACKING,
}
