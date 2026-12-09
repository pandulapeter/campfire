/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.dropbox

import com.pandulapeter.campfire.data.model.hashing.Sha256
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The expected values were computed with Python's `hashlib`, following Dropbox's published content hash description, and at
 * a block's edge also by the description written out in the test.
 */
class DropboxContentHashTest {

    @Test
    fun `computes the Dropbox content hash of a small file`() = assertEquals(
        expected = "4f8b42c22dd3729b519ba6f68d2da7cc5b2d606d05daed5ad5128cc03e6c6358",
        actual = dropboxContentHash("abc".encodeToByteArray()),
    )

    /** No blocks at all, so the hash is that of an empty list of block hashes. */
    @Test
    fun `computes the Dropbox content hash of an empty file`() = assertEquals(
        expected = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        actual = dropboxContentHash(ByteArray(0)),
    )

    @Test
    fun `computes the Dropbox content hash of a file spanning several blocks`() = assertEquals(
        expected = "5f858b62ccd88447586305aec6fd53c96747cfebf527cbba129a6dfed47d9624",
        actual = dropboxContentHash(ByteArray(4 * 1024 * 1024 + 1) { 'a'.code.toByte() }),
    )

    /** One whole block and nothing after it: no second, empty block is hashed. */
    @Test
    fun `computes the Dropbox content hash of a file of exactly one block`() {
        val bytes = patterned(BLOCK)
        assertEquals(expected = "c3e676634f2ffa44c48012c2fd13cd98765cb5b9ccc35f3ff7363f3352d74c9f", actual = dropboxContentHash(bytes))
        assertEquals(expected = blockwise(bytes), actual = dropboxContentHash(bytes))
    }

    @Test
    fun `computes the Dropbox content hash of a file one byte past a block`() {
        val bytes = patterned(BLOCK + 1)
        assertEquals(expected = "b72986f16bd52c8d15f1eb0bb8433433ded7680313e86e903d8ea86b576a084f", actual = dropboxContentHash(bytes))
        assertEquals(expected = blockwise(bytes), actual = dropboxContentHash(bytes))
    }

    /** Bytes that differ from block to block, so that a block hashed twice or out of place changes the result. */
    private fun patterned(size: Int) = ByteArray(size) { ((it * 31 + 7) % 251).toByte() }

    /** The documented algorithm, written out apart from the code under test: SHA-256 of each block's SHA-256, concatenated. */
    private fun blockwise(bytes: ByteArray) = (bytes.indices step BLOCK)
        .map { start -> Sha256.hash(bytes.copyOfRange(start, minOf(start + BLOCK, bytes.size))) }
        .fold(ByteArray(0)) { all, hash -> all + hash }
        .let { Sha256.hashToHex(it) }

    private companion object {
        const val BLOCK = 4 * 1024 * 1024
    }
}
