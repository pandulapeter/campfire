/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus

/** The platform's text toolbar as a [SteadyTextToolbar]. */
@Composable
internal fun rememberSteadyTextToolbar(): TextToolbar {
    val toolbar = LocalTextToolbar.current
    return remember(toolbar) { SteadyTextToolbar(toolbar) }
}

/**
 * [toolbar], whose menu counts as shown until the text field hides it. iOS closes the menu by itself as the typing starts
 * and then reports it hidden, and a field hides no menu that says it is: Compose's iOS text input would go on holding the
 * one asked for and open it again the next time the text moves.
 */
internal class SteadyTextToolbar(private val toolbar: TextToolbar) : TextToolbar {

    private var isAskedFor = false

    override val status get() = if (isAskedFor) TextToolbarStatus.Shown else toolbar.status

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?,
        onAutofillRequested: (() -> Unit)?,
    ) {
        isAskedFor = true
        toolbar.showMenu(
            rect = rect,
            onCopyRequested = onCopyRequested,
            onPasteRequested = onPasteRequested,
            onCutRequested = onCutRequested,
            onSelectAllRequested = onSelectAllRequested,
            onAutofillRequested = onAutofillRequested,
        )
    }

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?,
    ) = showMenu(
        rect = rect,
        onCopyRequested = onCopyRequested,
        onPasteRequested = onPasteRequested,
        onCutRequested = onCutRequested,
        onSelectAllRequested = onSelectAllRequested,
        onAutofillRequested = null,
    )

    override fun hide() {
        isAskedFor = false
        toolbar.hide()
    }
}
