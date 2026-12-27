/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.list

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.section_header_collapsed
import com.pandulapeter.campfire.presentation.resources.section_header_expanded
import com.pandulapeter.campfire.presentation.ui.components.appBar.AppBarTitleChevron

/**
 * The chevron after a folding [SectionHeader]'s name, the app bar title's own, pointing down while the section is folded
 * away and turning to point up as it opens. It leaves, shrinking into its own center, while a click would not fold the
 * section ([isShown]), and is back once one would.
 */
@Composable
internal fun SectionHeaderChevron(isExpanded: Boolean, isShown: Boolean) {
    val rotation by animateFloatAsState(if (isExpanded) 180f else 0f)
    AnimatedVisibility(
        visible = isShown,
        enter = fadeIn() + scaleIn(),
        exit = fadeOut() + scaleOut(),
    ) {
        AppBarTitleChevron(modifier = Modifier.padding(start = 2.dp).graphicsLayer { rotationZ = rotation })
    }
}

/** What a screen reader says about the section under a folding header: whether it is open. Null for one that does not fold. */
@Composable
internal fun expansionStateDescription(isExpanded: Boolean?) =
    isExpanded?.let { stringResource(if (it) Res.string.section_header_expanded else Res.string.section_header_collapsed) }

internal fun Modifier.stateDescriptionOf(description: String?) = if (description == null) this else semantics { stateDescription = description }
