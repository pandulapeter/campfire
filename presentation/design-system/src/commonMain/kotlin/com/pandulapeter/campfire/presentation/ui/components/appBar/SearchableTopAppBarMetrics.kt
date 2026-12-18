/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.appBar

import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.SEARCH_FIELD_HEIGHT
import com.pandulapeter.campfire.presentation.ui.components.list.FastScroller
import com.pandulapeter.campfire.presentation.ui.components.menu.ACTION_BUTTON_OVERLAP
import com.pandulapeter.campfire.presentation.ui.components.menu.NEW_ITEM_BUTTON_SIZE
import com.pandulapeter.campfire.presentation.ui.components.songCard.SONG_CARD_OUTER_PADDING

/**
 * How far past the end of the field slot the search action ends while the search is closed: the slot's own end
 * padding, and the touch target the action's slot keeps for it. The closed field is laid out with no width at that
 * edge, so that its start edge sets out from the end of the button rather than from under it.
 */
internal val CLOSED_FIELD_OFFSET = 52.dp

/**
 * The room the pill behind the closed bar's buttons leaves at either end of their touch targets: none, which ends it
 * further past the outer icons than half the buttons' spacing. A share of the pill (see [searchPillSegment]) that is
 * centered on its icon only looks it in the middle of the pill; at its rounded ends the icon reads as crowding the
 * curve, so the end shares are made wider until it looks centered.
 */
internal val ACTIONS_PILL_PADDING = 0.dp

/**
 * The height of the pill behind the closed bar's buttons: as tall as the search field it turns into, so that it only
 * grows and shrinks along the bar, and short enough to read as the quieter of the bar's two shapes beside the New button.
 */
internal val CLOSED_PILL_HEIGHT = SEARCH_FIELD_HEIGHT

/**
 * The gap seen between the closed bar's pill and the New button's circle, as wide as the circle's distance from the end
 * of the list. The Tuner tab's reference pitch pill keeps it from its play button, which stands on the New button's spot.
 */
val NEW_ITEM_BUTTON_GAP = SONG_CARD_OUTER_PADDING

/**
 * The room [ClosedSearchActionsDivider] takes before detached actions, which leaves the pill's end as far from the New
 * button's circle, which fills its touch target, as the circle is from the end of the list. The room counts the pill's
 * padding and the overlap the button reaches back into it by, neither of which is part of the gap that is seen.
 */
internal val DETACHED_CLOSED_SEARCH_ACTIONS_GAP = NEW_ITEM_BUTTON_GAP + ACTIONS_PILL_PADDING + ACTION_BUTTON_OVERLAP

/** The padding `TopAppBar` keeps at either end of its row, which this bar keeps so its buttons sit where a bar's would. */
internal val APP_BAR_HORIZONTAL_PADDING = 4.dp

/**
 * The bar's end padding, which with the pill's own puts the New button's circle on the cards' outer keyline: as far in
 * from the end of the list as the cards are while it has no [FastScroller] column, and so as far as they are from its
 * start. It does not follow the column as it comes and goes, so the button stays put while the cards narrow beside it.
 */
internal val APP_BAR_END_PADDING = SONG_CARD_OUTER_PADDING - ACTIONS_PILL_PADDING

/**
 * What the bar adds to its end padding while no detached button follows the pill (read only mode, a selection, a
 * screen with nothing to add), so that the pill itself ends on the keyline the New button's circle would.
 */
internal val UNDETACHED_PILL_END_INSET = SONG_CARD_OUTER_PADDING - APP_BAR_END_PADDING

/**
 * How far in from the end edge of a list the middle of the closed pill's last action stands while the actions after it
 * are detached, past the list's own end inset: the bar's end padding, the pill's, the detached New button less the
 * overlap it shares with the pill's padding, the gap before it, and half of the last action, which reaches into its
 * neighbors by half the overlap on either side. The [FastScroller] puts the letter of its bubble under it, so that the
 * two read as one column down the list.
 */
internal val CLOSED_PILL_LAST_ACTION_END_INSET =
    APP_BAR_END_PADDING + ACTIONS_PILL_PADDING + ACTION_BUTTON_OVERLAP / 2 + (NEW_ITEM_BUTTON_SIZE - ACTION_BUTTON_OVERLAP) +
        DETACHED_CLOSED_SEARCH_ACTIONS_GAP + (48.dp - ACTION_BUTTON_OVERLAP) / 2

/**
 * Where the New button's circle stands in the list screens' bar, past the list's own insets: centered in the bar's
 * height, and in from the end by the bar's end padding and the pill's, less the half of [ACTION_BUTTON_OVERLAP] the
 * button reaches past its slot by. The Metronome tab's play button stands on the same spot, see `MetronomePanel`.
 */
val NEW_ITEM_BUTTON_TOP_INSET = (LIST_APP_BAR_HEIGHT - NEW_ITEM_BUTTON_SIZE) / 2
val NEW_ITEM_BUTTON_END_INSET = APP_BAR_END_PADDING + ACTIONS_PILL_PADDING
