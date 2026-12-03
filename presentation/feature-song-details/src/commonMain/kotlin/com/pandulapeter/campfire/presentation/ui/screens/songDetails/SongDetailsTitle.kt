/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.localization.isolatedLeftToRight
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_expand
import com.pandulapeter.campfire.presentation.resources.ic_warning
import com.pandulapeter.campfire.presentation.resources.song_details_attachments_missing
import com.pandulapeter.campfire.presentation.resources.song_details_dock_key_short
import com.pandulapeter.campfire.presentation.resources.song_details_dock_transposition
import com.pandulapeter.campfire.presentation.resources.song_details_song_info
import com.pandulapeter.campfire.presentation.resources.songs_key
import com.pandulapeter.campfire.presentation.ui.components.coverArt.APP_BAR_COVER_GAP
import com.pandulapeter.campfire.presentation.ui.components.coverArt.APP_BAR_COVER_SIZE
import com.pandulapeter.campfire.presentation.ui.components.coverArt.CoverArtImage
import com.pandulapeter.campfire.presentation.ui.components.list.PRESSED_HEADING_ALPHA
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.ui.playing.PlayingOverridesSnapshot
import com.pandulapeter.campfire.presentation.ui.playing.songPlaybackOf
import com.pandulapeter.campfire.presentation.ui.playing.soundingTransposition
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import org.jetbrains.compose.resources.painterResource

/**
 * The title block of the song details screen's app bar: the cover, the title and the artist of [currentSong], and the
 * key it sounds in. The title and the cover are the heading of the sheet of what the song is, so a tap on them opens it
 * wherever it is offered ([openCurrentSongInfo]), however far the song has been read: back to the top is the menu's, the
 * Home key's, and the back step button's long press.
 *
 * @param inferredKeyOf The key a song's chords were found to be in, by its file name, for one whose file names none (see
 *   `InferredSongKeys`).
 * @param barKeyChipOf What the app bar's key chip says for a song, by its file name, where the bar holds the chip. The
 *   subtitle leaves out a key the chip already names, but not one it does not: the chip names the key the transposition
 *   stepper does, which with a capo is the shapes' while the subtitle's is the one that sounds, and then the subtitle
 *   takes the semitones the song is moved by too ([KeyChipText.transpositionInSubtitle]), since they move what sounds.
 */
@Composable
internal fun SongDetailsTitle(
    currentSong: Song?,
    setlistFileName: String?,
    shouldShowChords: Boolean,
    chordSpelling: UserPreferences.ChordSpelling,
    playingOverrides: PlayingOverridesSnapshot,
    songRenderer: SongRenderer,
    showsCoverInBar: Boolean,
    openCurrentSongInfo: SongInfoOpener?,
    inferredKeyOf: (fileName: String) -> String?,
    barKeyChipOf: (fileName: String) -> KeyChipText?,
) {
    val titleInteractionSource = remember { MutableInteractionSource() }
    val isTitlePressed by titleInteractionSource.collectIsPressedAsState()
    val titleAlpha by animateFloatAsState(if (isTitlePressed) PRESSED_HEADING_ALPHA else 1f)
    AnimatedContent(
        modifier = Modifier
            .titleTouchTarget(
                isEnabled = currentSong != null && openCurrentSongInfo != null,
                interactionSource = titleInteractionSource,
                onClickLabel = stringResource(Res.string.song_details_song_info),
                onClick = { openCurrentSongInfo?.open?.invoke() },
            )
            .graphicsLayer { alpha = titleAlpha },
        targetState = currentSong,
        // Keyed by the file, so that only paging to another song cross-fades the block: the same song
        // arriving again (a tag added, a tempo set, a sync run) is recomposed in place, and what changed in
        // it animates on its own below.
        contentKey = { it?.fileName },
        transitionSpec = { fadeIn() togetherWith fadeOut() },
    ) { song ->
        val keyChip = song?.let { barKeyChipOf(it.fileName) }
        val headerKey = headerKeyOf(
            song = song,
            setlistFileName = setlistFileName,
            shouldShowChords = shouldShowChords,
            overrides = playingOverrides,
            songRenderer = songRenderer,
            chordSpelling = chordSpelling,
            inferredKey = song?.let { inferredKeyOf(it.fileName) },
        )?.takeUnless { key -> key == keyChip?.key }
        // The current song's, kept by the block of the song it was worked out for: the one fading out as another song
        // arrives keeps its own mark.
        var isAttachmentMissing by remember { mutableStateOf(false) }
        if (song?.fileName == currentSong?.fileName) isAttachmentMissing = openCurrentSongInfo?.isAttachmentMissing == true
        SongTitleBlock(
            song = song,
            headerKey = headerKey,
            headerTransposition = keyChip?.transpositionInSubtitle?.takeIf { headerKey != null },
            showsCoverInBar = showsCoverInBar,
            hasChevron = openCurrentSongInfo != null,
            isAttachmentMissing = isAttachmentMissing,
        )
    }
}

