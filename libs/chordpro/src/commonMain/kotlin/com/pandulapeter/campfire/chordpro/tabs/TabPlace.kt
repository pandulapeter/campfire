/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.tabs

/**
 * Where something of a tab is written: on its [lines] (indices among the tab environment's lines, blank ones not counted,
 * as [TabPlayedBar.lines] counts them) at the [columns] of the text as written, each line holding those it reaches.
 */
public data class TabPlace(val lines: IntRange, val columns: IntRange)
