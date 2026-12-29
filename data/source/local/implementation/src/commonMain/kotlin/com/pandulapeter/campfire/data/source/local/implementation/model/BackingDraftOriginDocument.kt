/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.model

import kotlinx.serialization.Serializable

/**
 * The on-disk shape of `backing-draft-origin.json`: a built-in's id, or a library style's file name with the text its
 * file held, the song's style's; and the same of each style a section plays, by its name ([styles]). Beside them, as
 * what else the draft's text has no word for, the volumes its styles' tracks play at, by the style's name
 * ([trackVolumes]), and its chart as it was last taken ([takenChart]). Only gains fields; one with neither name is no origin.
 */
@Serializable
internal data class BackingDraftOriginDocument(
    val builtInId: String? = null,
    val styleFileName: String? = null,
    val styleText: String? = null,
    val styles: Map<String, BackingDraftOriginDocument> = emptyMap(),
    val trackVolumes: Map<String, List<Float>> = emptyMap(),
    val takenChart: String? = null,
)
