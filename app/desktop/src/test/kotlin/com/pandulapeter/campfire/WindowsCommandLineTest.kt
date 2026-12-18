/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire

import kotlin.test.Test
import kotlin.test.assertEquals

internal class WindowsCommandLineTest {

    @Test
    fun `an argument read through the code page is taken as the command line writes it`() {
        val commandLine = listOf("C:\\Program Files\\Campfire\\Campfire.exe", "C:\\Songs\\Erdő 🔥.cho", "D:\\Песни\\Катюша.cho", "campfire://tuner")
        val args = listOf("C:\\Songs\\Erdo ??.cho", "D:\\?????\\??????.cho", "campfire://tuner")
        assertEquals(commandLine.drop(1), argumentsRecovered(args, commandLine))
    }

    @Test
    fun `the runtime’s own options before the arguments are left out`() {
        val commandLine = listOf("java.exe", "-cp", "C:\\app\\ő.jar", "MainKt", "C:\\Songs\\Ősz.cho")
        assertEquals(listOf("C:\\Songs\\Ősz.cho"), argumentsRecovered(listOf("C:\\Songs\\Osz.cho"), commandLine))
    }

    @Test
    fun `arguments the command line does not end in stay as they were read`() {
        val expanded = listOf("a.cho", "b.cho")
        assertEquals(expanded, argumentsRecovered(expanded, listOf("Campfire.exe", "*.cho")))
        assertEquals(expanded, argumentsRecovered(expanded, listOf("b.cho")))
        assertEquals(listOf("Other.cho"), argumentsRecovered(listOf("Other.cho"), listOf("Campfire.exe", "Ősz.cho")))
        assertEquals(listOf("a.cho"), argumentsRecovered(listOf("a.cho"), emptyList()))
    }
}
