/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.song

/**
 * A song renamed halfway: written under its new name, with the old file still there.
 *
 * @param song The song under its new name.
 * @param text What the old file held and the new one was written with, which tells later whether either changed since.
 */
data class SongCopy(
    val song: Song,
    val text: String,
)
