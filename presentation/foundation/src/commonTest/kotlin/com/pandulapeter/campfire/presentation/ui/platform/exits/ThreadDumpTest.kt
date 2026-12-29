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

class ThreadDumpTest {

    private val dump = """
        ----- pid 4242 at 2026-12-29 03:12:00 -----
        Cmd line: com.pandulapeter.campfire
        Build fingerprint: 'google/a/b:17/C/1:user/release-keys'

        DALVIK THREADS (3):
        "main" prio=5 tid=1 Blocked
          | group="main" sCount=1
          at a.b.c(Unknown Source:3)
          - waiting to lock <0x0a> (a java.lang.Object) held by thread 12
          at android.os.Looper.loop(Looper.java:288)

        "Signal Catcher" daemon prio=10 tid=6 Runnable
          | group="system" sCount=0
          native: #00 pc 0053a6e0  /apex/libart.so

        "worker" prio=5 tid=12 Waiting
          at d.e.f(Unknown Source:9)
          - waiting to lock <0x0b> (a java.lang.Object) held by thread 1

        "other" prio=5 tid=2 Waiting
          at g.h.i(Unknown Source:1)

        ----- end 4242 -----
    """.trimIndent()

    @Test
    fun `the main thread is taken with the ones holding what it waits for`() = assertEquals(
        """
        Build fingerprint: 'google/a/b:17/C/1:user/release-keys'
        "main" prio=5 tid=1 Blocked
          at a.b.c(Unknown Source:3)
          - waiting to lock <0x0a> (a java.lang.Object) held by thread 12
          at android.os.Looper.loop(Looper.java:288)
        "worker" prio=5 tid=12 Waiting
          at d.e.f(Unknown Source:9)
          - waiting to lock <0x0b> (a java.lang.Object) held by thread 1
        """.trimIndent(),
        blockedThreadsOf(dump),
    )

    @Test
    fun `a dump cut short or of something else is read as far as it goes`() {
        dump.indices.forEach { blockedThreadsOf(dump.take(it)) }
        assertEquals("", blockedThreadsOf("nothing of the kind"))
    }
}
