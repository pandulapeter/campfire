/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.audience

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.audience_blackout
import com.pandulapeter.campfire.presentation.resources.audience_bring_to_front
import com.pandulapeter.campfire.presentation.resources.audience_lyrics
import com.pandulapeter.campfire.presentation.resources.audience_lyrics_and_chords
import com.pandulapeter.campfire.presentation.resources.audience_screen
import com.pandulapeter.campfire.presentation.resources.audience_screen_new_window
import com.pandulapeter.campfire.presentation.resources.audience_screen_unnamed
import com.pandulapeter.campfire.presentation.resources.audience_stop
import com.pandulapeter.campfire.presentation.resources.audience_view_lines
import com.pandulapeter.campfire.presentation.resources.audience_view_page
import com.pandulapeter.campfire.presentation.resources.audience_view_section
import com.pandulapeter.campfire.presentation.resources.ic_audience_screen
import com.pandulapeter.campfire.presentation.resources.ic_check
import com.pandulapeter.campfire.presentation.resources.ic_clear
import com.pandulapeter.campfire.presentation.resources.ic_tune
import com.pandulapeter.campfire.presentation.resources.ic_visibility_off
import com.pandulapeter.campfire.presentation.resources.settings_preferences
import com.pandulapeter.campfire.presentation.ui.audience.AudienceController
import com.pandulapeter.campfire.presentation.ui.audience.AudienceMode
import com.pandulapeter.campfire.presentation.ui.audience.AudienceTarget
import com.pandulapeter.campfire.presentation.ui.audience.AudienceView
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.menu.CampfireMenuItem
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.menuShortcutHint
import com.pandulapeter.campfire.presentation.ui.platform.isDesktopPlatform
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.ControlPillFrame
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.DockControlPill
import org.jetbrains.compose.resources.painterResource

/**
 * What the audience sees now, in the app bar for as long as there is an audience screen, and the menu that changes it:
 * the words, or the words and the chords, how much of the song at a time, nothing, or the end of it, with the way to its
 * window and to its Preferences. A screen the performer has their back to is only safe to forget about if theirs says what is on it, so it is never left to the menu, however narrow the bar ([isCompact], its
 * icon alone), and a blackout looks unlike either mode.
 */
@Composable
internal fun AppBarAudiencePill(
    controller: AudienceController,
    isCompact: Boolean,
    onPreferencesClicked: () -> Unit,
) {
    val target by controller.target.collectAsStateWithLifecycle()
    AnimatedVisibility(
        visible = target != null,
        enter = fadeIn() + expandHorizontally(),
        exit = fadeOut() + shrinkHorizontally(),
    ) {
        // Named to the end as the pill leaves with its target gone.
        val shownTarget = remember { mutableStateOf(target) }.apply { if (target != null) value = target }.value
        val mode by controller.mode.collectAsStateWithLifecycle()
        val view by controller.view.collectAsStateWithLifecycle()
        val isBlackedOut by controller.isBlackedOut.collectAsStateWithLifecycle()
        OverflowMenu(
            modifier = Modifier.padding(start = 4.dp),
            button = { open -> Pill(target = shownTarget, mode = mode, isBlackedOut = isBlackedOut, isCompact = isCompact, onClick = open) },
            content = { select ->
                AudienceMode.entries.forEach { entry ->
                    CampfireMenuItem(
                        text = { Text(text = entry.title()) },
                        leadingIcon = { MenuIcon(isChosen = entry == mode && !isBlackedOut) },
                        onClick = { select { controller.setMode(entry) } },
                    )
                }
                MenuDivider()
                AudienceView.entries.forEach { entry ->
                    CampfireMenuItem(
                        text = { Text(text = entry.title()) },
                        leadingIcon = { MenuIcon(isChosen = entry == view && !isBlackedOut) },
                        onClick = { select { controller.setView(entry) } },
                    )
                }
                MenuDivider()
                CampfireMenuItem(
                    text = { Text(text = stringResource(Res.string.audience_blackout)) },
                    leadingIcon = { MenuIcon(isChosen = isBlackedOut) },
                    trailingIcon = menuShortcutHint(KeyShortcut.BLACKOUT),
                    onClick = { select { controller.toggleBlackout() } },
                )
                // Only a window of the desktop's own can be behind another.
                if (isDesktopPlatform) {
                    CampfireMenuItem(
                        text = { Text(text = stringResource(Res.string.audience_bring_to_front)) },
                        leadingIcon = { Icon(painter = painterResource(Res.drawable.ic_audience_screen), contentDescription = null) },
                        trailingIcon = menuShortcutHint(KeyShortcut.AUDIENCE_WINDOW),
                        onClick = { select { controller.target.value?.let(controller::present) } },
                    )
                }
                CampfireMenuItem(
                    text = { Text(text = stringResource(Res.string.settings_preferences)) },
                    leadingIcon = { Icon(painter = painterResource(Res.drawable.ic_tune), contentDescription = null) },
                    onClick = { select(onPreferencesClicked) },
                )
                CampfireMenuItem(
                    text = { Text(text = stringResource(Res.string.audience_stop)) },
                    leadingIcon = { Icon(painter = painterResource(Res.drawable.ic_clear), contentDescription = null) },
                    onClick = { select(controller::stop) },
                )
            },
        )
    }
}

