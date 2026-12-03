/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songInfo

import com.pandulapeter.campfire.chordpro.ChordProParser

/**
 * Whether [text] attaches a file this device lacks, [fileSizes] being the ones it holds (`SongAttachmentEditing.fileSizes`);
 * never before they are listed. Read on the frame of a swipe, so a text that cannot attach anything is not scanned.
 */
fun hasMissingAttachments(text: String, fileSizes: Map<String, Long>?): Boolean =
    fileSizes != null && text.contains(ATTACHMENT, ignoreCase = true) && ChordProParser.parseMetadata(text).attachments.any { it.source !in fileSizes }

private const val ATTACHMENT = "attachment"
