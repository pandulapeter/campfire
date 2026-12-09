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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_no_backing
import com.pandulapeter.campfire.presentation.resources.backing_section_edit
import com.pandulapeter.campfire.presentation.resources.backing_sung_over
import com.pandulapeter.campfire.presentation.resources.ic_edit
import org.jetbrains.compose.resources.painterResource

/**
 * A lyric section on the editor's Backing chart: one row naming it as a section's head names a grid, and under the name what
 * plays under it, "Sung over Intro" ([gridTitle]) or "No backing", then the groove it plays where its directive names
 * one. The times its grid plays stand beside the name as a repeated section's do, the pass heard while it plays, and
 * the whole row is lit while it is heard. The whole row opens its sheet; the pencil only says so, at the place every
 * section's pencil is.
 */
@Composable
internal fun SungPartRow(
    title: String,
    gridTitle: String?,
    backing: SungBacking,
    litPass: Int?,
    isLit: Boolean,
    onClick: () -> Unit,
) = Row(
    modifier = Modifier
        .fillMaxWidth()
        .padding(top = 8.dp)
        .clip(MaterialTheme.shapes.medium)
        .clickable(onClickLabel = textResource(Res.string.backing_section_edit, title), role = Role.Button, onClick = onClick),
    verticalAlignment = Alignment.Top,
) {
    SectionName(
        modifier = Modifier.weight(1f),
        title = title,
        passes = backing.times.takeIf { gridTitle != null },
        groove = backing.groove.takeIf { gridTitle != null },
        litPass = litPass,
        isLit = isLit,
        isMerged = false,
        notes = listOf(if (gridTitle == null) stringResource(Res.string.backing_no_backing) else textResource(Res.string.backing_sung_over, gridTitle)),
    )
    Box(modifier = Modifier.size(SUNG_PART_ICON_SIZE), contentAlignment = Alignment.Center) {
        Icon(
            modifier = Modifier.size(18.dp),
            painter = painterResource(Res.drawable.ic_edit),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The pencil's place, a touch target's, as a section head's pencil button takes. */
private val SUNG_PART_ICON_SIZE = 48.dp
