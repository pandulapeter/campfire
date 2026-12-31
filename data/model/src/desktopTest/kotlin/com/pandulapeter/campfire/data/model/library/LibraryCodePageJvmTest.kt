/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.library

import java.io.File
import java.nio.charset.Charset
import java.util.Locale
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Songs of real words of every language the app speaks, encoded by the JVM's own tables in the code pages the language was typed in. */
class LibraryCodePageJvmTest {

    @Test
    fun `a song in a language of another script is read in its own code page`() = SCRIPTS.forEach { (language, codePage) ->
        val words = words(language, codePage)
        val misread = SONG_LENGTHS.associateWith { length ->
            (0 until SONGS).count { seed ->
                val song = song(words, length, Random(seed), isInCapitals = seed % 8 == 0)
                song.toByteArray(codePage).decodeLibraryText() != song
            }
        }
        assertTrue(misread.all { (length, count) -> count <= if (length < 20) SONGS / 4 else if (length < 60) SONGS / 100 else 0 }, "$language, wrong of $SONGS by the words in a song: $misread")
    }

    @Test
    fun `a whole lyric with one long line of it in another script is read in the code page of that script`() = SCRIPTS.forEach { (language, codePage) ->
        val words = words(language, codePage)
        val misread = (0 until SONGS).count { seed ->
            val random = Random(seed)
            val song = "{title: Song}\n" + "[Am]Nothing but plain letters [G]here\n".repeat(30) + List(20) { words.random(random) }.joinToString(" ")
            song.toByteArray(codePage).decodeLibraryText() != song
        }
        assertTrue(misread <= SONGS / 50, "$language: $misread of $SONGS")
    }

    @Test
    fun `no song in a Latin language is taken for one in another script`() = (LATIN + NORDIC).forEach { (language, codePages) ->
        codePages.forEach { codePage ->
            val words = if (language in NORDIC) nordicWords(language) else words(language, codePage)
            val accented = words.filter { word -> word.any { it >= '\u0080' } }
            (words + words.map { it.uppercase() }).distinct().forEach { assertNull(it.toByteArray(codePage).scriptCodePage(), "$language: $it") }
            (listOf(1, 2, 3, 5) + SONG_LENGTHS).forEach { length ->
                repeat(SONGS) { seed ->
                    val song = song(if (seed % 2 == 0) words else accented, length, Random(seed), isInCapitals = seed % 8 == 0)
                    assertNull(song.toByteArray(codePage).scriptCodePage(), "$language in $codePage: $song")
                }
            }
        }
    }

    @Test
    fun `no song in a Latin language with its vowels sung and held is taken for one in another script`() = (LATIN + NORDIC).forEach { (language, codePages) ->
        codePages.forEach { codePage ->
            val words = if (language in NORDIC) nordicWords(language) else words(language, codePage)
            val vowels = words.flatMap { it.lowercase().toList() }.distinct().filter { it in ACCENTED_VOWELS }
            repeat(SONGS) { seed ->
                val random = Random(seed)
                val verses = List(random.nextInt(1, 5)) { "[Am]${List(random.nextInt(8)) { words.random(random) }.joinToString(" ")}\n${cries(vowels, random)}" }
                val song = "{title: Song}\n${verses.joinToString("\n")}\n"
                assertNull(song.toByteArray(codePage).scriptCodePage(), "$language in $codePage: $song")
                // The same song in UTF-8, but for one letter pasted from an old file.
                val mixed = (song.toByteArray() + "caf".toByteArray() + 0xE9.toByte()).decodeLibraryText()
                assertTrue(mixed.none { it in OTHER_SCRIPTS }, "$language: $mixed")
            }
        }
    }

    @Test
    fun `the tables are those of the code pages`() = CodePage.entries.forEach { codePage ->
        val script = codePage.script ?: return@forEach
        val charset = Charset.forName(codePage.name.replace("WINDOWS_", "windows-"))
        assertEquals(String(ByteArray(0x80) { (0x80 + it).toByte() }, charset), script.characters, codePage.name)
        (0x80..0xFF).forEach { assertTrue(script.rarityOf(it) in 3..9) }
    }

