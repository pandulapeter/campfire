/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

/** The bar heard, its section, and the pass of it heard, read once per beat for every section. */
internal class LitPlace(lane: ChordLane, val bar: Int?, val pass: Int?) {
    val section = bar?.let(lane::sectionOf)
}
