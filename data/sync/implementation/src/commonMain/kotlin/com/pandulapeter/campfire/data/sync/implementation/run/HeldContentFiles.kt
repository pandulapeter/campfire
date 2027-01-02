/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.run

/** Runs the block with the files of one content collection the app holds, while none of them or of the documents naming them is written. */
internal typealias ContentWritesGate = suspend (suspend (held: HeldContentFiles) -> Unit) -> Unit

/**
 * The files of one content collection the app keeps although no document of the library names them.
 *
 * @param named What an unsaved document names (in Campfire, the editor's open text): treated as a document's, so such a
 *   file is wanted in the folder too.
 * @param restorable What a document deleted here names that can still be restored: only never deleted by sync, since
 *   the deletion stands for the folder and the app moves the file out of the library itself. Null where the app cannot
 *   say, and any file may be one of them.
 */
internal class HeldContentFiles(
    val named: Set<String> = emptySet(),
    val restorable: Set<String>? = emptySet(),
)
