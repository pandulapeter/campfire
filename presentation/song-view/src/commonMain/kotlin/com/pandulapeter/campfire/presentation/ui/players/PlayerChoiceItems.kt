/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.players

import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_check
import com.pandulapeter.campfire.presentation.ui.components.menu.CampfireMenuItem
import org.jetbrains.compose.resources.painterResource

/**
 * The entries of a menu asking who a line is for ([playerChoices]), the one [written] names checked ([isWrittenFor]),
 * each picked through the menu's [select] with its selector. Disabled where [isEnabled] is false: nothing at the caret
 * can take a selector. Entries take focus only where [isFocusable], the Shortcuts' menus keeping the caret in the field.
 */
@Composable
internal fun PlayerChoiceItems(
    written: String?,
    isEnabled: Boolean,
    isFocusable: Boolean,
    select: (action: () -> Unit) -> Unit,
    onPicked: (selector: String?) -> Unit,
) = playerChoices().forEach { choice ->
    val isCurrent = isEnabled && isWrittenFor(written, choice.selector)
    CampfireMenuItem(
        modifier = Modifier.focusProperties { canFocus = isFocusable }.semantics { selected = isCurrent },
        text = { Text(choice.label) },
        trailingIcon = if (isCurrent) {
            { Icon(painter = painterResource(Res.drawable.ic_check), contentDescription = null) }
        } else {
            null
        },
        enabled = isEnabled,
        onClick = { select { onPicked(choice.selector) } },
    )
}
