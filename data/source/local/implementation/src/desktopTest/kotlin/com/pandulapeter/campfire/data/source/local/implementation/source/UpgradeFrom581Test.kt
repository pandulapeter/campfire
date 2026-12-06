/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.source

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.preferences.SongOpens
import com.pandulapeter.campfire.data.model.preferences.UpdateCheck
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.source.local.implementation.mapper.toModel
import com.pandulapeter.campfire.data.source.local.implementation.model.UserPreferencesDocument
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.JvmFileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * Loads the `preferences.json` Campfire 5.8.1 wrote (`resources/upgrade-5.8.1`, with Pages from links switched off),
 * which predates the update check: its switch starts on, with no day checked and no version dismissed.
 */
class UpgradeFrom581Test {

    private val root: File = Files.createTempDirectory("campfire-upgrade").toFile().also { root ->
        File(requireNotNull(javaClass.getResource("/upgrade-5.8.1")).toURI()).copyRecursively(root)
    }
    private val fileStorage = JvmFileStorage(root)

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun `a 5_8_1 user has the update check on and keeps every preference they set`() = runBlocking {
        val preferences = UserPreferencesLocalSourceImpl(fileStorage, Logger.Standard).loadUserPreferences()

        assertEquals(
            UserPreferencesDocument().toModel().copy(
                fontScale = 1.2f,
                themeColor = UserPreferences.ThemeColor.TEAL,
                isPageLinkLoadingEnabled = false,
                seenWhatsNewVersions = setOf("5.8.0", "5.8.1"),
                songOpens = SongOpens(count = 4, dayCount = 2, lastEpochDay = 20420),
                isUpdateCheckEnabled = true,
                updateCheck = UpdateCheck(),
            ),
            preferences,
        )
        assertFalse(fileStorage.exists(StorageDirectory.PREFERENCES, "preferences.json.bad"))
    }
}
