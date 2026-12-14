/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.sections.SectionKindChips
import com.pandulapeter.campfire.presentation.ui.sections.sectionKindNames
import com.pandulapeter.campfire.presentation.ui.sections.sectionKindOf

/**
 * A grid's name: the field holding its label, typed into in place ([SectionNameField], [onLabelTyped]), then the section
 * kinds as chips under it, quick fills, the one its label names marked ([sectionKindOf]). A grid has no kind of its own,
 * so a kind picked writes its name as the label ([onLabelChanged]).
 */
@Composable
internal fun SectionNames(
    label: String?,
    onLabelChanged: (String?) -> Unit,
    onLabelTyped: (String?) -> Unit,
) {
    val names = sectionKindNames()
    // A kind picked starts the field anew, so that it takes the name the kind writes even where it was typed before.
    var picks by remember { mutableIntStateOf(0) }
    key(picks) {
        SectionNameField(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
            name = label.orEmpty(),
            placeholder = null,
            breadcrumb = "Backing section renamed: typed",
            onTyped = onLabelTyped,
        )
    }
    SectionKindChips(
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
        selected = sectionKindOf(label, names),
        names = names,
        onSelected = {
            picks++
            onLabelChanged(names[it])
        },
    )
}