@Composable
private fun Pill(
    target: AudienceTarget?,
    mode: AudienceMode,
    isBlackedOut: Boolean,
    isCompact: Boolean,
    onClick: () -> Unit,
) {
    val state = if (isBlackedOut) stringResource(Res.string.audience_blackout) else mode.title()
    val label = "${stringResource(Res.string.audience_screen)}: $state"
    CampfireTooltip(label = label, isEnabled = isCompact) {
        DockControlPill(
            modifier = Modifier.heightIn(min = PILL_HEIGHT),
            shape = RoundedCornerShape(12.dp),
            frame = if (isBlackedOut) ControlPillFrame.OUTLINED else ControlPillFrame.TONAL,
            onClickLabel = stringResource(Res.string.audience_screen),
            onClick = onClick,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp).clearAndSetSemantics { contentDescription = label },
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    modifier = Modifier.size(20.dp),
                    painter = painterResource(if (isBlackedOut) Res.drawable.ic_visibility_off else Res.drawable.ic_audience_screen),
                    contentDescription = null,
                )
                if (!isCompact) {
                    Column(modifier = Modifier.widthIn(max = LABEL_WIDTH)) {
                        Text(text = state, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = target?.title().orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** The mark of the entry in force, whose room the others keep. */
@Composable
private fun MenuIcon(isChosen: Boolean) = Box(modifier = Modifier.size(24.dp)) {
    if (isChosen) Icon(painter = painterResource(Res.drawable.ic_check), contentDescription = null)
}

@Composable
private fun MenuDivider() = HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

@Composable
private fun AudienceView.title() = stringResource(
    when (this) {
        AudienceView.PAGE -> Res.string.audience_view_page
        AudienceView.SECTION -> Res.string.audience_view_section
        AudienceView.LINES -> Res.string.audience_view_lines
    },
)

@Composable
private fun AudienceMode.title() = stringResource(
    when (this) {
        AudienceMode.LYRICS -> Res.string.audience_lyrics
        AudienceMode.LYRICS_AND_CHORDS -> Res.string.audience_lyrics_and_chords
    },
)

@Composable
private fun AudienceTarget.title() = when (this) {
    is AudienceTarget.Screen -> name.ifBlank { stringResource(Res.string.audience_screen_unnamed) }
    AudienceTarget.NewWindow -> stringResource(Res.string.audience_screen_new_window)
}

/** What the pill takes of the bar where it is its icon alone, and with its label: reserved, as the key chip's room is. */
internal fun audiencePillRoom(isCompact: Boolean) = if (isCompact) 44.dp else 44.dp + 8.dp + LABEL_WIDTH

private val LABEL_WIDTH = 116.dp

/** The key chip's, which stands beside it. */
private val PILL_HEIGHT = 40.dp
