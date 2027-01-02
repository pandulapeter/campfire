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

import com.pandulapeter.campfire.data.model.library.SyncCollection

/**
 * The one look the engine takes inside a document of a collection that references content files
 * ([SyncCollection.Role.CONTENT_FILE]): which of those of [target] it names. A content file a document here names is never
 * deleted on either side, so an answer that misses a name loses that file on every device. The engine is given one per
 * referencing collection; a collection without one names nothing.
 *
 * @param target The one content collection the documents name files of. A file of the same name in another one is another file.
 */
internal class SyncReferences(val target: SyncCollection, private val namedBy: (document: ByteArray) -> Set<String>) {

    /**
     * The names of the content files of [target] the [document] references, read as generously as the app's own pruning reads
     * them, so that sync never deletes a file the app keeps.
     */
    fun of(document: ByteArray) = namedBy(document)
}
