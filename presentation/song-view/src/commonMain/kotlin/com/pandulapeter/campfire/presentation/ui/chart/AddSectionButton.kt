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

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add_section
import com.pandulapeter.campfire.presentation.resources.ic_add
import org.jetbrains.compose.resources.painterResource

/** Add section, a dropdown of the usual names and Other, which asks for one ([SectionNameMenu]): a grid section labelled with the name picked. */
@Composable
internal fun AddSectionButton(
    modifier: Modifier = Modifier,
    onSectionAdded: (label: String?) -> Unit,
) {
    val label = stringResource(Res.string.backing_add_section)
    SectionNameMenu(
        modifier = modifier,
        title = label,
        button = { open ->
            FilledTonalButton(onClick = open) {
                Icon(modifier = Modifier.size(18.dp), painter = painterResource(Res.drawable.ic_add), contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(label)
            }
        },
        onPicked = onSectionAdded,
    )
}
