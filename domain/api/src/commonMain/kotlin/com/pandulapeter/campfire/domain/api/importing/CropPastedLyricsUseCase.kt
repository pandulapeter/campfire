/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.importing

interface CropPastedLyricsUseCase {

    /**
     * [text], pasted into a song being edited, without the lines around the song it holds: a page's menus, comments, and
     * calls to action, as [PageCropper] tells them, and the lines heading the song with its title and artist, which are
     * no lines of a song that has its own. The blank lines between the kept ones stay. The text comes back as it is
     * where it is ChordPro (a song somebody wrote, not a page around one), where the cropper finds no song in it or
     * keeps every line, and where the cropper cannot run: a crop never costs a paste its own text, nor changes a line.
     */
    suspend operator fun invoke(text: String): String
}
