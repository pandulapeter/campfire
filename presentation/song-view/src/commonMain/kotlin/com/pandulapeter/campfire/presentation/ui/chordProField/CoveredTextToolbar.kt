/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProField

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import com.pandulapeter.campfire.presentation.ui.components.menu.LocalOverlayState

/** [toolbar], by default the platform's text toolbar, as a [CoveredTextToolbar], covered while any menu of the app is open. */
@Composable
internal fun rememberCoveredTextToolbar(toolbar: TextToolbar = LocalTextToolbar.current): TextToolbar {
    val overlayState = LocalOverlayState.current
    val covered = remember(toolbar, overlayState) { CoveredTextToolbar(toolbar, isCovered = { overlayState.isAnyMenuOpen }) }
    LaunchedEffect(covered) { snapshotFlow { overlayState.isAnyMenuOpen }.collect(covered::onCoveredChanged) }
    return covered
}

/**
 * [toolbar], whose menu is put away while a menu of the app is open ([isCovered]) and comes back as that closes: the
 * platform draws it over every popup of the app, so over the entries that act on the selection it is shown for. What the
 * field last asked for is kept meanwhile, and counts as shown until the field hides it, so that the field neither asks
 * again nor leaves a menu the platform closed by itself to come back.
 *
 * Android's field asks for no such menu: its own is emptied instead (`filterTextContextMenuComponents`, on the Visual
 * pane's lines and on [ChordProFieldText]).
 */
internal class CoveredTextToolbar(private val toolbar: TextToolbar, private val isCovered: () -> Boolean) : TextToolbar {

    private var request: Request? = null

    override val status get() = if (request == null) toolbar.status else TextToolbarStatus.Shown

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?,
        onAutofillRequested: (() -> Unit)?,
    ) {
        val asked = Request(rect, onCopyRequested, onPasteRequested, onCutRequested, onSelectAllRequested, onAutofillRequested)
        request = asked
        if (!isCovered()) show(asked)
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
        request = null
        toolbar.hide()
    }

    /** Puts the menu asked for away as a menu of the app opens, and back as the last one closes. */
    fun onCoveredChanged(isCovered: Boolean) {
        val asked = request ?: return
        if (isCovered) toolbar.hide() else show(asked)
    }

    private fun show(request: Request) = toolbar.showMenu(
        rect = request.rect,
        onCopyRequested = request.onCopy,
        onPasteRequested = request.onPaste,
        onCutRequested = request.onCut,
        onSelectAllRequested = request.onSelectAll,
        onAutofillRequested = request.onAutofill,
    )

    private class Request(
        val rect: Rect,
        val onCopy: (() -> Unit)?,
        val onPaste: (() -> Unit)?,
        val onCut: (() -> Unit)?,
        val onSelectAll: (() -> Unit)?,
        val onAutofill: (() -> Unit)?,
    )
}
