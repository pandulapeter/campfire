/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.song

import com.pandulapeter.campfire.data.model.hashing.Sha256

/** What tells one version of a song's text from another, line breaks aside, which the editor never shows. */
fun songTextHash(text: String) = Sha256.hashToHex(text.replace("\r\n", "\n").encodeToByteArray())
