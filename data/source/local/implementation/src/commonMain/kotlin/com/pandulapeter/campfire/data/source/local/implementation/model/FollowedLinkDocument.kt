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

/** A `FollowedLink` in the preferences document, [link] being its landing address. */
@Serializable
internal data class FollowedLinkDocument(
    val link: String = "",
    val updatedAtEpochMillis: Long = 0,
    val version: String? = null,
    val failingSinceEpochMillis: Long? = null,
    val lastFailedAtEpochMillis: Long? = null,
    val needsNewerCampfire: Boolean = false,
)
