/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.model

import com.pandulapeter.campfire.testing.HardName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The preferences are the one document the app overwrites as a whole, so whatever is not read from it is lost by the
 * next save: one value of the wrong shape has to cost that value and nothing else.
 */
internal class UserPreferencesDocumentFormatTest {

    @Test
    fun `reads what it wrote`() {
        val document = UserPreferencesDocument(
            isPerformanceModeEnabled = true,
            shouldShowArchivedSetlists = true,
            isLyricsOnlyModeEnabled = true,
            areSongsEnabled = false,
            areSetlistsEnabled = false,
            isMetronomeEnabled = false,
            fontScale = 1.25f,
            sortingMode = "by_title",
            setlistSortingMode = "by_title",
            uiMode = "dark",
            themeColor = "forest",
            isAppIconThemed = false,
            areTooltipsEnabled = false,
            isCoverArtEnabled = false,
            isSongDetailsLookupEnabled = false,
            isPictureLinkDownloadEnabled = false,
            isPageLinkLoadingEnabled = false,
            isAttachmentsEnabled = false,
            shouldNumberSections = false,
            language = "hu",
            accidentals = "flats",
            notation = "german",
            transpositions = mapOf("a.cho" to 2, "b.cho" to -3),
            foldedSections = mapOf("a.cho" to listOf("chorus#1", "intro#1/tab#1")),
            tagMatchMode = "all",
            languageMatchMode = "all",
            tagSortingMode = "alphabetical",
            languageSortingMode = "alphabetical",
            seenWhatsNewVersions = setOf("4.5.1", "4.6.0"),
            tunings = mapOf("guitar" to "guitar_drop_d", "ukulele" to "ukulele_baritone"),
        )

        val decoded = UserPreferencesDocumentFormat.decode(UserPreferencesDocumentFormat.encode(document))

        assertEquals(document, decoded.document)
        assertTrue(decoded.isIntact)
    }

    @Test
    fun `reads what it wrote of songs and labels of any name`() {
        val names = HardName.entries.map { it.text }
        val document = UserPreferencesDocument(
            transpositions = names.associateWith { 2 },
            foldedSections = names.associateWith { listOf("$it#1") },
            tunings = names.associateWith { it },
        )

        val decoded = UserPreferencesDocumentFormat.decode(UserPreferencesDocumentFormat.encode(document))

        assertEquals(document, decoded.document)
        assertTrue(decoded.isIntact)
    }

    @Test
    fun `reads a document with missing and unknown fields`() {
        val decoded = UserPreferencesDocumentFormat.decode("""{"fontScale": 1.5, "somethingNew": [1, 2]}""")

        assertEquals(UserPreferencesDocument(fontScale = 1.5f), decoded.document)
        assertTrue(decoded.isIntact)
    }

    @Test
    fun `treats a null as a missing field`() {
        val decoded = UserPreferencesDocumentFormat.decode("""{"fontScale": null, "transpositions": null, "uiMode": "dark"}""")

        assertEquals(UserPreferencesDocument(uiMode = "dark"), decoded.document)
        assertTrue(decoded.isIntact)
    }

    @Test
    fun `gives up only the field of the wrong shape`() {
        val decoded = UserPreferencesDocumentFormat.decode(
            """{"fontScale": "big", "isLyricsOnlyModeEnabled": true, "language": "hu", "transpositions": {"a.cho": 2}}""",
        )

        assertEquals(
            expected = UserPreferencesDocument(isLyricsOnlyModeEnabled = true, language = "hu", transpositions = mapOf("a.cho" to 2)),
            actual = decoded.document,
        )
        assertFalse(decoded.isIntact)
    }

    @Test
    fun `gives up only the transposition that is not a number`() {
        val decoded = UserPreferencesDocumentFormat.decode(
            """{"transpositions": {"a.cho": 2, "b.cho": "2x", "c.cho": -3, "d.cho": 1.5, "e.cho": [1]}}""",
        )

        assertEquals(mapOf("a.cho" to 2, "c.cho" to -3), decoded.document.transpositions)
        assertFalse(decoded.isIntact)
    }

    @Test
    fun `gives up only the folded sections that are not text`() {
        val decoded = UserPreferencesDocumentFormat.decode(
            """{"foldedSections": {"a.cho": ["chorus#1", 2, "verse#1"], "b.cho": "chorus#1", "c.cho": ["bridge#1"]}}""",
        )

        assertEquals(mapOf("a.cho" to listOf("chorus#1", "verse#1"), "c.cho" to listOf("bridge#1")), decoded.document.foldedSections)
        assertFalse(decoded.isIntact)
    }

    @Test
    fun `gives up only the tag colors that are not text`() {
        val decoded = UserPreferencesDocumentFormat.decode("""{"tagColors": {"christmas": "red", "folk": 3, "rock": "blue"}}""")

        assertEquals(mapOf("christmas" to "red", "rock" to "blue"), decoded.document.tagColors)
        assertFalse(decoded.isIntact)
    }

    @Test
    fun `gives up only the tunings that are not text`() {
        val decoded = UserPreferencesDocumentFormat.decode("""{"tunings": {"guitar": "guitar_drop_d", "ukulele": 3}}""")

        assertEquals(mapOf("guitar" to "guitar_drop_d"), decoded.document.tunings)
        assertFalse(decoded.isIntact)
    }

    @Test
    fun `gives up only the legacy chord tunings that are not text`() {
        val decoded = UserPreferencesDocumentFormat.decode("""{"chordTunings": {"guitar": "guitar_drop_d", "ukulele": 3}}""")

        assertEquals(mapOf("guitar" to "guitar_drop_d"), decoded.document.chordTunings)
        assertFalse(decoded.isIntact)
    }

    @Test
    fun `gives up transpositions that are not an object`() {
        val decoded = UserPreferencesDocumentFormat.decode("""{"transpositions": [1, 2], "themeColor": "forest"}""")

        assertEquals(UserPreferencesDocument(themeColor = "forest"), decoded.document)
        assertFalse(decoded.isIntact)
    }

    @Test
    fun `reads text that is not an object as the defaults`() {
        listOf("", "   ", """{"fontScale": 1.""", "[1, 2]", "hello").forEach { text ->
            val decoded = UserPreferencesDocumentFormat.decode(text)

            assertEquals(UserPreferencesDocument(), decoded.document, text)
            assertFalse(decoded.isIntact, text)
        }
    }
}
