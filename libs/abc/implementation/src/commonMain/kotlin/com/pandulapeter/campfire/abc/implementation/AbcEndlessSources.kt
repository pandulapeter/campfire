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

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * [engine], refusing at once a source it has given up on twice (once may be a slow device still starting the engine, whose
 * load is inside the first render's limit): the same text would only cost the time limit again, every time its
 * song is shown, and on iOS a thread that never stops (`createAbcScriptEngine`). The source is the tune with the
 * renderer's header, so a tune given up at one page width is still tried at another, which may well finish. Only the
 * last [REMEMBERED] give-ups are kept, a tune being up to `MAX_TUNE_LENGTH` characters.
 */
internal class AbcEndlessSources(private val engine: AbcScriptEngine) : AbcScriptEngine {

    private val givenUp = ArrayDeque<String>()
    private val mutex = Mutex()

    override suspend fun render(source: String): String {
        if (mutex.withLock { givenUp.count { it == source } >= 2 }) throw AbcScriptTimeout()
        return try {
            engine.render(source)
        } catch (timeout: AbcScriptTimeout) {
            mutex.withLock {
                givenUp.addLast(source)
                if (givenUp.size > REMEMBERED) givenUp.removeFirst()
            }
            throw timeout
        }
    }

    private companion object {
        const val REMEMBERED = 16
    }
}