    /** Lines of [length] words in all, chords before some and inside others, between ChordPro directives. */
    private fun song(words: List<String>, length: Int, random: Random, isInCapitals: Boolean): String {
        val lines = List(length) { words.random(random) }.map { if (isInCapitals) it.uppercase() else it }.map { word ->
            when (random.nextInt(4)) {
                0 -> "[${CHORDS.random(random)}]$word"
                1 -> random.nextInt(word.length + 1).let { "${word.take(it)}[${CHORDS.random(random)}]${word.drop(it)}" }
                else -> word
            }
        }.chunked(6).map { it.joinToString(" ") }
        return "{title: ${lines.first()}}\n{key: Am}\n{start_of_chorus}\n${lines.drop(1).joinToString("\n")}\n{end_of_chorus}\n{c: Repeat 2x}\n"
    }

    /** A line of [vowels] sung: held, one after another, or cut by a chord, in small letters, in capitals, or beginning with one. */
    private fun cries(vowels: List<Char>, random: Random) = List(random.nextInt(1, 9)) {
        val cry = if (random.nextBoolean()) "${vowels.random(random)}".repeat(random.nextInt(1, 7)) else List(random.nextInt(2, 7)) { vowels.random(random) }.joinToString("")
        val cased = when (random.nextInt(3)) {
            0 -> cry.uppercase()
            1 -> cry.replaceFirstChar(Char::uppercaseChar)
            else -> cry
        }
        val sung = if (random.nextInt(4) == 0) "l$cased" else cased
        random.nextInt(sung.length + 1).let { "${sung.take(it)}[${CHORDS.random(random)}]${sung.drop(it)}" }
    }.joinToString(if (random.nextBoolean()) ", " else "-")

    /** The names of the world's languages and countries in [language], which the app is not translated into. */
    private fun nordicWords(language: String): List<String> {
        val locale = Locale.forLanguageTag(language)
        return (Locale.getISOLanguages().map { Locale.forLanguageTag(it).getDisplayLanguage(locale) } + Locale.getISOCountries().map { Locale.Builder().setRegion(it).build().getDisplayCountry(locale) })
            .flatMap { it.split(" ") }.filter { word -> word.isNotEmpty() && word.all { it < '\u0100' } }.distinct().also { words ->
                check(words.count { word -> word.any { it >= '\u0080' } } > 20) { "$language: $words" }
            }
    }

    /** The words of the app's strings in [language] that hold a letter of its own and that [codePage] can write. */
    private fun words(language: String, codePage: Charset): List<String> {
        val strings = File(File(System.getProperty("appStrings")), "values-$language/strings.xml").readText()
        val texts = Regex("<(?:string|item)[^>]*>(.*?)</", RegexOption.DOT_MATCHES_ALL).findAll(strings).map { it.groupValues[1] }
        val encoder = codePage.newEncoder()
        // What each language was typed as where its code page lacks a letter: the Arabic yeh in Persian, the cedillas in Romanian.
        return texts.flatMap { it.replace(Regex("%\\S+|\\\\[nu]\\w*|&\\w+;"), " ").split(Regex("[\\s\\\\]+")) }
            .map { word -> word.map { TYPED_AS[it] ?: it }.joinToString("") }
            .filter { word -> word.any(Char::isLetter) && encoder.canEncode(word) && encoder.canEncode(word.uppercase()) }
            .filter { word -> language !in SCRIPTS || word.none { it in 'a'..'z' || it in 'A'..'Z' } }
            .distinct().toList().also { check(it.size > 500) { "$language: ${it.size}" } }
    }

    private companion object {
        const val SONGS = 2_000
        val SONG_LENGTHS = listOf(8, 20, 60, 250)
        val CHORDS = listOf("Am", "G", "C", "F#m7", "D/F#", "Bb", "Esus4")
        val TYPED_AS = mapOf('ی' to 'ي', 'ș' to 'ş', 'ț' to 'ţ', 'Ș' to 'Ş', 'Ț' to 'Ţ')
        val SCRIPTS = mapOf("uk" to 1251, "el" to 1253, "he" to 1255, "fa" to 1256).mapValues { Charset.forName("windows-${it.value}") }
        val WESTERN = listOf("windows-1252", "ISO-8859-1").map(Charset::forName)
        val CENTRAL = listOf("windows-1250", "ISO-8859-2").map(Charset::forName)
        val LATIN = listOf("de", "es", "fr", "it", "pt", "nl").associateWith { WESTERN } + listOf("hu", "ro", "pl", "cs", "sk").associateWith { CENTRAL }
        val NORDIC = listOf("sv", "da", "nb", "fi", "is").associateWith { WESTERN }
        const val ACCENTED_VOWELS = "áàâäãåæéèêëęěíìîïóòôöõøőúùûüűůýÿăą"
        val OTHER_SCRIPTS = '\u0370'..'\u06FF'
    }
}
