/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.songCard

import com.pandulapeter.campfire.data.model.follow.FollowedMark
import com.pandulapeter.campfire.presentation.ui.components.SearchableText
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import com.pandulapeter.campfire.presentation.ui.components.labels.LabelsOnEverySong
import com.pandulapeter.campfire.presentation.ui.components.actions.SongActions
import com.pandulapeter.campfire.presentation.ui.components.labels.IconLabelMark
import com.pandulapeter.campfire.presentation.ui.components.labels.SongLabels
import com.pandulapeter.campfire.presentation.ui.components.labels.SongLinkMarks
import com.pandulapeter.campfire.presentation.ui.components.appBar.searchTravelSpec
import com.pandulapeter.campfire.presentation.ui.components.list.onContextClick
import com.pandulapeter.campfire.presentation.ui.components.AnimatedVisibilityOnChange
import com.pandulapeter.campfire.presentation.localization.textResource
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.ChordProDuration
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.domain.api.library.SongFilter
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_tempo
import com.pandulapeter.campfire.presentation.resources.songs_tempo_and_time
import com.pandulapeter.campfire.presentation.resources.songs_key
import com.pandulapeter.campfire.presentation.resources.songs_lyrics_only
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.mapper.timeSignatureOrDefault
import com.pandulapeter.campfire.presentation.ui.platform.isDesktopPlatform
import kotlin.time.Duration
import androidx.compose.animation.togetherWith
import com.pandulapeter.campfire.presentation.ui.components.AnimatedContentOnChange

