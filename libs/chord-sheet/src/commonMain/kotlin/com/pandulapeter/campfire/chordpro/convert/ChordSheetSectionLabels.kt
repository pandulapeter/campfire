/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

/** The section headings a chord sheet writes, for the reader of a format whose chords need no converting. */
public object ChordSheetSectionLabels {

    /**
     * A heading: its [label] without its brackets and colon, and the [type] of the ChordPro section it opens (`verse`,
     * `chorus`, `bridge`), null for one [ChordSheetConverter] writes as a comment (`Intro`).
     */
    public class Heading internal constructor(public val label: String, public val type: String?)

    /**
     * The heading [line] is where it is one and nothing else (`Verse 1`, `[Chorus]`, `Bridge x2:`), or null for any other
     * line. A bare word that is as likely sung (`Tag`) is a heading only where the line [startsParagraph].
     */
    public fun headingOf(line: String, startsParagraph: Boolean): Heading? =
        ChordSheetHeadings.parse(line)?.takeIf { startsParagraph || !it.isAmbiguous }?.let { Heading(label = it.label, type = it.type) }
}
