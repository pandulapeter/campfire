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
 * Why the notes of a tab's bar stay silent ([TabPlayedBar.silences]): what its system does not say about which notes they
 * are, or its columns about when they play. The one source of every explanation of it, in the editor and beside the tab.
 */
public enum class TabSilence {

    /** No instrument has as many strings as the system writes, so that its tuning is not known. */
    STRING_COUNT,

    /** The system names some of its strings, and those disagree with the standard tuning the others would be in. */
    STRING_NAMES,

    /** The system runs on past a bar's width with no bar line in it. */
    NO_BAR_LINES,

    /** The bar holds a bar line of some of its strings that the others do not have under it. */
    UNEVEN_BAR_LINES,

    /** Its notes fall on no even division of the bar, or on more than one. */
    SPACING,
}
