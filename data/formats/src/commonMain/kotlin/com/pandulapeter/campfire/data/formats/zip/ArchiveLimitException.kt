/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.zip

/**
 * Thrown by [ZipReader.open] for an archive that is sound but holds more than its caller allows: more entries, or a
 * larger central directory. It is a [ZipException], so a caller that knows only damaged archives refuses it as one; the
 * import reports it as too large rather than as an archive that could not be opened.
 */
class ArchiveLimitException internal constructor(message: String) : ZipException(message)
