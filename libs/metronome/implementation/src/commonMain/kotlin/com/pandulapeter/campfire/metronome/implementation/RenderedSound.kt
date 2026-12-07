/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.metronome.implementation

/**
 * An accompaniment's hit rendered once for the output's rate, reverb tail included, and played every time round the
 * loop. [id] names it within its stream, for an output that keeps a copy of its own (the web's buffers) to copy it once.
 *
 * @param cutsOpenHat Whether it strikes the closed hi-hat, which cuts short every [isOpenHat] sound struck before it.
 */
internal class RenderedSound(
    val id: Int,
    val samples: FloatArray,
    val cutsOpenHat: Boolean,
    val isOpenHat: Boolean,
)
