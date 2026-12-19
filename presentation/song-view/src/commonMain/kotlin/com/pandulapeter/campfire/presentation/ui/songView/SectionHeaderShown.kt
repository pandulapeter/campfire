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

/**
 * Whether a section's [header] is drawn as its pill (or card title row): always where it names the section. A section the
 * file gives no name ([UNNAMED_SECTION_HEADER]) has a pill only for what it holds, the chevron that folds it and the play
 * button of its backing ([hasBackingPlace]). Where sections can fold ([headsUnnamedSections], Collapsible sections on) it
 * keeps an empty pill as wide as the chevron's even while nothing folds (read only mode), so that the song does not move
 * as that mode is switched; with Collapsible sections off it never holds a chevron, and an empty pill would only be a
 * gap. One that is nothing but tablature or a grid ([wholeSectionKind]) is headed by the toggle row named after that.
 */
internal fun isSectionHeaderShown(
    header: String?,
    wholeSectionKind: FoldableKind?,
    hasBackingPlace: Boolean,
    headsUnnamedSections: Boolean,
) = when (header) {
    null -> false
    UNNAMED_SECTION_HEADER -> wholeSectionKind == null && (headsUnnamedSections || hasBackingPlace)
    else -> true
}
