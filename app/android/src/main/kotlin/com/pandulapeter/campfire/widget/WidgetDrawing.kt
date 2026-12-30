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

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Build
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.compose
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Draws the widget [glanceId] from this process at once, besides the [GlanceAppWidget.update] that redraws it through
 * Glance's session.
 *
 * Glance runs a session as a WorkManager job, which the system holds back for an app in the background, on a Galaxy for
 * half a minute; and the app is in the background just when it matters most: a theme picked right before leaving, and
 * the launcher icon's switch, after which Android puts every widget of the app back to its loading layout and asks for
 * an update ([drawNowAsync]). A composition run here once ([compose]) needs no job.
 *
 * Not up to Android 12 (API 31), where Glance hands a list its rows through a service of its own rather than inside the
 * views: the composition run here and the session both put their rows there and tell the launcher to read them again, and
 * the launcher keeps the rows it read before either was written, so a song deleted stays in the widget for good (an
 * unchanged snapshot is never written again). The session's update alone brings them.
 */
internal suspend fun GlanceAppWidget.drawNow(context: Context, glanceId: GlanceId) {
    if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S) return
    // Another drawing of the same widget running at the time is one reason to fail (Glance allows one at a time); the
    // session's update still comes.
    tryDrawing("draw a widget at once") {
        val remoteViews = compose(context = context, id = glanceId)
        AppWidgetManager.getInstance(context).updateAppWidget(GlanceAppWidgetManager(context).getAppWidgetId(glanceId), remoteViews)
    }
}

/**
 * Whether [draw], which writes a widget's state or draws it, went through. Both write files, Glance's and WorkManager's,
 * which a device with no free space refuses: the widget then stays as it is until the next refresh, and the failure, left
 * to a scope of its own, would end the process. [action] is what the log says could not be done.
 */
internal suspend fun tryDrawing(action: String, draw: suspend () -> Unit): Boolean = try {
    draw()
    true
} catch (exception: CancellationException) {
    throw exception
} catch (exception: Exception) {
    println("Could not $action: ${exception.message}")
    false
}

/**
 * Draws the widgets [appWidgetIds] at once ([drawNow]), on a scope of its own: the receiver's one asynchronous result is
 * Glance's, taken by the update it starts.
 */
internal fun GlanceAppWidget.drawNowAsync(context: Context, appWidgetIds: IntArray) {
    CoroutineScope(Dispatchers.Default).launch {
        val manager = GlanceAppWidgetManager(context)
        appWidgetIds.forEach { appWidgetId ->
            // Android also names widgets the launcher has let go of since, which Glance refuses to look up.
            val glanceId = try {
                manager.getGlanceIdBy(appWidgetId)
            } catch (exception: IllegalArgumentException) {
                println("Could not draw a widget at once: ${exception.message}")
                return@forEach
            }
            drawNow(context = context, glanceId = glanceId)
        }
    }
}
