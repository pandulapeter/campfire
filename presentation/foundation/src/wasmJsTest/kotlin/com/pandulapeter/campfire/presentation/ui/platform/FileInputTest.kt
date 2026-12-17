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

package com.pandulapeter.campfire.presentation.ui.platform

import kotlinx.coroutines.await
import kotlinx.coroutines.test.runTest
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.js.JsArray
import kotlin.js.length
import kotlin.test.Test
import kotlin.test.assertEquals

/** The browser's file input, its dialog never opened: the events the browser answers a pick with are sent to it by hand. */
class FileInputTest {

    @Test
    fun `files that arrive long after the window has its focus back are still picked`() = runTest {
        withFileDialogHeldBack {
            val picked = openFileInput(accept = "")
            regainFocusAndLetTimePass()
            answerWithOneFile()
            assertEquals(1, picked.await<JsArray<JsAny>?>()?.length)
        }
    }

    @Test
    fun `a dismissed dialog picks nothing and leaves no input behind`() = runTest {
        withFileDialogHeldBack {
            val picked = openFileInput(accept = "")
            dismissDialog()
            assertEquals(0, picked.await<JsArray<JsAny>?>()?.length)
            assertEquals(0, fileInputCount())
        }
    }

    /** Has the browser say that a press allows a dialog, which no test has, and none open, for as long as [block] runs. */
    private suspend fun withFileDialogHeldBack(block: suspend () -> Unit) {
        holdBackFileDialog()
        try {
            block()
        } finally {
            restoreFileDialog()
        }
    }
}

private fun holdBackFileDialog(): Unit = js(
    """{
        Object.defineProperty(navigator, 'userActivation', { configurable: true, value: { isActive: true } });
        HTMLInputElement.prototype.click = function () {};
    }"""
)

/** Takes the two stand-ins away, which uncovers what the browser's own prototypes hold. */
private fun restoreFileDialog(): Unit = js(
    """{
        delete navigator.userActivation;
        delete HTMLInputElement.prototype.click;
    }"""
)

/** Everything the page puts off as its window regains focus is run at once, as it would be were the files slower still. */
private fun regainFocusAndLetTimePass(): Unit = js(
    """{
        var setTimeout = window.setTimeout;
        window.setTimeout = function (callback) { callback(); };
        window.dispatchEvent(new Event('focus'));
        window.setTimeout = setTimeout;
    }"""
)

private fun answerWithOneFile(): Unit = js(
    """{
        var input = document.querySelector('input[type=file]');
        if (!input) return;
        var transfer = new DataTransfer();
        transfer.items.add(new File(['{title: Song}'], 'song.cho'));
        input.files = transfer.files;
        input.dispatchEvent(new Event('change'));
    }"""
)

private fun dismissDialog(): Unit = js("{ document.querySelector('input[type=file]').dispatchEvent(new Event('cancel')); }")

private fun fileInputCount(): Int = js("document.querySelectorAll('input[type=file]').length")
