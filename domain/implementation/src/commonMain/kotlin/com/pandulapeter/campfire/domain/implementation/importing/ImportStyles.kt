/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.importing

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.style.LibraryStyle
import com.pandulapeter.campfire.data.model.importing.ImportChoices
import com.pandulapeter.campfire.data.model.importing.ImportConflictResolution
import com.pandulapeter.campfire.data.model.importing.ImportEntryKey
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.data.model.importing.ImportResult
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.repository.api.StyleRepository
import kotlinx.coroutines.CancellationException
import org.koin.core.annotation.Factory

/**
 * The styles of a plan written after its songs and setlists ([ImportFilesUseCase]), by the same rules: an identical
 * style is disregarded, an unticked one left alone, only [ImportConflictResolution.REPLACE] writes over a library
 * style, and the first failure stops the writing, what was written before it kept and adopted. Nothing points at a
 * style, so nothing written before it depends on where one ends up.
 */
@Factory
internal class ImportStyles(
    private val styleRepository: StyleRepository,
    private val logger: Logger,
) {

    suspend operator fun invoke(plan: ImportPlan, choices: ImportChoices, result: ImportResult): ImportResult {
        if (plan.styles.isEmpty()) return result
        val chosen = plan.styles.filterIndexed { index, entry -> entry.status != ImportPlan.Status.IDENTICAL && choices.isChosen(keyOf(index)) }
        if (result.isFailed) return result.copy(unprocessedFileNames = result.unprocessedFileNames + chosen.map { it.sourceFileName })
        val written = mutableListOf<LibraryStyle>()
        val duplicates = mutableListOf<String>()
        val leftOut = mutableListOf<String>()
        var failure: ImportResult? = null
        for ((index, entry) in plan.styles.withIndex()) {
            val key = keyOf(index)
            when {
                entry.status == ImportPlan.Status.IDENTICAL -> if (entry.fileName !in duplicates) duplicates += entry.fileName
                !choices.isChosen(key) -> leftOut += entry.sourceFileName
                else -> try {
                    // Never a file this import has written: a library style deleted since the review leaves its name to be
                    // taken by another style of the batch.
                    val shouldReplace = entry.status == ImportPlan.Status.CONFLICTING && choices.resolutionOf(key) == ImportConflictResolution.REPLACE &&
                        written.none { LibraryFiles.isSameLibraryName(it.fileName, entry.fileName) }
                    written += styleRepository.importStyle(entry.style.copy(fileName = entry.fileName), shouldReplace = shouldReplace)
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: Exception) {
                    logger.log("Import: could not write a style: ${exception.message}")
                    val remaining = chosen.dropWhile { it !== entry }
                    failure = result.copy(
                        failure = ImportResult.Failure.of(exception),
                        failedFileNames = listOf(entry.sourceFileName),
                        unprocessedFileNames = remaining.drop(1).map { it.sourceFileName },
                    )
                    break
                }
            }
        }
        styleRepository.adoptImported(written)
        return (failure ?: result).copy(
            importedStyleFileNames = written.map { it.fileName },
            duplicateFileNames = result.duplicateFileNames + duplicates,
            leftOutFileNames = result.leftOutFileNames + leftOut,
        )
    }

    private fun keyOf(index: Int) = ImportEntryKey(ImportEntryKey.Kind.STYLE, index)
}
