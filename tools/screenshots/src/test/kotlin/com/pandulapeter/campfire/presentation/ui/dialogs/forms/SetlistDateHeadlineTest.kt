/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.forms

import androidx.compose.foundation.layout.width
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.platform.calendarLocale
import com.pandulapeter.campfire.screenshots.APP_LANGUAGES
import com.pandulapeter.campfire.screenshots.isWhole
import com.pandulapeter.campfire.screenshots.textLayout
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalMaterial3Api::class, ExperimentalTestApi::class)
internal class SetlistDateHeadlineTest {

    @Test
    fun `the day picked keeps its year on a small phone at twice the text size in every language`() {
        val formatter = DatePickerDefaults.dateFormatter()
        val millis = LocalDate(2026, 12, 20).atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()
        val cut = APP_LANGUAGES.mapNotNull { formatter.formatDate(millis, calendarLocale(it.id), forContentDescription = false) }.filterNot { day ->
            var isWhole = false
            runComposeUiTest {
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2f)) {
                        ProvideTextStyle(MaterialTheme.typography.headlineLarge) {
                            SetlistDateHeadline(modifier = Modifier.width(360.dp), text = day, description = "Day")
                        }
                    }
                }
                isWhole = onNodeWithText(day).fetchSemanticsNode().textLayout.isWhole
            }
            isWhole
        }
        assertEquals(emptyList(), cut)
    }
}
