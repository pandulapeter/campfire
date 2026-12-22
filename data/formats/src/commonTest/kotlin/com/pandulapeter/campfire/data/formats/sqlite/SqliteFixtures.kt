/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.sqlite

import com.pandulapeter.campfire.data.formats.zip.ByteArrayZipSource
import com.pandulapeter.campfire.data.formats.zip.ZipReader
import kotlin.io.encoding.Base64

/**
 * Databases the sqlite3 command line (3.54) wrote, on pages of 512 bytes so that few rows make a deep tree, packed into
 * one zip archive in Base64:
 *
 * - `utf-8.sqlite3`, `utf-16le.sqlite3`, and `utf-16be.sqlite3`: a table `Note` of 701 rows (11 in the UTF-16 ones),
 *   `note-7` with a body of 5,010 characters, whose column `extra` was added by `ALTER TABLE` before the last row, and
 *   small tables whose `id` is the row's number (`Numbered`, `NumberedApart`) or that have none (`Unnumbered`).
 * - `wal.sqlite3` and `wal.sqlite3-wal`: a table `Note` of 2 rows in the file, one changed by the log's first
 *   transaction and 30 added by its second.
 */
internal object SqliteFixtures {

    suspend fun file(name: String): ByteArray = ZipReader.read(ByteArrayZipSource(Base64.decode(ARCHIVE))).entries.single { it.name == name }.bytes

    private const val ARCHIVE =
        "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"
}
