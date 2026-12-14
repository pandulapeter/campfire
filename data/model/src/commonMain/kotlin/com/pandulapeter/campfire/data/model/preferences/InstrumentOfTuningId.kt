/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.preferences

/**
 * The instrument a tuning id belongs to: the one whose id it is, or the one with the longest id it starts with
 * followed by `_`, so that `guitar_seven_string_drop_a` is the seven-string guitar rather than the guitar.
 */
fun UserPreferences.Instrument.Companion.ofTuningId(tuningId: String) = UserPreferences.Instrument.entries
    .filter { tuningId == it.id || tuningId.startsWith(it.id + "_") }
    .maxByOrNull { it.id.length }
