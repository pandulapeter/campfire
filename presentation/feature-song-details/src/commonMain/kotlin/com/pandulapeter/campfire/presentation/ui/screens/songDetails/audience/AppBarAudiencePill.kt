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
import com.pandulapeter.campfire.presentation.resources.audience_screen
import com.pandulapeter.campfire.presentation.resources.audience_screen_new_window
import com.pandulapeter.campfire.presentation.resources.audience_screen_unnamed
import com.pandulapeter.campfire.presentation.resources.audience_stop
import com.pandulapeter.campfire.presentation.resources.ic_audience_screen
import com.pandulapeter.campfire.presentation.resources.ic_check
import com.pandulapeter.campfire.presentation.resources.ic_clear
import com.pandulapeter.campfire.presentation.resources.ic_tune
import com.pandulapeter.campfire.presentation.resources.ic_visibility_off
import com.pandulapeter.campfire.presentation.resources.settings_preferences
import com.pandulapeter.campfire.presentation.ui.audience.AudienceController
import com.pandulapeter.campfire.presentation.ui.audience.AudienceTarget
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.menu.CampfireMenuItem
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.menuShortcutHint
import com.pandulapeter.campfire.presentation.ui.components.shrinkToFit
import com.pandulapeter.campfire.presentation.ui.components.withShrinkingLetterSpacing
import com.pandulapeter.campfire.presentation.ui.platform.appBuild
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.ControlPillFrame
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.DockControlPill
import org.jetbrains.compose.resources.painterResource

/**
 * Where the audience screen is, in the app bar for as long as there is one, and the menu of what is done about it during a
 * song: a blackout, its window, its Preferences, which hold everything else about what it shows, and the end of it. A
 * screen the performer has their back to is only safe to forget about if theirs says it is there, so it is never left to
 * the menu, however narrow the bar ([isCompact], its icon alone), and a blackout looks unlike the page.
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
        val isBlackedOut by controller.isBlackedOut.collectAsStateWithLifecycle()
        OverflowMenu(
            modifier = Modifier.padding(start = 4.dp),
            button = { open -> Pill(target = shownTarget, isBlackedOut = isBlackedOut, isCompact = isCompact, onClick = open) },
            content = { select ->
                CampfireMenuItem(
                    text = stringResource(Res.string.audience_blackout),
                    leadingIcon = { MenuIcon(isChosen = isBlackedOut) },
                    trailingIcon = menuShortcutHint(KeyShortcut.BLACKOUT),
                    onClick = { select { controller.toggleBlackout() } },
                )
                if (canComeForward(target = shownTarget, build = appBuild)) {
                    CampfireMenuItem(
                        text = stringResource(Res.string.audience_bring_to_front),
                        leadingIcon = { Icon(painter = painterResource(Res.drawable.ic_audience_screen), contentDescription = null) },
                        trailingIcon = menuShortcutHint(KeyShortcut.AUDIENCE_WINDOW),
                        onClick = { select { controller.target.value?.let(controller::present) } },
                    )
                }
                CampfireMenuItem(
                    text = stringResource(Res.string.settings_preferences),
                    leadingIcon = { Icon(painter = painterResource(Res.drawable.ic_tune), contentDescription = null) },
                    onClick = { select(onPreferencesClicked) },
                )
                CampfireMenuItem(
                    text = stringResource(Res.string.audience_stop),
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
    isBlackedOut: Boolean,
    isCompact: Boolean,
    onClick: () -> Unit,
) {
    val name = stringResource(Res.string.audience_screen)
    val blackout = stringResource(Res.string.audience_blackout)
    val label = if (isBlackedOut) "$name: $blackout" else name
    CampfireTooltip(label = label, isEnabled = isCompact) {
        DockControlPill(
            modifier = Modifier.heightIn(min = PILL_HEIGHT),
            shape = RoundedCornerShape(12.dp),
            frame = if (isBlackedOut) ControlPillFrame.OUTLINED else ControlPillFrame.TONAL,
            onClickLabel = name,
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
                        Text(
                            text = if (isBlackedOut) blackout else name,
                            style = MaterialTheme.typography.labelMedium.withShrinkingLetterSpacing(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            autoSize = MaterialTheme.typography.labelMedium.fontSize.shrinkToFit(),
                        )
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

/** The mark of a blackout in force, whose room it keeps without one. */
@Composable
private fun MenuIcon(isChosen: Boolean) = Box(modifier = Modifier.size(24.dp)) {
    if (isChosen) Icon(painter = painterResource(Res.drawable.ic_check), contentDescription = null)
}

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
