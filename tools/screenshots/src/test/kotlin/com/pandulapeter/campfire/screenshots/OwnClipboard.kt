/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import java.awt.datatransfer.Clipboard
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.util.concurrent.atomic.AtomicInteger

/**
 * A clipboard of the test's own for every field of the app, never the machine's. A headless JVM has none, so a field would
 * copy and paste nothing, and one provided through `LocalClipboard` stays outside the dialogs, whose layers provide the
 * scene's own again. So it takes the place of the one Compose keeps for the process, a private lazy value: re-check after
 * every Compose update (a failed lookup fails the test).
 */
internal object OwnClipboard {
    private val clipboard = Clipboard("test")

    /** How often the text put here was read, which happens on another thread that being idle says nothing of. */
    val readCount get() = reads.get()
    private val reads = AtomicInteger()

    var text: String?
        get() = clipboard.getData(DataFlavor.stringFlavor) as String?
        set(value) = clipboard.setContents(
            object : StringSelection(value) {
                override fun getTransferData(flavor: DataFlavor): Any? = super.getTransferData(flavor).also { reads.incrementAndGet() }
            },
            null,
        )

    fun install() {
        val holder = Class.forName("androidx.compose.ui.platform.PlatformClipboard_desktopKt").getDeclaredField("systemClipboard\$delegate")
        val lazy = holder.apply { isAccessible = true }.get(null)
        lazy.javaClass.getDeclaredField("_value").apply { isAccessible = true }.set(lazy, clipboard)
    }
}
