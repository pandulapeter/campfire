/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state

import com.pandulapeter.campfire.data.model.library.NewerVersionFiles
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Tells the user of the library's files that only a later version of the app knows all of: once as each is found in a run of
 * the app, those found together in one message, and so again at the next launch until the app is updated.
 */
class NewerVersionNotice(
    scope: CoroutineScope,
    newerVersionFiles: Flow<NewerVersionFiles>,
    messageSink: MessageSink,
) {

    val files: StateFlow<NewerVersionFiles> = newerVersionFiles.stateIn(scope, SharingStarted.Eagerly, NewerVersionFiles())

    init {
        scope.launch {
            val told = mutableSetOf<String>()
            files.collect { files ->
                if (told.addAll(files.all)) {
                    println("Newer version needed: ${files.unreadableSetlists.size} setlists not read, ${files.partlyRead.size} files read in part")
                    messageSink.sendMessageOnce(Message.NewerVersionNeeded)
                }
            }
        }
    }
}
