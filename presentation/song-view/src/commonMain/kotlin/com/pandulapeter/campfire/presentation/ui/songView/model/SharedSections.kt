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

/** What stands for a section's content in a [UnitContent]: one instance for sections equal by content, equal to no other. */
internal class SharedSection

/**
 * Hands out the [SharedSection] of every section, the one the previous list had for a section equal by content. A section
 * is thus read whole once, not once for every chunk it is cut into, which for a section of thousands of lines, each a
 * chunk, is the square of them.
 */
internal class SharedSections {

    private var sharedByContent = HashMap<RenderSection, SharedSection>()

    fun of(sections: List<RenderSection>): List<SharedSection> {
        val next = HashMap<RenderSection, SharedSection>()
        val shared = sections.map { section -> next.getOrPut(section) { sharedByContent[section] ?: SharedSection() } }
        sharedByContent = next
        return shared
    }
}
