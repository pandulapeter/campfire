/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.audience

/**
 * Where everything on a page of the audience screen is at the text size chosen for it. Every other measure in it is a
 * multiple of [size], and the columns are read from the left; a page read from the right is mirrored as it is drawn.
 *
 * @param size The page's text size in pixels.
 * @param width The columns' and the gaps' between them.
 */
internal class AudienceLayout(val size: Float, val width: Float, val height: Float, val columns: List<Column>) {

    class Column(val left: Float, val width: Float, val rows: List<Row>)

    /**
     * The words of [words] of a line of the page's section [section]: its heading's where [line] is null.
     *
     * @param left How far the row is set in from its column's side.
     */
    class Row(val section: Int, val line: Int?, val words: IntRange, val left: Float, val top: Float, val width: Float, val hasChords: Boolean)
}