/**
 * @param index The song's zero-based place in the setlist it is listed in, drawn one-based in a column in front of the
 *   cover ([SongCardNumber]) as wide as [indexDigits] digits, the most a number of that setlist has. Null on the screens where a song is not in an order of anyone's making and a number would only claim it was.
 * @param key The key the song sounds in where it is listed, the transposition and the capo of that listing applied,
 *   which is a different key in every setlist that plays it differently (`SongRenderer.renderKey`), drawn first on
 *   the line under the artist. Null for a file that declares none.
 * @param tempo The tempo the song is played at where it is listed, the override of that listing applied. Null where
 *   neither the file nor an override names one, since the metronome's default says nothing about this song.
 * @param shouldShowChords False with the Chords switch off, where the row says nothing about chords at all: not the
 *   key, and not the "Lyrics only" marker either, which only tells this song from the others while the others are
 *   showing chords.
 * @param lyricsExcerpt The words a search found the song by, where its name is not what it was found by. Drawn in place of
 *   the key, the tempo, and the duration, so that the card keeps its height and says why it is listed.
 * @param duration The song's duration, where the list's cards show it (`SongCardOptions`), even with the
 *   chords switched off.
 * @param isShared Whether the song is shared as a link of its own, which a mark before its title says ([SongLinkMarks]).
 * @param followedMark What a song of a followed link is marked with, in the same place. Neither is given inside a setlist,
 *   whose header carries the mark for its songs.
 * @param labelsOnEverySong The tags and languages the row leaves off, because every song in the library carries
 *   them and a label that is on every row tells the reader nothing about this one.
 * @param isArtistShown False on a card filed under a header that names its artist already, the songs list sorted by artist,
 *   where the artist on every card would only repeat it. The artist is still drawn where nothing else is left under the
 *   title, since a card losing its only line under it would change height, and it is still read out, since a screen reader
 *   moving from card to card never hears the header again.
 * @param shouldShowLabels False inside a setlist, which lists the songs somebody wrote down rather than a view of the
 *   library that a tag or a language could narrow, so neither says anything there about why the song is in it.
 * @param placeNote What is written on the song's place in the setlist it is listed in, drawn where the labels are elsewhere.
 * @param songFilter What the song list is filtered by, whose pills are drawn selected.
 * @param painters The labels' icons, shared by every card of the list ([SongCardPainters]); null builds the card's own.
 * @param onTagClicked Toggles a tag in the song list's filter, exactly as its chip in the filters does. Null, together
 *   with [onLanguageClicked], leaves the pills to be read only.
 * @param onLanguageClicked The same for a language.
 * @param onContextClick A shortcut to the row's overflow menu: a mouse's right click wherever there is a mouse, and a
 *   long press on the touch platforms, where holding a row is a natural way to ask what can be done to it.
 * @param cardPadding The card's space from the edges of its grid cell, adjusted for inner columns in wide grids.
 * @param containerColor The card color, raised while the row is dragged ([draggedListItemContainerColor]).
 * @param coverArtUrl The song's cover, drawn as a thumbnail at the start of the card, in front of the text rather than
 *   behind it, so that a row is told apart at a glance without anything being written over the image. Null where the
 *   song names none or covers are turned off.
 * @param actions The trailing content of the row, which is the overflow button of the song's actions
 *   ([SongActions]).
 * @param toggleableState Whether the song is ticked, where the card is one of a selection; null elsewhere. A ticked card
 *   is a checkbox to a screen reader, and the state is set on the node the card's click merges its text into, since a
 *   checkbox around that node would be read without a label and the card without its state.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongListItem(
    modifier: Modifier = Modifier,
    song: Song,
    index: Int? = null,
    indexDigits: Int = 1,
    key: String? = null,
    tempo: Int? = null,
    lyricsExcerpt: String? = null,
    shouldShowChords: Boolean = true,
    duration: Duration? = null,
    isShared: Boolean = false,
    followedMark: FollowedMark? = null,
    labelsOnEverySong: LabelsOnEverySong,
    isArtistShown: Boolean = true,
    shouldShowLabels: Boolean = true,
    placeNote: String = "",
    songFilter: SongFilter = SongFilter(),
    painters: SongCardPainters? = null,
    onTagClicked: ((String) -> Unit)? = null,
    onLanguageClicked: ((String) -> Unit)? = null,
    cardPadding: PaddingValues = PaddingValues(horizontal = SONG_CARD_OUTER_PADDING, vertical = SONG_CARD_VERTICAL_PADDING),
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    shadowElevation: Dp = 0.dp,
    coverArtUrl: String? = null,
    onClick: () -> Unit,
    onContextClick: (() -> Unit)? = null,
    toggleableState: ToggleableState? = null,
    actions: (@Composable () -> Unit)? = null,
) {
    val displayedDuration = duration?.let(ChordProDuration::format)
    // Worked out before the row is laid out rather than inside it, because it is also one of the things that decide
    // whether the row has a line under the title at all: a song written in the app carries no artist, no language and no tag,
    // and its key is then the only thing there is to put under the title.
    val note = chordsNoteOf(song = song, key = key).takeIf { shouldShowChords }
    val timeSignature = song.timeSignatureOrDefault.takeUnless { it == TimeSignature.COMMON_TIME }
    val tempoNote = tempo?.let { tempoNoteOf(tempo = it, timeSignature = timeSignature) }
    // Only a narrow window's cards run out of room for the time signature, and a card there composes both.
    val shortTempoNote = tempo?.takeIf { timeSignature != null && isNarrowSongCardWindow }?.let { tempoNoteOf(tempo = it, timeSignature = null) }
    val hasDetails = lyricsExcerpt != null || note != null || tempoNote != null || displayedDuration != null
    val hasArtist = song.artist.isNotBlank()
    val isArtistDrawn = hasArtist && (isArtistShown || !hasDetails)
    // Remembered, so that a row composed again with the same song hands the same lists on and the labels under it skip.
    val languages = remember(song.languages, labelsOnEverySong, shouldShowLabels) {
        if (shouldShowLabels) song.languages.filterNot { it in labelsOnEverySong.languages } else emptyList()
    }
    val tags = remember(song.tags, labelsOnEverySong, shouldShowLabels) {
        if (shouldShowLabels) song.tags.filterNot { it.lowercase() in labelsOnEverySong.tags } else emptyList()
    }
    Surface(
        modifier = modifier.fillMaxWidth().padding(cardPadding),
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        shadowElevation = shadowElevation,
    ) {
        CenteredSongCardContent(
            modifier = Modifier
                .onContextClick(onContextClick)
                .combinedClickable(onClick = onClick, onLongClick = onContextClick.takeUnless { isDesktopPlatform })
                .then(remember(toggleableState) { selectionSemanticsOf(toggleableState) }),
            number = index?.plus(1),
            numberDigits = indexDigits,
            coverArtUrl = coverArtUrl,
            actions = actions,
            headlineContent = {
                ListItemHeadline(
                    title = song.title,
                    marks = { SongLinkMarks(isShared = isShared, followedMark = followedMark) },
                )
            },
            supportingContent = if (!hasArtist) null else ({ SongCardArtist(artist = song.artist, isDrawn = isArtistDrawn) }),
            detailsContent = if (!hasDetails) null else {
                {
                    AnimatedContentOnChange(targetState = lyricsExcerpt, transitionSpec = { fadeIn() togetherWith fadeOut() }) { excerpt ->
                        if (excerpt != null) {
                            SongCardLyrics(excerpt)
                        } else {
                            SongCardDetails(
                                note = note,
                                tempo = tempoNote,
                                shortTempo = shortTempoNote,
                                duration = displayedDuration,
                            )
                        }
                    }
                }
            },
            isThreeLine = isArtistDrawn && hasDetails,
            labelsContent = if (placeNote.isNotBlank()) {
                { SongCardPlaceNote(placeNote) }
            } else if (languages.isEmpty() && tags.isEmpty()) {
                null
            } else {
                {
                    SongLabels(
                        tags = tags,
                        languages = languages,
                        fadeColor = containerColor,
                        selectedTags = songFilter.selectedTags,
                        selectedLanguages = songFilter.selectedLanguages,
                        onTagClicked = onTagClicked,
                        onLanguageClicked = onLanguageClicked,
                        painters = painters,
                    )
                }
            },
        )
    }
}

/**
 * The artist on the line under a card's title. The artist and the values each get a line of their own beside the cover:
 * the artist is cut short by nothing but the card's width, and the values, which are short, never take letters off it.
 * Songs written in the app need no artist, and an empty line would just make the row taller. Nothing here shares the
 * title's line: a title is the longest thing on the row and the one that must never be pushed out of sight. The
 * languages and tags go under all of them, since a row of those is as long as somebody chose to make it.
 *
 * @param isDrawn False under an artist header that names it already ([SongListItem]'s `isArtistShown`).
 */
