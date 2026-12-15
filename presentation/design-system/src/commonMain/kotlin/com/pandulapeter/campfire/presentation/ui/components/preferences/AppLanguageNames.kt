/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.preferences

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_language_czech
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_language_dutch
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_language_english
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_language_french
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_language_german
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_language_greek
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_language_hebrew
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_language_hungarian
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_language_italian
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_language_persian
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_language_polish
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_language_portuguese
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_language_romanian
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_language_slovak
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_language_spanish
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_language_system_default
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_language_ukrainian

/** What [language] is called in the language the app is set to. */
@Composable
fun appLanguageName(language: AppLanguage) = stringResource(language.nameResource)

/** The string [appLanguageName] reads, which [LanguageChoice] also reads out of the language's own table. */
internal val AppLanguage.nameResource
    get() = when (this) {
        AppLanguage.SYSTEM_DEFAULT -> Res.string.settings_user_interface_language_system_default
        AppLanguage.ENGLISH -> Res.string.settings_user_interface_language_english
        AppLanguage.HUNGARIAN -> Res.string.settings_user_interface_language_hungarian
        AppLanguage.ROMANIAN -> Res.string.settings_user_interface_language_romanian
        AppLanguage.GERMAN -> Res.string.settings_user_interface_language_german
        AppLanguage.SPANISH -> Res.string.settings_user_interface_language_spanish
        AppLanguage.FRENCH -> Res.string.settings_user_interface_language_french
        AppLanguage.ITALIAN -> Res.string.settings_user_interface_language_italian
        AppLanguage.HEBREW -> Res.string.settings_user_interface_language_hebrew
        AppLanguage.PORTUGUESE -> Res.string.settings_user_interface_language_portuguese
        AppLanguage.POLISH -> Res.string.settings_user_interface_language_polish
        AppLanguage.CZECH -> Res.string.settings_user_interface_language_czech
        AppLanguage.SLOVAK -> Res.string.settings_user_interface_language_slovak
        AppLanguage.UKRAINIAN -> Res.string.settings_user_interface_language_ukrainian
        AppLanguage.DUTCH -> Res.string.settings_user_interface_language_dutch
        AppLanguage.GREEK -> Res.string.settings_user_interface_language_greek
        AppLanguage.PERSIAN -> Res.string.settings_user_interface_language_persian
    }
