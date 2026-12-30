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

import com.pandulapeter.campfire.presentation.localization.listSeparator
import com.pandulapeter.campfire.presentation.ui.components.controls.key.KeyChipText
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.text.style.TextOverflow
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.localization.isolatedLeftToRight
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_warning
import com.pandulapeter.campfire.presentation.resources.song_details_attachments_missing
import com.pandulapeter.campfire.presentation.resources.song_details_dock_key_short
import com.pandulapeter.campfire.presentation.resources.song_details_dock_transposition
import com.pandulapeter.campfire.presentation.resources.song_details_song_info
import com.pandulapeter.campfire.presentation.resources.songs_key
import com.pandulapeter.campfire.presentation.ui.components.appBar.APP_BAR_TITLE_CHEVRON_GAP
import com.pandulapeter.campfire.presentation.ui.components.appBar.APP_BAR_TITLE_CHEVRON_SIZE
import com.pandulapeter.campfire.presentation.ui.components.appBar.AppBarTitleChevron
import com.pandulapeter.campfire.presentation.ui.components.appBar.appBarTitleTouchTarget
import com.pandulapeter.campfire.presentation.ui.components.coverArt.APP_BAR_COVER_GAP
import com.pandulapeter.campfire.presentation.ui.components.coverArt.APP_BAR_COVER_SIZE
import com.pandulapeter.campfire.presentation.ui.components.coverArt.CoverArtImage
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import com.pandulapeter.campfire.presentation.ui.components.readAs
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
 * @param keyChipOf What the app bar's key chip says for a song ([keyChipTextOf]), which decides whether the subtitle
 *   names the key too ([subtitleKeyOf]).
 * @param marksOf What stands before a song's title ([SongDetailsLinkMarks]).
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
    keyChipOf: (Song) -> KeyChipText?,
    marksOf: @Composable (Song) -> Unit,
) {
    AnimatedContent(
        modifier = Modifier.appBarTitleTouchTarget(
            isEnabled = currentSong != null && openCurrentSongInfo != null,
            onClickLabel = stringResource(Res.string.song_details_song_info),
            onClick = { openCurrentSongInfo?.open?.invoke() },
        ),
        targetState = currentSong,
        // Keyed by the file, so that only paging to another song cross-fades the block: the same song
        // arriving again (a tag added, a tempo set, a sync run) is recomposed in place, and what changed in
        // it animates on its own below.
        contentKey = { it?.fileName },
        transitionSpec = { fadeIn() togetherWith fadeOut() },
    ) { song ->
        val subtitleKey = subtitleKeyOf(
            headerKey = headerKeyOf(
                song = song,
                setlistFileName = setlistFileName,
                shouldShowChords = shouldShowChords,
                overrides = playingOverrides,
                songRenderer = songRenderer,
                chordSpelling = chordSpelling,
                inferredKey = song?.let { inferredKeyOf(it.fileName) },
            ),
            keyChip = song?.let(keyChipOf),
        )
        // The current song's, kept by the block of the song it was worked out for: the one fading out as another song
        // arrives keeps its own mark.
        var isAttachmentMissing by remember { mutableStateOf(false) }
        if (song?.fileName == currentSong?.fileName) isAttachmentMissing = openCurrentSongInfo?.isAttachmentMissing == true
        SongTitleBlock(
            song = song,
            headerKey = subtitleKey?.key,
            headerTransposition = subtitleKey?.transposition,
            showsCoverInBar = showsCoverInBar,
            hasChevron = openCurrentSongInfo != null,
            isAttachmentMissing = isAttachmentMissing,
            marks = { song?.let { marksOf(it) } },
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
) = song?.takeIf { shouldShowChords && it.isTransposable }?.let {
    val playback = songPlaybackOf(song = it, setlistFileName = setlistFileName, overrides = overrides)
    songRenderer.renderKey(
        song = it,
        transposition = playback.soundingTransposition,
        spelling = chordSpelling,
        inferredKey = inferredKey,
    )
}

/**
 * What the subtitle names of a song's key beside the app bar's [keyChip]: the [headerKey] that sounds, only where the
 * chip names another one, the key of the shapes fingered above a capo ([KeyChipText.namesShapes]), since two keys both
 * named the key left the reader guessing which sounds; with the semitones the song is moved by after it then
 * ([KeyChipText.transpositionInSubtitle]), as they move what sounds. Read from the chip's own value ([keyChipTextOf]),
 * worked out before anything is laid out, so the subtitle is right on the bar's first frame and never disagrees with
 * the chip.
 */
internal fun subtitleKeyOf(headerKey: String?, keyChip: KeyChipText?) =
    headerKey?.takeIf { keyChip?.namesShapes == true }?.let { SubtitleKey(key = it, transposition = keyChip?.transpositionInSubtitle) }

/** What [subtitleKeyOf] names: the [key] that sounds, and the semitones the song is moved by ("+2") after it. */
internal data class SubtitleKey(val key: String, val transposition: String?)

/**
 * The cover, the title and the artist of [song], and its [headerKey] after them, with the semitones it is moved by
 * ([headerTransposition]) where the key chip names the shapes rather than the key that sounds.
 *
 * @param hasChevron Whether the chevron saying that the title opens the sheet is there, which it is wherever the sheet is
 *   offered.
 * @param isAttachmentMissing Whether a warning takes the chevron's place, the sheet being where the file is added.
 * @param marks What stands before the title.
 */
@Composable
private fun SongTitleBlock(
    song: Song?,
    headerKey: String?,
    headerTransposition: String?,
    showsCoverInBar: Boolean,
    hasChevron: Boolean,
    isAttachmentMissing: Boolean,
    marks: @Composable () -> Unit,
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
            marks()
            // Edited in place (Edit song details) rather than paged to, so it fades in place.
            AnimatedContent(
                modifier = Modifier.weight(1f, fill = false),
                targetState = song?.title.orEmpty(),
                transitionSpec = { fadeIn() togetherWith fadeOut() },
            ) { title ->
                Text(
                    text = title,
                    style = nameStyle(title, MaterialTheme.typography.titleMedium),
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
                    if (isWarning) {
                        Icon(
                            modifier = Modifier.size(APP_BAR_TITLE_CHEVRON_SIZE).readAs(stringResource(Res.string.song_details_attachments_missing)),
                            painter = painterResource(Res.drawable.ic_warning),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                    } else {
                        AppBarTitleChevron()
                    }
                }
            }
        }
        NameBeforeNote(
            name = {
                // Drawn for every song, blank or not, so that the bar is two lines tall whatever the
                // song says about itself: the whole title block is what the cover beside it is as tall
                // as, and a bar that changed height as the pager moved from a song with an artist to
                // one without would take the lyrics with it.
                AnimatedContent(
                    targetState = song?.artist.orEmpty(),
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                ) { artist ->
                    Text(
                        text = artist,
                        style = nameStyle(artist, MaterialTheme.typography.bodySmall),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            separator = { SongHeaderNoteDot(isVisible = headerKey != null && song?.artist?.isNotBlank() == true) },
            note = { isNameLeftOut ->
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
                        ).joinToString(listSeparator())
                    },
                    leftOutName = { song?.artist?.takeIf { it.isNotBlank() && isNameLeftOut() } },
                )
            },
        )
    }
}
