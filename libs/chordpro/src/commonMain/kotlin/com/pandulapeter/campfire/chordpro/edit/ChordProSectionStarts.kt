/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.grid.GridSectionLabels

/** The line that opens a section of a song, see [startOf]. */
public object ChordProSectionStarts {

    /**
     * The `{start_of_<environment>}` line opening a section, naming it [label] (`{start_of_verse: label="Verse 2, quiet"}`)
     * where that is not null or blank (a grid's by its plain argument where it can be, `{start_of_grid: Intro}`), as a
     * `{start_of_grid}` is labelled ([GridSectionLabels.directiveOf]), the label as a directive's value may hold it
     * ([ChordProDirectiveValues.name]: one line, no braces).
     */
    public fun startOf(environment: String, label: String?): String = GridSectionLabels.directiveOf("start_of_$environment", null, label)
}
