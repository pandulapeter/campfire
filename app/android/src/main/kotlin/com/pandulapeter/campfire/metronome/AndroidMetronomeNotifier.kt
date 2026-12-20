/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.metronome

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.os.Build
import androidx.core.graphics.createBitmap
import com.pandulapeter.campfire.R
import com.pandulapeter.campfire.presentation.ui.platform.MetronomeNotification
import com.pandulapeter.campfire.presentation.ui.platform.MetronomeNotifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/** Starts [CampfireMetronomeService] for a playing click, and draws the app's icon in the wallpaper's color for it. */
class AndroidMetronomeNotifier(private val context: Context) : MetronomeNotifier {

    // The service follows the engine itself and stops on its own: nothing to show is not its business here, and
    // telling it would reach a service that is already gone.
    override fun onMetronomeNotificationChanged(notification: MetronomeNotification?) {
        if (notification != null) CampfireMetronomeService.start(context = context, notification = notification)
    }

    /** The launcher icon of the System color, its layers drawn whole rather than in the launcher's shape. */
    override suspend fun systemColorLogo(): ByteArray? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        return withContext(Dispatchers.Default) {
            (context.getDrawable(R.mipmap.ic_launcher_system) as? AdaptiveIconDrawable)?.let { icon ->
                val bitmap = createBitmap(LOGO_SIDE, LOGO_SIDE)
                val canvas = Canvas(bitmap)
                // A layer reaches past what is seen of it on every side, for the launcher to move it under its mask.
                val overhang = (LOGO_SIDE * AdaptiveIconDrawable.getExtraInsetFraction()).toInt()
                listOfNotNull(icon.background, icon.foreground).forEach { layer ->
                    layer.setBounds(-overhang, -overhang, LOGO_SIDE + overhang, LOGO_SIDE + overhang)
                    layer.draw(canvas)
                }
                ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, LOGO_QUALITY, it) }.toByteArray()
            }
        }
    }

    private companion object {
        /** As wide as the files of the other colors (`files/media_logo`). */
        const val LOGO_SIDE = 1024
        const val LOGO_QUALITY = 85
    }
}
