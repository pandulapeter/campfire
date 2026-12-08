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
 * The on-disk shape of `backing-draft-origin.json`: a built-in's id, or a library groove's file name with the text its
 * file held, the song's groove's; and the same of each groove a section plays, by its name ([grooves]). Only gains fields;
 * one with neither name is no origin.
 */
@Serializable
internal data class BackingDraftOriginDocument(
    val builtInId: String? = null,
    val grooveFileName: String? = null,
    val grooveText: String? = null,
    val grooves: Map<String, BackingDraftOriginDocument> = emptyMap(),
)
