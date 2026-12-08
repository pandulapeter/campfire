/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.groove

/**
 * Edit backing's working text as it is kept on the device: the song file it edits ([fileName]), what that file held when
 * Edit backing opened on it ([fileText], which Save expects the file still to hold), the working text Edit backing opened
 * with ([openedText], what nothing unsaved is measured against), and the working [text] itself, the song's whole file
 * with its grids, style, and time signature edited.
 */
data class StoredSongBacking(
    val fileName: String,
    val fileText: String,
    val openedText: String,
    val text: String,
)
