/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import com.pandulapeter.campfire.presentation.ui.songLayout.FoldableKind
import com.pandulapeter.campfire.presentation.ui.songLayout.UNNAMED_SECTION_HEADER
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SectionHeaderShownTest {

    @Test
    fun `a named section keeps its pill with collapsible sections off`() {
        assertTrue(isSectionHeaderShown("Verse 1", wholeSectionKind = null, hasBackingPlace = false, headsUnnamedSections = false))
    }

    @Test
    fun `an unnamed section keeps its pill while sections can fold even in read only mode`() {
        assertTrue(isSectionHeaderShown(UNNAMED_SECTION_HEADER, wholeSectionKind = null, hasBackingPlace = false, headsUnnamedSections = true))
    }

    @Test
    fun `an unnamed section has no empty pill with collapsible sections off`() {
        assertFalse(isSectionHeaderShown(UNNAMED_SECTION_HEADER, wholeSectionKind = null, hasBackingPlace = false, headsUnnamedSections = false))
    }

    @Test
    fun `an unnamed section its backing plays keeps its pill for the play button with collapsible sections off`() {
        assertTrue(isSectionHeaderShown(UNNAMED_SECTION_HEADER, wholeSectionKind = null, hasBackingPlace = true, headsUnnamedSections = false))
    }

    @Test
    fun `an unnamed section of nothing but tablature is headed by its toggle row rather than a pill`() {
        assertFalse(isSectionHeaderShown(UNNAMED_SECTION_HEADER, wholeSectionKind = FoldableKind.TAB, hasBackingPlace = false, headsUnnamedSections = true))
    }

    @Test
    fun `a section with no header has no pill`() {
        assertFalse(isSectionHeaderShown(null, wholeSectionKind = null, hasBackingPlace = true, headsUnnamedSections = true))
    }
}
