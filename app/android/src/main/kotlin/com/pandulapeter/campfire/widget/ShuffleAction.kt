/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.state.updateAppWidgetState

/**
 * The random picks widget's button: draws new picks for that one widget at once. Glance makes it by its class name, with
 * no arguments, which is why it is a class of its own, and why `proguard-rules.pro` keeps its constructor.
 */
class ShuffleAction : ActionCallback {

    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val isDrawn = tryDrawing("draw new picks") {
            updateAppWidgetState(context, glanceId) { it.drawRandomPicks(System.currentTimeMillis()) }
            // Drawn at once as well, as every other redraw is: the session `update` reaches may be held back while the app is
            // in the background, which would leave the old picks on the home screen after the press.
            RandomPicksWidget().apply {
                drawNow(context, glanceId)
                update(context, glanceId)
            }
        }
        if (isDrawn) println("Random picks widget drew new picks")
    }
}
