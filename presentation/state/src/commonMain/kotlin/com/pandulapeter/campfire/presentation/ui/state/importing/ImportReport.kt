/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.importing

import com.pandulapeter.campfire.data.model.importing.ImportChoices
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.data.model.importing.ImportResult
import com.pandulapeter.campfire.data.model.importing.sharedLinkChoices
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import kotlin.uuid.Uuid

/**
 * What [CampfireDestination.ImportReport] shows, see `ImportReportState.importReport`: the stages of one import the user
 * started, in the order it goes through them, each replacing the one before it in place.
 */
sealed interface ImportReport {

    /**
     * The files being read and compared, or the address being downloaded; [sourceName] names what is read, if anything,
     * and [sourceCount] says how many files were picked, which the subtitle counts once there is more than one.
     * [isText] where it is a text pasted, dropped, or shared as a new song, which the title names as one.
     */
    data class Loading(val sourceName: String?, val sourceCount: Int = 1, val isText: Boolean = false) : ImportReport

    /**
     * Why nothing could be read, which `ImportController.retryImport` asks again about; the source as [Loading] has it,
     * and [neededBytes] the free space an [ImportFailure.NO_SPACE] import needs, where that is known. Not [canRetry]
     * where nothing is left to read again: an archive that arrived could not be received whole, and the stream or the
     * grant it was read through is gone, so the user has to bring it again; nor for an [ImportFailure.WRAPPED_ARCHIVE],
     * which reading again could only refuse again (the screen offers Done instead). [pageAddress] is the page a shared or
     * pasted address named, where that is what was not read, for the screen to offer bringing it over from the browser.
     */
    data class Failed(
        val reason: ImportFailure,
        val sourceName: String?,
        val sourceCount: Int = 1,
        val neededBytes: Long? = null,
        val canRetry: Boolean = true,
        val pageAddress: String? = null,
    ) : ImportReport

    /**
     * Everything the files hold, each entry ticked or not and each name already taken given its choice, see
     * `ImportController.confirmImport`. The choices live here rather than on the screen, so that a screen composed
     * again (an Android activity recreated under it) keeps every tick. [isDemoLibrary] is the app's own demo library,
     * which the subtitle names as such rather than by the bundled files it is read from. [sharedLinkTitle] is the title
     * a shared link carried, set only for the import of one, which the subtitle falls back on (see [subtitleName]).
     * [sharedLinkUpdateCount] is how many of its names already taken started on Replace, being files an earlier import
     * of the same link wrote on this device (see `sharedLinkChoices`), which a line under the counts explains.
     * [followableLink] is the link the review is of while it is of nothing else, which could be followed instead.
     * [isText] as [Loading] has it, whose review names no source either.
     * [isSongPreview] is a batch that is one song and nothing else, shown as the preview of that song in place of the
     * import screen (`ImportPreview.singleSong`) until another batch joins it. [id] stays the same through every change
     * made to the review in place (its choices, a batch joining it), so that a preview names the review it was opened
     * over (`ImportPreview.reviewId`) and is not drawn over another one.
     */
    data class Review(
        val plan: ImportPlan,
        val choices: ImportChoices,
        val isDemoLibrary: Boolean,
        val sharedLinkTitle: String? = null,
        val sharedLinkUpdateCount: Int = 0,
        val followableLink: SharedLink.CloudCopy? = null,
        val isText: Boolean = false,
        val isSongPreview: Boolean = false,
        val id: String = Uuid.random().toString(),
    ) : ImportReport {

        val isSharedLink get() = sharedLinkTitle != null

        /**
         * How many files the review is of, those it skips included: the subtitle counts them once there is more than
         * one, since a list of their names soon says less than the number does.
         */
        val sourceCount get() = plan.sourceNames.size

        /**
         * What the review is of, for the subtitle, where it is one file. A shared link's download is named after a random
         * id, so it is named by the setlist it holds, or its one song, as the zip says now, and only then by the title the
         * link carried.
         */
        val subtitleName
            get() = if (sourceCount > 1 || isText) {
                null
            } else if (isSharedLink) {
                plan.setlists.firstOrNull()?.setlist?.title?.takeIf { it.isNotBlank() }
                    ?: plan.songs.singleOrNull()?.title?.takeIf { it.isNotBlank() }
                    ?: sharedLinkTitle?.takeIf { it.isNotBlank() }
            } else {
                plan.sourceNames.singleOrNull()
            }
    }

    /** The choices being carried out, with `ImportController.importProgress` saying how far. */
    data object Importing : ImportReport

    /** What the import came to; null for one that failed before it could say. */
    data class Finished(val result: ImportResult?) : ImportReport
}

