/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import com.pandulapeter.campfire.presentation.ui.chart.LocalPartJumps
import com.pandulapeter.campfire.presentation.ui.chart.PartJump
import com.pandulapeter.campfire.presentation.ui.chart.PartJumps
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * What follows a sheet of the chart or the Visual pane once it has slid out ([closed]), since it stands over what its
 * edits write: the part an edit made or changed flashed on the page, which goes to it where it is out of view
 * ([flash], [PartJumps.flash]), or whatever else is to be done then ([perform]). A part only moved flashes where the sheet
 * was left standing on it ([moved]): the page has not followed it.
 */
@Stable
internal class SheetAftermath(private val scope: CoroutineScope, private val jumps: PartJumps?) {

    private var action: (() -> Unit)? = null
    private var isMoved = false

    /** Does [action] once the sheet is gone, or nothing where that is null, in place of what was to follow before. */
    fun perform(action: (() -> Unit)?) {
        this.action = action
    }

    /** Flashes what [target] names once the sheet is gone, asked only then: the edit is read by the page meanwhile. */
    fun flash(target: () -> PartJump) = perform { flashNow(target()) }

    /** Starts typing into the part added at [target] once the sheet is gone ([start]), and flashes it where it then stands. */
    fun typeInto(target: () -> PartJump, start: () -> Unit) = perform {
        start()
        scope.launch {
            // Away from the viewport the part is a placeholder until it is typed into, whose flash would leave with it.
            withFrameNanos { }
            jumps?.flash(target(), isPageStill = true)
        }
    }

    fun moved() {
        isMoved = true
    }

    /** The sheet is gone, having stood on [standingOn], or on a part taken out where that is null. */
    fun closed(standingOn: PartJump?) {
        val followed = action
        val movedTo = standingOn.takeIf { isMoved }
        action = null
        isMoved = false
        if (followed != null) followed() else movedTo?.let(::flashNow)
    }

    private fun flashNow(target: PartJump) {
        scope.launch { jumps?.flash(target) }
    }
}

@Composable
internal fun rememberSheetAftermath(): SheetAftermath {
    val scope = rememberCoroutineScope()
    val jumps = LocalPartJumps.current
    return remember(scope, jumps) { SheetAftermath(scope, jumps) }
}