@Composable
private fun SongCardArtist(
    artist: String,
    isDrawn: Boolean,
) {
    // Faded and closed up rather than dropped, since switching the sort or opening the search, which takes
    // the headers away, is what hides and shows it. The fade trails the room opening and leads the room
    // closing, so the text is never squeezed while it is still visible. The room moves on the search's
    // spring, as the rest of the card's height does ([CenteredSongCardContent]).
    AnimatedVisibilityOnChange(
        visible = isDrawn,
        enter = fadeIn(tween(durationMillis = 220, delayMillis = 100)) +
            expandVertically(searchTravelSpec(visibilityThreshold = IntSize.VisibilityThreshold)),
        exit = fadeOut(tween(durationMillis = 100)) +
            shrinkVertically(searchTravelSpec(visibilityThreshold = IntSize.VisibilityThreshold)),
    ) {
        SearchableText(
            text = artist,
            style = nameStyle(artist),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    if (!isDrawn) {
        Box(modifier = Modifier.semantics { text = AnnotatedString(artist) })
    }
}

/** What the details line says about the song's chords: the [key] they sound in, or that it has neither chords nor a tune; null where it names no key. */
@Composable
private fun chordsNoteOf(song: Song, key: String?) = when {
    !song.isTransposable -> SongListItemNote(
        text = stringResource(Res.string.songs_lyrics_only),
        isEmphasized = false,
    )

    !key.isNullOrBlank() -> SongListItemNote(
        text = key,
        isEmphasized = true,
        description = textResource(Res.string.songs_key, key),
    )

    else -> null
}

/** The line of the lyrics a search found the song by, in the style of the details it stands in place of. */
@Composable
private fun SongCardLyrics(excerpt: String) = SearchableText(
    text = excerpt,
    style = nameStyle(excerpt, MaterialTheme.typography.labelMedium),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
)

/**
 * The tempo a song is played at, as a number of its own rather than a second emphasized value next to the key: the key
 * is the one thing a player has to find on a card at a glance, and a second accent colored item beside it halves that.
 * It keeps the duration's muted color, since the two are what a set is timed by.
 * The time signature comes with it, since the metronome the mark draws is set by both, and is the file's own, which
 * no listing overrides. Common time is left off: it is what most songs are in, and on every card it would only take
 * letters off the artist.
 */
@Composable
private fun tempoNoteOf(tempo: Int, timeSignature: TimeSignature?) = SongListItemNote(
    text = if (timeSignature == null) {
        stringResource(Res.string.song_details_tempo, tempo.toString())
    } else {
        stringResource(Res.string.songs_tempo_and_time, tempo.toString(), timeSignature.toString())
    },
    isEmphasized = false,
    mark = IconLabelMark.TEMPO,
)

/**
 * A card of the selection mode as a checkbox to a screen reader, or nothing for [toggleableState] null. Remembered by
 * the caller, since the semantics lambda is a new one on every pass, which would make the modifier unequal and have
 * every visible card composed again on every tick of the selection mode.
 */
private fun selectionSemanticsOf(toggleableState: ToggleableState?) = if (toggleableState == null) {
    Modifier
} else {
    Modifier.semantics {
        role = Role.Checkbox
        this.toggleableState = toggleableState
    }
}

/**
 * The container color of a row that can be dragged: the card, tinted for as long as it is off the list.
 *
 * A progress value instead of an animated color, so that the row follows the color scheme immediately while it
 * is animating between the light and the dark theme (a color animation would chase it and trail behind). It is
 * asked for by the list whose rows are dragged rather than worked out by every [SongListItem], because the
 * animation behind it is a coroutine that runs for as long as the row is composed, and the song list has
 * thousands of rows and no drag.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun draggedListItemContainerColor(isBeingDragged: Boolean): Color {
    val dragProgress by animateFloatAsState(
        if (isBeingDragged) 1f else 0f,
        MaterialTheme.motionScheme.defaultEffectsSpec(),
    )
    return lerp(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.colorScheme.surfaceContainerHigh, dragProgress)
}
