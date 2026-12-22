/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.musicxml

/** Text of the score as ABC holds it, where a `%` starts a comment and a backslash an escape. */
internal object AbcText {

    fun field(text: String) = text.replace("\\", "\\\\").replace("%", "\\%")

    fun quoted(text: String) = field(text.replace('"', '”'))
}
