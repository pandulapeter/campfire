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
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_new_bars_name
import com.pandulapeter.campfire.presentation.ui.sections.SectionPickerSheet
import com.pandulapeter.campfire.presentation.ui.sections.sectionKindNames
import com.pandulapeter.campfire.presentation.ui.sections.sectionKindOf
import com.pandulapeter.campfire.presentation.ui.sections.sectionLabelOf

/**
 * The name asked for the bars Add backing writes for a part, before they are written: the shared picker, titled for the
 * bars so that it never reads as renaming the part, opened on [name], the part’s own (the label binding the part to its
 * bars, as Add backing to every section writes it), selected, so that Done keeps it and a key typed replaces it. A name
 * cleared keeps [name]. Closed without Done, nothing is written.
 */
@Composable
internal fun NewBarsNameSheet(
    name: String,
    onNamed: (label: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val names = sectionKindNames()
    SectionPickerSheet(
        title = stringResource(Res.string.backing_new_bars_name),
        kind = sectionKindOf(name, names),
        name = name,
        isNameFocused = true,
        isKindTheName = true,
        onPicked = { kind, typed -> onNamed(sectionLabelOf(kind, typed, names) ?: name) },
        onDismiss = onDismiss,
    )
}
