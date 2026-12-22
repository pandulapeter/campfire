/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.currentLanguage
import com.pandulapeter.campfire.presentation.localization.layoutDirection
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.import_report_edit
import com.pandulapeter.campfire.presentation.resources.song_details_backing_offer
import com.pandulapeter.campfire.presentation.resources.song_details_backing_offer_dismiss
import com.pandulapeter.campfire.presentation.resources.song_details_backing_offer_partial
import com.pandulapeter.campfire.presentation.ui.chart.SuggestionCard
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection

/**
 * The card a song opens with where the screen offers a backing made from its chords ([RenderSection.BackingOffer]): a
 * unit of the song's layout like any section, so it is read, paged, and turned with the song in every way of reading
 * it. It says what the song lacks, a backing or the rest of one, and that the editor adds it, which is what it is for;
 * its presses are the screen's ([LocalSongBackingOffer]).
 * It keeps the keylines of a section on a card: its edge where a header pill's is, hanging into the margin, and its
 * words on the lyrics' keyline ([CARD_PADDING]).
 * A press on the card beside its buttons is the card's, never a step through the song. No wider than
 * [BACKING_OFFER_MAX_WIDTH], so its sentence never asks the song for a wider column than its lines do.
 * Its words are the app's, so it is laid out in the app's direction, whichever way the song around it is read: a Hebrew
 * sentence that starts with "Campfire" would otherwise have its first word at its far end.
 */
@Composable
internal fun SongBackingOfferCard(
    modifier: Modifier = Modifier,
    offer: RenderSection.BackingOffer,
) = CompositionLocalProvider(LocalLayoutDirection provides currentLanguage.value.layoutDirection) {
    val actions = LocalSongBackingOffer.current
    SuggestionCard(
        modifier = modifier
            .widthIn(max = BACKING_OFFER_MAX_WIDTH)
            .pointerInput(Unit) { detectTapGestures { } },
        text = stringResource(if (offer.isPartial) Res.string.song_details_backing_offer_partial else Res.string.song_details_backing_offer),
        action = stringResource(Res.string.import_report_edit),
        onAction = { actions?.onAdd?.invoke() },
        dismiss = stringResource(Res.string.song_details_backing_offer_dismiss),
        onDismiss = { actions?.onClose?.invoke() },
        textInset = CARD_PADDING,
    )
}

/**
 * What the presses of a song's [SongBackingOfferCard] do: [onAdd] takes the offer, and [onClose] turns it down.
 */
@Immutable
class SongBackingOfferActions(val onAdd: () -> Unit, val onClose: () -> Unit)

/** The [SongBackingOfferActions] of the song being drawn, provided by the screen that offers a backing. */
val LocalSongBackingOffer = compositionLocalOf<SongBackingOfferActions?> { null }

private val BACKING_OFFER_MAX_WIDTH = 384.dp