/**
 * What the song sounds like where it is being read, the way a song card says it: the key with the transposition and the
 * capo played applied (`SongPlayback.soundingTransposition`), the key the band hears and the chords on the page spell. The tempo is left
 * to the dock under the song, which already says it. Worked out for the song the title's content was
 * composed for rather than for the current one, since a crossfade between two songs draws both at once. Lyrics only
 * mode says nothing about the key, as it says nothing in a row.
 *
 * A file that names no key is named by its [inferredKey], the key its chords were found in when its text was read
 * (`InferredSongKeys`), said as plainly as a written one and moved the same way, the file's own `{transpose}` aside,
 * which the key was found after.
 */
internal fun headerKeyOf(
    song: Song?,
    setlistFileName: String?,
    shouldShowChords: Boolean,
    overrides: PlayingOverridesSnapshot,
    songRenderer: SongRenderer,
    chordSpelling: UserPreferences.ChordSpelling,
    inferredKey: String?,
) = song?.takeIf { shouldShowChords && it.hasChords }?.let {
    val playback = songPlaybackOf(song = it, setlistFileName = setlistFileName, overrides = overrides)
    songRenderer.renderKey(
        song = it,
        transposition = playback.soundingTransposition,
        spelling = chordSpelling,
        inferredKey = inferredKey,
    )
}

/**
 * The cover, the title and the artist of [song], and its [headerKey] after them, with the semitones it is moved by
 * ([headerTransposition]) where the key chip names the shapes rather than the key that sounds.
 *
 * @param hasChevron Whether the chevron saying that the title opens the sheet is there, which it is wherever the sheet is
 *   offered.
 * @param isAttachmentMissing Whether a warning takes the chevron's place, the sheet being where the file is added.
 */
