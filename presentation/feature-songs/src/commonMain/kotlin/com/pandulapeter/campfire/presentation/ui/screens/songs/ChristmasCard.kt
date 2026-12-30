/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songs

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.christmas_card_button
import com.pandulapeter.campfire.presentation.resources.christmas_card_message
import com.pandulapeter.campfire.presentation.resources.christmas_card_title
import com.pandulapeter.campfire.presentation.resources.christmas_painting
import com.pandulapeter.campfire.presentation.ui.components.HighlightedCard
import com.pandulapeter.campfire.presentation.ui.components.Placeholder
import com.pandulapeter.campfire.presentation.ui.components.list.FastScrollerColumn
import com.pandulapeter.campfire.presentation.ui.components.songCard.SONG_CARD_OUTER_PADDING
import com.pandulapeter.campfire.presentation.ui.components.songCard.SONG_CARD_VERTICAL_PADDING
import com.pandulapeter.campfire.presentation.ui.platform.WEBSITE_URL
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import org.jetbrains.compose.resources.painterResource

/**
 * The Christmas setlist the website offers, for a library with hardly a song in it ([isChristmasCardShown]), on the
 * website's painting (Viggo Johansen's Glade jul, the cover of Silent Night in the setlist). Its texts are its own rather
 * than What's new's, whose card belongs to one release and is emptied by the next. [itemModifier] is
 * the list's item animation, which only the item's own scope can make.
 */
internal fun LazyGridScope.christmasCardItem(
    itemModifier: @Composable LazyGridItemScope.() -> Modifier,
    scrollerColumn: FastScrollerColumn,
    isEnabled: Boolean,
    onImport: (SharedLink.WebsiteFile) -> Unit,
    onClose: () -> Unit,
) = item(key = CHRISTMAS_CARD_KEY, span = { GridItemSpan(maxLineSpan) }, contentType = "christmas_card") {
    HighlightedCard(
        modifier = itemModifier().padding(horizontal = SONG_CARD_OUTER_PADDING, vertical = SONG_CARD_VERTICAL_PADDING + 8.dp),
        title = stringResource(Res.string.christmas_card_title),
        message = stringResource(Res.string.christmas_card_message),
        button = stringResource(Res.string.christmas_card_button),
        isButtonEnabled = isEnabled,
        onButtonPressed = {
            println("Christmas card: getting the setlist")
            christmasSetlist()?.let(onImport)
        },
        onClose = {
            println("Christmas card: closed")
            onClose()
        },
        painting = painterResource(Res.drawable.christmas_painting),
        wordsEndRoom = scrollerColumn.spareRoom,
    )
}

/**
 * Whether the songs screen shows the Christmas card: in December of any year, until it is closed, wherever
 * [isAddSongsHintShown] has the add songs hint, and under the placeholder of a library with no songs too, whose own
 * buttons do not offer the setlist.
 */
internal fun isChristmasCardShown(
    today: LocalDate,
    isDismissed: Boolean,
    librarySongCount: Int?,
    placeholder: Placeholder?,
    isSearchOpen: Boolean,
    isSelecting: Boolean,
    isPerformanceModeEnabled: Boolean,
) = today.month == Month.DECEMBER &&
    !isDismissed &&
    isAddSongsHintShown(
        librarySongCount = librarySongCount,
        hasPlaceholder = placeholder != null && placeholder != Placeholder.NO_SONGS,
        isSearchOpen = isSearchOpen,
        isSelecting = isSelecting,
        isPerformanceModeEnabled = isPerformanceModeEnabled,
    )

/** The zip the card's button imports. The website has to keep offering it for as long as the card is in the app. */
internal fun christmasSetlist() = ShareLinks.parse(CHRISTMAS_SETLIST_URL) as? SharedLink.WebsiteFile

private const val CHRISTMAS_SETLIST_URL = "${WEBSITE_URL}s/#2.site.setlist.christmas.Christmas%20by%20the%20Campfire"

/** The key of the card's item. */
private const val CHRISTMAS_CARD_KEY = "christmas_card"
