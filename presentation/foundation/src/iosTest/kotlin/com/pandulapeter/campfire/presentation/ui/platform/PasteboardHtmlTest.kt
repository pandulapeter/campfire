/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PasteboardHtmlTest {

    @Test
    fun `a browser’s copy whose contents were refused is no empty clipboard`() {
        assertNull(PasteboardHtml.read(emptyMap<Any, Any>()))
        assertNull(PasteboardHtml.read(mapOf("public.html" to null, "public.utf8-plain-text" to null)))
    }

    @Test
    fun `a browser’s copy is read by its text`() {
        assertEquals(
            ClipboardText.Text("Am  C\nHello"),
            PasteboardHtml.read(mapOf("public.html" to "<p>Am  C<br>Hello</p>", "public.utf8-plain-text" to "Am  C\nHello")),
        )
    }

    @Test
    fun `a browser’s copy of blank text is an empty clipboard`() {
        assertEquals(ClipboardText.None, PasteboardHtml.read(mapOf("public.html" to "<p> </p>", "public.utf8-plain-text" to " ")))
    }
}
