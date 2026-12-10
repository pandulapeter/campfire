/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.sheet

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints

/**
 * A sheet's [content] with a [footer] pinned under it, the switch between the sheet's pages (the Preferences' page
 * buttons, the groove picker's tabs): the content scrolls by itself above it, fading out at its bottom edge as it would
 * under a bar, so that another page is picked from wherever this one has been scrolled to, and the footer sits where the
 * thumb is. The sheet takes each page's height, its top edge moving as another is picked; the footer stays on its bottom
 * edge meanwhile, over the sheet's own color, so that what the page has not uncovered yet passes under it. Without
 * [isFooterShown] the footer folds away and the content reaches the bottom. Given more height than the two take (a
 * height held across a search, `retainSheetContentHeight`), the footer stays on the bottom edge, under the room left.
 *
 * The content hangs from the sheet's top and is measured at its new height at once, while the sheet's height animates to
 * it, so the footer is placed at this layout's bottom shifted by what that height still lags behind ([LocalSheetHeightLag]).
 * The shift is applied here rather than by a modifier of the footer: this layout is placed again in the very pass in
 * which a new page changes the lag, as its content's size changed, whereas the footer, the same size as before, is only
 * moved, and a read of its own would only be noticed a frame later. On Android a new page's first frame can take long
 * to compose, and with a stale shift it would hold the footer under the new page's height, above the sheet's bottom edge.
 */
@Composable
fun SheetFooterFrame(
    modifier: Modifier = Modifier,
    isFooterShown: Boolean,
    footer: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val heightLag = LocalSheetHeightLag.current
    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            Box { content() }
            AnimatedVisibility(
                modifier = Modifier.background(sheetContainerColor()),
                visible = isFooterShown,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                footer()
            }
        },
    ) { (contentMeasurable, footerMeasurable), constraints ->
        val looseConstraints = constraints.copy(minHeight = 0)
        val footer = footerMeasurable.measure(looseConstraints)
        val maxContentHeight = if (constraints.hasBoundedHeight) (constraints.maxHeight - footer.height).coerceAtLeast(0) else Constraints.Infinity
        val content = contentMeasurable.measure(looseConstraints.copy(maxHeight = maxContentHeight))
        val height = (content.height + footer.height).coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(constraints.maxWidth, height) {
            content.placeRelative(0, 0)
            footer.placeRelative(0, height - footer.height - heightLag())
        }
    }
}
