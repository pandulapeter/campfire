/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView.model

/**
 * How the dock's key chip names a song under a capo: [shapesKey] is the key of the shapes the page names its chords by,
 * which the chip names ("Em", "Capo 2"), null where the chords are named as they sound (see `ShapeNames`), and
 * [isCapoShown] is false where the chip leaves the capo out (see `SongPlayback.isCapoShownFor`).
 */
class CapoNaming(val shapesKey: String? = null, val isCapoShown: Boolean = true)
