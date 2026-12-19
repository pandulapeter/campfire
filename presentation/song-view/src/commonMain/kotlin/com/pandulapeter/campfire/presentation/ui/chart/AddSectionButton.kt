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

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add_section

/** Add section, a dropdown of the usual names and Other, which asks for one ([SectionNameMenu]): a grid section labelled with the name picked. */
@Composable
internal fun AddSectionButton(
    modifier: Modifier = Modifier,
    onSectionAdded: (label: String?) -> Unit,
) {
    SectionNameMenu(
        modifier = modifier,
        title = stringResource(Res.string.backing_add_section),
        button = { open -> AddSectionPill(onClick = open) },
        onPicked = onSectionAdded,
    )
}
