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

package com.pandulapeter.campfire.metronome.implementation

/**
 * Runs [block] with the fields of the page-wide `window.__campfireMetronome` a test sets put back afterwards: Karma runs
 * every test class of the module in one page, and an `OfflineAudioContext` left there would be the context the next
 * test's output opens, its clock frozen.
 */
internal suspend fun <T> withMetronomeFieldsRestored(block: suspend () -> T): T {
    installAudio()
    val saved = saveMetronomeFields()
    try {
        return block()
    } finally {
        restoreMetronomeFields(saved)
    }
}

private fun saveMetronomeFields(): JsAny = js(
    """{
        var metronome = window.__campfireMetronome;
        return { context: metronome.context, master: metronome.master, timer: metronome.timer, backing: metronome.backing, buffers: metronome.buffers };
    }"""
)

private fun restoreMetronomeFields(saved: JsAny): Unit = js(
    """{
        var metronome = window.__campfireMetronome;
        metronome.context = saved.context;
        metronome.master = saved.master;
        metronome.timer = saved.timer;
        metronome.backing = saved.backing;
        metronome.buffers = saved.buffers;
    }"""
)
