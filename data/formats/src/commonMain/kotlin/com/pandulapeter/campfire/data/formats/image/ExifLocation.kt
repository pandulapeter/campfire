/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.image

/**
 * The GPS directory of EXIF data, which the first directory points at. It is emptied where it stands, its values with it,
 * and the pointer left: an empty directory is read as no place, and taking the pointer out would mean moving its neighbours.
 */
internal object ExifLocation {

    private const val GPS_TAG = 0x8825
    private const val ENTRY_SIZE = 12

    /** More entries than a GPS directory has tags (32) are not one, and would let a hostile file ask for endless clearing. */
    private const val MAX_GPS_ENTRIES = 64

    /** The bytes of one value of each EXIF type, by the type's number. */
    private val TYPE_SIZES = intArrayOf(0, 1, 1, 2, 4, 8, 1, 1, 2, 4, 8, 4, 8)

    /** Empties the GPS directory of the EXIF data between [start] and [end], with or without its `Exif` prefix. Whether there was one. */
    fun cut(patch: BytePatch, start: Int, end: Int): Boolean {
        val source = patch.source
        val tiff = if (source.startsWith("Exif", offset = start)) start + 6 else start
        val length = end - tiff
        val isLittleEndian = source.startsWith("II", offset = tiff)
        if (length < 8 || (!isLittleEndian && !source.startsWith("MM", offset = tiff))) return false
        fun u16(at: Int) = if (isLittleEndian) source.u16le(tiff + at) else source.u16be(tiff + at)
        fun u32(at: Int) = if (isLittleEndian) source.u32le(tiff + at) else source.u32be(tiff + at)

        /** Where the entries of the directory at [offset] end, or -1 where there is no whole directory. */
        fun endOfDirectory(offset: Long): Int {
            if (offset < 8 || offset + 2 > length) return -1
            val directoryEnd = offset.toInt() + 2 + u16(offset.toInt()) * ENTRY_SIZE
            return if (directoryEnd <= length) directoryEnd else -1
        }

        if (u16(2) != 42) return false
        val main = u32(4)
        val mainEnd = endOfDirectory(main)
        if (mainEnd < 0) return false
        val pointer = (main.toInt() + 2 until mainEnd step ENTRY_SIZE).firstOrNull { u16(it) == GPS_TAG } ?: return false
        val gps = u32(pointer + 8)
        val gpsEnd = endOfDirectory(gps)

        // The main directory holds the orientation, which nothing a damaged file claims to be its place may overwrite.
        fun clear(from: Long, until: Long): Boolean {
            if (from < 8 || until > length || from >= until || (from < mainEnd && until > main)) return false
            patch.fill(tiff + from.toInt(), tiff + until.toInt(), 0)
            return true
        }

        if (gpsEnd < 0 || u16(gps.toInt()) !in 1..MAX_GPS_ENTRIES) return false
        for (entry in gps.toInt() + 2 until gpsEnd step ENTRY_SIZE) {
            val size = (TYPE_SIZES.getOrNull(u16(entry + 2)) ?: 0) * u32(entry + 4)
            // A value of up to four bytes stands in its entry.
            if (size > 4) u32(entry + 8).let { value -> clear(value, value + size) }
        }
        return clear(gps, gpsEnd.toLong())
    }
}
