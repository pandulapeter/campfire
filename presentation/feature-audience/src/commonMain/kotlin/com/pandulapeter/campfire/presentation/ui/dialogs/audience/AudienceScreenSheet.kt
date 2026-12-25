/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.audience

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.localization.isolatedLeftToRight
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.audience_screen
import com.pandulapeter.campfire.presentation.resources.audience_screen_hint
import com.pandulapeter.campfire.presentation.resources.audience_screen_new_window
import com.pandulapeter.campfire.presentation.resources.audience_screen_new_window_description
import com.pandulapeter.campfire.presentation.resources.audience_screen_none
import com.pandulapeter.campfire.presentation.resources.audience_screen_none_hint
import com.pandulapeter.campfire.presentation.resources.audience_screen_none_hint_android
import com.pandulapeter.campfire.presentation.resources.audience_screen_none_hint_ios
import com.pandulapeter.campfire.presentation.resources.audience_screen_none_hint_mac
import com.pandulapeter.campfire.presentation.resources.audience_screen_unlisted_browser
import com.pandulapeter.campfire.presentation.resources.audience_screen_unlisted_permission
import com.pandulapeter.campfire.presentation.resources.audience_screen_unlisted_system
import com.pandulapeter.campfire.presentation.resources.audience_screen_unnamed
import com.pandulapeter.campfire.presentation.ui.audience.AudienceController
import com.pandulapeter.campfire.presentation.ui.audience.AudienceScreenListing
import com.pandulapeter.campfire.presentation.ui.audience.AudienceTarget
import com.pandulapeter.campfire.presentation.ui.components.RadioListItem
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.platform.AppBuild
import com.pandulapeter.campfire.presentation.ui.platform.appBuild
import com.pandulapeter.campfire.presentation.ui.platform.isAppleKeyboard
import com.pandulapeter.campfire.presentation.ui.platform.isDesktopPlatform

/**
 * Where to show the song to an audience: every screen connected, which may come and go while the sheet is up, and a window
 * of its own where the platform has them. A pick shows it there at once and closes the sheet, so that the performer is
 * back at the song; what is shown is the app bar's pill to choose, once there is something to see. With nothing connected
 * it says what would appear here, since whoever opens it for the first time has often not plugged the projector in yet; where
 * the screens cannot be told, it says why under what is offered.
 */
@Composable
fun AudienceScreenSheet(
    controller: AudienceController,
    onDismiss: () -> Unit,
) {
    val offered by controller.targets.collectAsStateWithLifecycle()
    val screenListing by controller.screenListing.collectAsStateWithLifecycle()
    val target by controller.target.collectAsStateWithLifecycle()
    DisposableEffect(controller) {
        controller.onPickerShown(true)
        onDispose { controller.onPickerShown(false) }
    }
    CampfireBottomSheet(
        title = stringResource(Res.string.audience_screen),
        onDismiss = onDismiss,
    ) { contentPadding ->
        val scrollState = rememberScrollState()
        val closeSheet = { close() }
        val targets = offered.orEmpty()
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .fadingTopEdge(scrollState, sheetContainerColor())
                .bounceVerticalScroll(scrollState)
                .padding(contentPadding)
                .padding(bottom = 8.dp),
        ) {
            val isScreenOffered = targets.any { it is AudienceTarget.Screen }
            if (screenListing == AudienceScreenListing.LISTED && !isScreenOffered) {
                NoScreenHint()
            } else {
                Hint(text = stringResource(Res.string.audience_screen_hint))
            }
            targets.forEach { offeredTarget ->
                RadioListItem(
                    title = when (offeredTarget) {
                        is AudienceTarget.Screen -> offeredTarget.name.ifBlank { stringResource(Res.string.audience_screen_unnamed) }
                        AudienceTarget.NewWindow -> stringResource(Res.string.audience_screen_new_window)
                    },
                    description = when (offeredTarget) {
                        is AudienceTarget.Screen -> offeredTarget.size?.let { (width, height) -> "$width × $height".isolatedLeftToRight() }
                        AudienceTarget.NewWindow -> stringResource(Res.string.audience_screen_new_window_description)
                    },
                    isSelected = offeredTarget == target,
                    onSelected = {
                        controller.present(offeredTarget)
                        closeSheet()
                    },
                )
            }
            if (!isScreenOffered) unlistedHintOf(screenListing)?.let { Hint(text = stringResource(it)) }
        }
    }
}

@Composable
private fun NoScreenHint() = Column {
    Text(
        modifier = Modifier.padding(horizontal = 24.dp),
        text = stringResource(Res.string.audience_screen_none),
        style = MaterialTheme.typography.titleMedium,
    )
    Hint(text = stringResource(noScreenHintOf(isApple = isAppleKeyboard, isDesktop = isDesktopPlatform, isAndroid = appBuild == AppBuild.ANDROID)))
}

/**
 * What to do about there being no screen, on the device this is read on. Apple's have the TV picked outside the app, in a
 * place of one name on every one of them; elsewhere each maker calls it something else, so it is not named. Android's own
 * casting to a Chromecast gives the app no screen to draw on, so there the hint names Miracast, which does.
 */
internal fun noScreenHintOf(isApple: Boolean, isDesktop: Boolean, isAndroid: Boolean) = when {
    isAndroid -> Res.string.audience_screen_none_hint_android
    !isApple -> Res.string.audience_screen_none_hint
    isDesktop -> Res.string.audience_screen_none_hint_mac
    else -> Res.string.audience_screen_none_hint_ios
}

/** Why the screens are not offered and what to do about it, or null where there is nothing to explain. */
internal fun unlistedHintOf(listing: AudienceScreenListing) = when (listing) {
    AudienceScreenListing.LISTED, AudienceScreenListing.PENDING -> null
    AudienceScreenListing.UNSUPPORTED_BY_BROWSER -> Res.string.audience_screen_unlisted_browser
    AudienceScreenListing.NOT_PERMITTED -> Res.string.audience_screen_unlisted_permission
    AudienceScreenListing.UNSUPPORTED_BY_SYSTEM -> Res.string.audience_screen_unlisted_system
}

@Composable
private fun Hint(text: String) = Text(
    modifier = Modifier.padding(horizontal = 24.dp).padding(top = 4.dp, bottom = 12.dp),
    text = text,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)
