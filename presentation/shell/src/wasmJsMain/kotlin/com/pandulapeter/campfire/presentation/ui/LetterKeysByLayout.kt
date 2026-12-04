/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalWasmJsInterop::class)

package com.pandulapeter.campfire.presentation.ui

import com.pandulapeter.campfire.presentation.ui.components.shortcuts.shortcutLetter
import kotlinx.browser.window
import org.w3c.dom.events.Event
import org.w3c.dom.events.KeyboardEvent
import kotlin.js.ExperimentalWasmJsInterop

/**
 * Makes every key event name a letter's key by the keyboard's layout ([shortcutLetter]). Compose goes by `code`, the place
 * of the key on a US keyboard, so the Z of a QWERTZ keyboard redid, in the text fields' own shortcuts as in the app's; a
 * `code` of the event's own is what both it and the shell's listeners read instead. Before any of those is added, on the
 * window in the capture phase, so that it is heard first. With Alt no shortcut is a letter's, and a Mac's types other
 * characters. What a key types and what the browser does with it are not told by `code`.
 */
internal fun startNamingLettersByLayout() {
    window.addEventListener(EVENT_KEY_DOWN, nameLetterByLayout, true)
    window.addEventListener(EVENT_KEY_UP, nameLetterByLayout, true)
}

/** Undoes [startNamingLettersByLayout]. */
internal fun stopNamingLettersByLayout() {
    window.removeEventListener(EVENT_KEY_DOWN, nameLetterByLayout, true)
    window.removeEventListener(EVENT_KEY_UP, nameLetterByLayout, true)
}

private val nameLetterByLayout: (Event) -> Unit = { event ->
    val keyEvent = event.unsafeCast<KeyboardEvent>()
    val typed = keyEvent.key.singleOrNull()
    // A virtual keyboard's event has no code, and Compose reads it otherwise.
    if (typed != null && keyEvent.code.isNotEmpty() && !keyEvent.altKey) {
        val physicalLetter = keyEvent.code.takeIf { it.startsWith(CODE_LETTER) }?.last()
        val letter = shortcutLetter(typed = typed, physicalLetter = physicalLetter)
        if (letter != physicalLetter) setCode(event, if (letter == null) CODE_UNIDENTIFIED else CODE_LETTER + letter)
    }
}

private fun setCode(event: Event, code: String) {
    js("Object.defineProperty(event, 'code', { value: code, configurable: true })")
}

private const val CODE_LETTER = "Key"
private const val CODE_UNIDENTIFIED = "Unidentified"
