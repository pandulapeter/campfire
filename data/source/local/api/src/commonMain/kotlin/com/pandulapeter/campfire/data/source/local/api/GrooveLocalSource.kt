/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.api

import com.pandulapeter.campfire.data.model.groove.Groove

/**
 * The grooves of the library, `*.groove` files of one backing style each. A groove's text is ChordPro (the style's
 * `{x_campfire_groove}` line and its track lines), and its name is the style's `name` attribute, which this source reads
 * and names the file by: callers hand over the text alone.
 */
interface GrooveLocalSource {

    /** Every `*.groove` file in the library. One that is too large to be a groove is skipped and logged, never deleted. */
    suspend fun loadGrooves(): List<Groove>

    /** The groove stored under [fileName], read from the file. Null if there is no such file; throws if it cannot be read. */
    suspend fun loadGroove(fileName: String): Groove?

    /**
     * Writes [text] under a file name derived from the name of the style it holds, suffixed until it is free, and returns
     * the groove it became.
     */
    suspend fun createGroove(text: String): Groove

    /** Writes [text] over the file called [fileName], creating it where it is missing, and returns the groove it became. */
    suspend fun saveGroove(fileName: String, text: String): Groove

    /**
     * Writes [text] for the groove stored under [fileName] and, where the style's name in it gives another file name than
     * the stored text's name gave, moves the file to that name, suffixed until it is free. Nothing in the library points
     * at a groove by its file name (a song holds a copy of the style), so nothing follows the move.
     */
    suspend fun renameGroove(fileName: String, text: String): Groove

    /**
     * Reads an incoming `.groove` file called [fileName]: its first style, written as this source writes one, under the
     * file name its name would get. Where [text] holds no style, or one without a name, it is named by [fileName]'s base
     * name, as the library lists such a file, so that a backup brings back every groove it listed.
     */
    suspend fun parseGroove(fileName: String, text: String): Groove

    /**
     * Writes [groove] under the file name it carries, suffixed until it is free unless [shouldReplace] says otherwise, and
     * returns it under the name it ended up with.
     */
    suspend fun importGroove(groove: Groove, shouldReplace: Boolean): Groove

    /** Every groove file in the folder with its size in bytes, whether it could be read or not, for an export. */
    suspend fun loadGrooveFileSizes(): Map<String, Long>

    suspend fun deleteGroove(fileName: String)
}
