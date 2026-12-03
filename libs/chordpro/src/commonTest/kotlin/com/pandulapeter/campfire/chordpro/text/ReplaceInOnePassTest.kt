/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.text

import kotlin.test.Test
import kotlin.test.assertEquals

class ReplaceInOnePassTest {

    private fun assertReplacesAsReplaceDoes(regex: Regex, input: String) {
        val transform = { match: MatchResult -> "<${match.groupValues.joinToString("|")}>" }
        assertEquals(regex.replace(input, transform), regex.replaceInOnePass(input, transform))
    }

    @Test
    fun `it replaces what replace does with the text around the matches kept`() {
        assertReplacesAsReplaceDoes(Regex("\\(([A-G])(m)?\\)"), "one (Am) two (G)")
        assertReplacesAsReplaceDoes(Regex("\\(([A-G])(m)?\\)"), "(C)")
        assertReplacesAsReplaceDoes(Regex("\\(([A-G])(m)?\\)"), "none")
    }

    @Test
    fun `empty matches replace nothing between the characters`() = assertReplacesAsReplaceDoes(Regex("x*"), "axxb")
}
