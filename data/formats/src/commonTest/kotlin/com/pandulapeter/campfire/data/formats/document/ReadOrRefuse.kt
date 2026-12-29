/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.document

import com.pandulapeter.campfire.data.formats.zip.ZipException
import com.pandulapeter.campfire.data.model.importing.ProtectedDocumentException
import kotlinx.coroutines.CancellationException
import kotlin.test.fail

/**
 * Whether [read] read its document, false where it refused it as the readers do, from a check of their own: an
 * [IllegalArgumentException], an [IllegalStateException], a [ZipException], or a [ProtectedDocumentException]. Anything else is a failure, though the import would catch it on the
 * JVM: a cast, a null, a division, or an index the code did not expect is a trap that ends the app on the web, and an
 * [Error] (a stack overflow, running out of memory) ends it on Android.
 */
internal suspend fun readOrRefuse(message: String, read: suspend () -> Unit): Boolean = try {
    read()
    true
} catch (refusal: Throwable) {
    // A cancellation is an IllegalStateException on the JVM, and no reader cancels itself.
    val isRefusal = (refusal is IllegalArgumentException || refusal is IllegalStateException || refusal is ZipException || refusal is ProtectedDocumentException) &&
        refusal !is CancellationException
    if (!isRefusal) fail("$message failed with $refusal", refusal)
    false
}
