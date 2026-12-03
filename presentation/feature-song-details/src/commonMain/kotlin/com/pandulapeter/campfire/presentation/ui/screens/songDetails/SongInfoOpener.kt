/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

/**
 * The way to the About the song sheet ([open]), and whether it has an attachment to ask about: one the song names that this
 * device lacks, which the title then marks (never in read only mode, where nothing can be done about it).
 */
internal class SongInfoOpener(
    val isAttachmentMissing: Boolean,
    val open: () -> Unit,
)