@Composable
private fun SongTitleBlock(
    song: Song?,
    headerKey: String?,
    headerTransposition: String?,
    showsCoverInBar: Boolean,
    hasChevron: Boolean,
    isAttachmentMissing: Boolean,
) = Row(
    verticalAlignment = Alignment.CenterVertically,
) {
    // Only a window resized across the width that makes room for it, or a cover set or removed, animates:
    // one that opens the screen with the cover out or in shows it that way from its first frame. The
    // last address is kept while a removed cover leaves, and is the page's own, since this is
    // composed afresh for every song.
    val coverUrl = song?.coverArtUrl
    var lastCoverUrl by remember { mutableStateOf(coverUrl) }
    if (coverUrl != null) lastCoverUrl = coverUrl
    AnimatedVisibility(
        visible = showsCoverInBar && coverUrl != null,
        enter = fadeIn() + expandHorizontally(),
        exit = fadeOut() + shrinkHorizontally(),
    ) {
        lastCoverUrl?.let { url ->
            Crossfade(targetState = url) {
                CoverArtImage(
                    modifier = Modifier.padding(end = APP_BAR_COVER_GAP).size(APP_BAR_COVER_SIZE),
                    url = it,
                )
            }
        }
    }
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Edited in place (Edit song details) rather than paged to, so it fades in place.
            AnimatedContent(
                modifier = Modifier.weight(1f, fill = false),
                targetState = song?.title.orEmpty(),
                transitionSpec = { fadeIn() togetherWith fadeOut() },
            ) { title ->
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // What says that the title opens the sheet.
            if (hasChevron) {
                Crossfade(
                    modifier = Modifier.padding(start = APP_BAR_TITLE_CHEVRON_GAP),
                    targetState = isAttachmentMissing,
                ) { isWarning ->
                    Icon(
                        modifier = Modifier.size(APP_BAR_TITLE_CHEVRON_SIZE),
                        painter = painterResource(if (isWarning) Res.drawable.ic_warning else Res.drawable.ic_expand),
                        contentDescription = if (isWarning) stringResource(Res.string.song_details_attachments_missing) else null,
                        tint = if (isWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Drawn for every song, blank or not, so that the bar is two lines tall whatever the
            // song says about itself: the whole title block is what the cover beside it is as tall
            // as, and a bar that changed height as the pager moved from a song with an artist to
            // one without would take the lyrics with it.
            AnimatedContent(
                modifier = Modifier.weight(1f, fill = false),
                targetState = song?.artist.orEmpty(),
                transitionSpec = { fadeIn() togetherWith fadeOut() },
            ) { artist ->
                Text(
                    text = artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            SongHeaderNote(
                // Named as the key in the chip's own words ("Key of F#m"): it is shown only where the chip names
                // another one (the shapes above a capo), and two bare keys left the reader to guess which sounds.
                text = headerKey?.let { key ->
                    val words = textResource(Res.string.song_details_dock_key_short, key)
                    // Isolated, or a sentence read from the right would draw "(+2)" as "(2+)".
                    headerTransposition?.let { "$words ${"($it)".isolatedLeftToRight()}" } ?: words
                },
                description = headerKey?.let { key ->
                    listOfNotNull(
                        textResource(Res.string.songs_key, key),
                        headerTransposition?.let { stringResource(Res.string.song_details_dock_transposition, it) },
                    ).joinToString(", ")
                },
                hasPrecedingContent = song?.artist?.isNotBlank() == true,
            )
        }
    }
}

/**
 * The app bar's title as the touch target of what the caller does with a tap on it: opening the sheet of what the song
 * is.
 * It is the whole of the bar that nothing else takes: as wide as the room the bar leaves the title and as tall
 * as the bar, so that a tap anywhere on its empty part counts. The bar pads that room by [TITLE_TOUCH_HORIZONTAL_OUTSET]
 * at either end and centers the title in its height, and the target reaches out over both while reporting only the room
 * itself, so the bar lays out the back button, the title and the actions exactly as it would without it. The outset
 * stops where the touch targets of the back button and the actions begin: the bar places the title after the back
 * button, so a target reaching any further would take its presses from it.
 *
 * It draws no indication: a press lighting up most of the bar reads as the bar itself reacting rather than as a button,
 * and a highlight around the title alone would need room the bar does not leave it, starting 4dp after the back
 * button's target. The caller dims the title through [interactionSource] instead, the way a text button on iOS answers
 * a press, which needs no room around it at all; a pointer is shown the hand over it while a click does anything.
 */
private fun Modifier.titleTouchTarget(
    isEnabled: Boolean,
    interactionSource: MutableInteractionSource,
    onClickLabel: String,
    onClick: () -> Unit,
) = layout { measurable, constraints ->
    val horizontalOutset = TITLE_TOUCH_HORIZONTAL_OUTSET.roundToPx()
    val verticalOutset = TITLE_TOUCH_VERTICAL_OUTSET.roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = horizontalOutset * 2, vertical = verticalOutset * 2))
    layout(placeable.width - horizontalOutset * 2, placeable.height - verticalOutset * 2) {
        placeable.placeRelative(-horizontalOutset, -verticalOutset)
    }
}
    .then(if (isEnabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
    .clickable(
        interactionSource = interactionSource,
        indication = null,
        enabled = isEnabled,
        onClickLabel = onClickLabel,
        onClick = onClick,
    )
    .padding(horizontal = TITLE_TOUCH_HORIZONTAL_OUTSET, vertical = TITLE_TOUCH_VERTICAL_OUTSET)
    .fillMaxWidth()

private val TITLE_TOUCH_HORIZONTAL_OUTSET = 4.dp // The padding the bar puts around its title.
private val APP_BAR_TITLE_CHEVRON_SIZE = 20.dp // A little under the titleMedium line it follows.
private val APP_BAR_TITLE_CHEVRON_GAP = 2.dp // The chevron's own artwork leaves the rest of the gap after the title.
private val TITLE_TOUCH_VERTICAL_OUTSET = 12.dp // From the two lines of title, 40dp, to the bar's 64dp.
