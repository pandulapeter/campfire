/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.preferences

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing
import com.pandulapeter.campfire.presentation.resources.chords
import com.pandulapeter.campfire.presentation.resources.metronome
import com.pandulapeter.campfire.presentation.resources.preferences_page_audience
import com.pandulapeter.campfire.presentation.resources.settings_general
import com.pandulapeter.campfire.presentation.resources.preferences_page_song
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.ShrinkToFit
import com.pandulapeter.campfire.presentation.ui.components.controls.connectedButtonShapes
import com.pandulapeter.campfire.presentation.ui.components.list.LIST_ITEM_KEYLINE
import com.pandulapeter.campfire.presentation.ui.dialogs.PreferencesPage

/**
 * The Preferences' pages as a connected button group, the way the tools behind the Tools item are switched: it reads as
 * switching what is shown under it, where a row of tabs under Settings' own nested tabs in tabs, and a row of chips
 * looked like one more setting. As in the tools' group each button carries an icon, and only the picked one also shows
 * its name, widening as it does, since six names side by side would cut "Metronome" short on a 360dp phone; the others
 * are named for accessibility services and by a tooltip.
 *
 * A page whose feature is switched off with the sheet open (the toolbar's Metronome, on the Song page) stays composed
 * while its presence animates to nothing, narrowing and fading with the gap before it, rather than vanishing in one frame
 * and snapping the others wider; one switched back on widens the same way. The connected shapes follow the buttons
 * drawn, a leaving one included, so the group's ends morph once it is gone.
 *
 * @param isKeyboard Whether the Chords page's icon is the keyboard's, as the Chords tab's is.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PreferencesPageButtons(
    modifier: Modifier = Modifier,
    pages: List<PreferencesPage>,
    selectedPage: PreferencesPage,
    isKeyboard: Boolean,
    onPageSelected: (PreferencesPage) -> Unit,
) {
    val presences = PreferencesPage.entries.associateWith { page ->
        animateFloatAsState(
            targetValue = if (page in pages) 1f else 0f,
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        )
    }
    val shownPages = PreferencesPage.entries.filter { presences.getValue(it).value > 0f }
    // Of the presences rather than of the pages, so that the buttons close up as the sixth widens in.
    val crowding = (presences.values.map { it.value }.sum() - MOST_ROOMY_PAGES).coerceIn(0f, 1f)
    val contentPadding = PaddingValues(
        horizontal = lerp(BUTTON_PADDING, CROWDED_BUTTON_PADDING, crowding),
        vertical = ButtonDefaults.ContentPadding.calculateTopPadding(),
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = LIST_ITEM_KEYLINE, vertical = 8.dp)
            .selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        shownPages.forEachIndexed { index, page ->
            val presence = presences.getValue(page).value
            val isSelected = page == selectedPage
            val selection by animateFloatAsState(
                targetValue = if (isSelected) 1f else 0f,
                animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            )
            PreferencesPageButton(
                modifier = Modifier
                    .weight(lerp(1f, lerp(SELECTED_BUTTON_WEIGHT, CROWDED_SELECTED_BUTTON_WEIGHT, crowding), selection) * presence)
                    .padding(start = if (index == 0) 0.dp else ButtonGroupDefaults.ConnectedSpaceBetween * presence)
                    .graphicsLayer { alpha = presence }
                    .clipToBounds(),
                page = page,
                isSelected = isSelected,
                isKeyboard = isKeyboard,
                shapes = connectedButtonShapes(index = index, count = shownPages.size, isSelected = isSelected),
                contentPadding = contentPadding,
                onPageSelected = onPageSelected,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PreferencesPageButton(
    modifier: Modifier,
    page: PreferencesPage,
    isSelected: Boolean,
    isKeyboard: Boolean,
    shapes: ToggleButtonShapes,
    contentPadding: PaddingValues,
    onPageSelected: (PreferencesPage) -> Unit,
) {
    val label = page.label()
    // The tooltip's anchor stands between the row and the button, so it takes the weight and the button fills it.
    CampfireTooltip(modifier = modifier, label = label.takeUnless { isSelected }) {
        ToggleButton(
            modifier = Modifier
                .fillMaxWidth()
                // One choice of several, as Material's single-select group reads, not a checkbox each.
                .semantics {
                    role = Role.RadioButton
                    if (!isSelected) contentDescription = label
                },
            checked = isSelected,
            onCheckedChange = { onPageSelected(page) },
            shapes = shapes,
            contentPadding = contentPadding,
        ) {
            PreferencesPageIcon(page = page, isKeyboard = isKeyboard)
            AnimatedVisibility(
                visible = isSelected,
                enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                    expandHorizontally(MaterialTheme.motionScheme.defaultSpatialSpec()),
                exit = fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                    shrinkHorizontally(MaterialTheme.motionScheme.defaultSpatialSpec()),
            ) {
                Text(
                    modifier = Modifier.padding(start = ToggleButtonDefaults.IconSpacing),
                    text = label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    // "Accompagnement" outgrows the picked button of a 360dp phone at full size, however wide it is.
                    autoSize = ShrinkToFit(minFontSize = 11.sp, maxFontSize = LocalTextStyle.current.fontSize),
                )
            }
        }
    }
}

@Composable
private fun PreferencesPage.label() = stringResource(
    when (this) {
        PreferencesPage.GENERAL -> Res.string.settings_general
        PreferencesPage.SONG -> Res.string.preferences_page_song
        PreferencesPage.CHORDS -> Res.string.chords
        PreferencesPage.METRONOME -> Res.string.metronome
        PreferencesPage.BACKING -> Res.string.backing
        PreferencesPage.AUDIENCE -> Res.string.preferences_page_audience
    },
)

/** How much wider than each of the others the picked button is: at 360dp as wide as leaves the others their icon and padding. */
private const val SELECTED_BUTTON_WEIGHT = 3.6f

/** The same with a page more than [MOST_ROOMY_PAGES], whose picked button would otherwise lose its name's room to it. */
private const val CROWDED_SELECTED_BUTTON_WEIGHT = 4.3f

/** How many pages a 360dp phone has the ordinary buttons' room for. */
private const val MOST_ROOMY_PAGES = 5

/** Material's 16dp at each side of a small button's content left the picked one's name too little room. */
private val BUTTON_PADDING = 11.dp

/** As little as leaves six buttons' icons the size five have theirs at. */
private val CROWDED_BUTTON_PADDING = 7.dp
