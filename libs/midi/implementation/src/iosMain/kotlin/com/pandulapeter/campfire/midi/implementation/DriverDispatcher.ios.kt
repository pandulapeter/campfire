/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.midi.implementation

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import platform.Foundation.NSThread
import kotlin.coroutines.CoroutineContext

/** A thread for each call, ending as it returns: Kotlin/Native has no pool that grows, and one of a fixed size could be hung whole. */
internal actual fun createDriverDispatcher(): CoroutineDispatcher = object : CoroutineDispatcher() {

    override fun dispatch(context: CoroutineContext, block: Runnable) = NSThread { block.run() }.start()
}
