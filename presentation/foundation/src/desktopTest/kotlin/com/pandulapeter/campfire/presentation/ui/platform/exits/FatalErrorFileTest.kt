/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform.exits

import kotlin.test.Test
import kotlin.test.assertEquals

class FatalErrorFileTest {

    @Test
    fun `the summary and the crashed thread are taken and not the environment`() = assertEquals(
        """
        A fatal error has been detected by the Java Runtime Environment:
        SIGSEGV (0xb) at pc=0x1, pid=4, tid=5
        C  [libskiko.dylib+0x1f00]
        Current thread (0x1):  JavaThread "AWT-EventQueue-0" [_thread_in_native, id=5]
        Native frames: (J=compiled Java code)
        C  [libskiko.dylib+0x1f00]  draw+0x10
        Java frames: (J=compiled Java code)
        j  org.jetbrains.skia.Canvas.draw()V+4
        """.trimIndent(),
        fatalErrorOf(
            """
            #
            # A fatal error has been detected by the Java Runtime Environment:
            #
            #  SIGSEGV (0xb) at pc=0x1, pid=4, tid=5
            # C  [libskiko.dylib+0x1f00]
            #

            ---------------  S U M M A R Y ------------

            Command Line: -Dx=/Users/somebody/secret

            ---------------  T H R E A D  ---------------

            Current thread (0x1):  JavaThread "AWT-EventQueue-0" [_thread_in_native, id=5]

            Native frames: (J=compiled Java code)
            C  [libskiko.dylib+0x1f00]  draw+0x10
            Java frames: (J=compiled Java code)
            j  org.jetbrains.skia.Canvas.draw()V+4

            Environment Variables:
            PATH=/Users/somebody/bin
            """.trimIndent(),
        ),
    )
}
