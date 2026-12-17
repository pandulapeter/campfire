/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

/**
 * A song's [text] after an edit of its blocks ([ChordProSongBlocks.blocksOf]), with where what the edit wrote landed, so
 * that a caret can be put there without reading the song again: the [blocks] it added, by their place among the text's
 * blocks, in order, and the [lines] it added, by their index among its written lines, in order (each empty where the
 * edit added none of that kind; a line taken out names where it stood).
 */
public data class SongBlockEdit(val text: String, val blocks: List<Int> = emptyList(), val lines: List<Int> = emptyList())