/**
 * What the one thing about to be reviewed is called, for the onboarding it waits behind to name it: null for several
 * files, for a text, which has no name, and for a report with nothing left to open.
 */
val ImportReport.waitingName: String?
    get() = when (this) {
        is ImportReport.Loading -> sourceName?.takeIf { sourceCount == 1 && !isText && it.isNotBlank() }
        is ImportReport.Review -> subtitleName?.takeUnless { isDemoLibrary || it.isBlank() }
        is ImportReport.Failed, ImportReport.Importing, is ImportReport.Finished -> null
    }

/**
 * Whether the import screen draws a progress line of its own while it shows this stage: reading the files
 * ([ImportReport.Loading]) or writing them ([ImportReport.Importing]), the two stages it gives `ImportLoadingContent`. The
 * window's bar stays down meanwhile (`workProgress`'s `isProgressOnScreen`), so that it never shows two at once.
 */
val ImportReport?.drawsItsOwnProgress get() = this is ImportReport.Loading || this == ImportReport.Importing

/** Why [ImportReport.Failed] has nothing to review. */
enum class ImportFailure {
    /** The host could not be reached, did not answer in time, or was busy; worth asking again a minute later. */
    UNREACHABLE,

    /** The address answered that there is nothing there. */
    NOT_FOUND,

    /** The file is larger than an import reads. */
    TOO_LARGE,

    /** The files were in hand, and could not be read. */
    UNREADABLE,

    /**
     * A shared link's download was refused (any 4xx: stopped, revoked, or deleted) or was not a zip (a page in its place),
     * which asking again does not change.
     */
    LINK_GONE,

    /** A shared link's download got no answer, or a server error; worth asking again a minute later. */
    LINK_UNREACHABLE,

    /**
     * The device has no room for what the import stages, which `ImportReport.Failed.neededBytes` names where it is known;
     * worth trying again once the user has made room.
     */
    NO_SPACE,

    /**
     * An archive larger than 4 GB written without the ZIP64 records that format needs past that size (macOS Archive
     * Utility, some Windows tools), so its offsets have wrapped around: never recovered, the user zips it again.
     */
    WRAPPED_ARCHIVE,

    /**
     * The platform stopped keeping the app working while the import was read in the background (`ImportWork.interrupt`):
     * nothing was imported, and trying again reads the same files again.
     */
    INTERRUPTED,

    /**
     * A page shared or pasted by its address was read on the device and held no song: a bot check, an empty or error
     * page, or one the page model finds no song on. Trying again changes nothing; the user can open it in the browser and
     * bring the page itself instead.
     */
    PAGE_NOT_READ,

    /**
     * A page shared or pasted by its address never arrived: no network, its host not found or not answering, or nothing
     * of it drawn in the time a read is given. Worth trying again once the connection is back.
     */
    PAGE_UNREACHABLE,
}

/**
 * The result with every library file it names passed through [fileName]: the new name of a file that was renamed, or
 * null for one that was deleted, which then leaves the result. Only the names of songs and setlists the import put in
 * the library are touched; what it left out never became a library file, so nothing the library does can change it.
 */
fun ImportResult.followingLibraryFileNames(fileName: (String) -> String?) = copy(
    importedSongFileNames = importedSongFileNames.mapNotNull(fileName),
    importedSetlistFileNames = importedSetlistFileNames.mapNotNull(fileName),
    duplicateFileNames = duplicateFileNames.mapNotNull(fileName),
    convertedSongFileNames = convertedSongFileNames.mapNotNull(fileName),
    songsWithFilesLeftOut = songsWithFilesLeftOut.mapNotNull { song -> fileName(song.fileName)?.let { song.copy(fileName = it) } },
)

/**
 * The review of [plan], this batch's, the names an earlier import of the same shared link wrote ([recorded]) on Replace.
 *
 * Opening a shared link again is how its recipient updates, and Keep both would leave a numbered copy of every changed
 * song each time. Only the names this link wrote here before are its to update, though: any other taken name may be the
 * recipient's own song, which a stranger's link must not start on Replace.
 */
internal fun ImportRequest.reviewOf(plan: ImportPlan, recorded: Set<String>?, sharedLinkTitle: String?, isSongPreview: Boolean): ImportReport.Review {
    val choices = recorded?.let { sharedLinkChoices(plan, it) } ?: ImportChoices()
    return ImportReport.Review(
        plan = plan,
        choices = choices,
        isDemoLibrary = isDemoLibrary,
        sharedLinkTitle = sharedLinkTitle,
        sharedLinkUpdateCount = choices.conflictResolutions.size,
        followableLink = followableLink,
        isText = isText,
        isSongPreview = isSongPreview,
    )
}
