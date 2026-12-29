/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

/**
 * The timing of a bar heard in another meter or at another tempo than its play opens in ([GridPlayedBar.timing]).
 *
 * @property time Its time signature, as `{time}` writes it.
 * @property tempoRatio Its beats a minute over those of the play's opening ([SongPlay.tempo]), each counted in its own
 *   time signature's beats, so that a tempo chosen by the reader moves every later one with it.
 */
public data class GridBarTiming(val time: String, val tempoRatio: Double)
