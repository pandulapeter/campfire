/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.api

import com.pandulapeter.campfire.data.model.preferences.UserPreferences

interface UserPreferencesLocalSource {

    /**
     * Never null: a document that has not been written yet means the defaults, which are defined in one place, next to
     * the document itself, so that a new install and a document written by an older version can never disagree about
     * them. A document that is there and does not decode gives up the fields that are wrong and keeps the rest.
     *
     * The preferences are the first thing Campfire writes about itself, so a missing document is what an installation
     * that has never been used looks like. Its defaults alone owe the onboarding
     * ([UserPreferences.isOnboardingPending]), and whatever is saved carries that along until the first run settles it.
     *
     * Throws [LibraryStorageException] for a document that is there and could not be read: that is not an answer, and
     * defaults handed out in its place would be written over the document by the next save.
     */
    suspend fun loadUserPreferences(): UserPreferences

    suspend fun saveUserPreferences(userPreferences: UserPreferences)
}
