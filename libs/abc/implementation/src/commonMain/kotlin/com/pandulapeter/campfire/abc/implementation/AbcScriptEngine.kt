/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.abc.implementation

/**
 * The JavaScript engine abc2svg runs in, one per platform: QuickJS on Android and the desktop, JavaScriptCore on iOS,
 * the browser's own on the web. It is started once, with `campfire-abc-host.js` and then `abc2svg-1.js` evaluated in
 * it, and kept for every later call.
 */
internal interface AbcScriptEngine {

    /**
     * Runs the host's `campfireRender()` over [source] (the ABC text with the header lines [AbcRendererImpl] puts in
     * front of it) and returns what it returned. May throw, when the engine cannot start or the script fails; the
     * renderer turns that into a failed rendering. A render still running after [TIME_LIMIT_MILLIS] throws
     * [AbcScriptTimeout], and the engine renders the next source as if it had never started that one.
     */
    suspend fun render(source: String): String

    companion object {
        /**
         * How long a render may run before it is given up: abc2svg never finishes some tunes (a spacer wider than the
         * line, behind a grace note, loops in its line breaking), and what does is a matter of the page's width, the
         * tune's scale, and its key, which nothing short of running it can tell. Above the ~2 s the slowest realistic tune
         * within [AbcRendererImpl]'s caps takes on the desktop, Android and iOS's interpreter being a few times slower.
         */
        const val TIME_LIMIT_MILLIS = 10_000L
    }
}

/** A render given up after [AbcScriptEngine.TIME_LIMIT_MILLIS], which the rendering reports as its failure. */
internal class AbcScriptTimeout : Exception("abc2svg did not finish this tune within ${AbcScriptEngine.TIME_LIMIT_MILLIS / 1000} s")

/** The engine of the platform, not yet started: nothing is loaded before the first tune is rendered. */
internal expect fun createAbcScriptEngine(): AbcScriptEngine
