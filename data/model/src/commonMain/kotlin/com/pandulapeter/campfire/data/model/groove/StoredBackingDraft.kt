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
 * The Backing screen's draft as it is kept on the device: its ChordPro [text], and where its groove came from, if known.
 *
 * @param grooveOrigins Where each groove a section plays other than the song's came from, by the name the text names it.
 */
data class StoredBackingDraft(
    val text: String,
    val origin: GrooveOrigin?,
    val grooveOrigins: Map<String, GrooveOrigin> = emptyMap(),
)
