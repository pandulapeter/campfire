/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.abc.api

/** What [AbcRenderer.perform] heard of a tune. */
public sealed interface AbcPerformance {

    /** Every tune of the text, in order, each as it is heard on its own. */
    public data class Tunes(val tunes: List<AbcPerformedTune>) : AbcPerformance

    /** Nothing can be played; [message] is the renderer's own account of why, for the log. */
    public data class Failed(val message: String) : AbcPerformance
}
