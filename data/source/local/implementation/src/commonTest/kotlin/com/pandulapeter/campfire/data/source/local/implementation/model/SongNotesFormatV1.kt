/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.model

/** A notes document as the first version to have them writes it. Frozen: never edited, whatever later versions write. */
internal object SongNotesFormatV1 {

    const val FILE_NAME = "3c0a5f1de4b27a9860c1d2e3f405162738495a6b7c8d9eaf0b1c2d3e4f506172.notes.json"

    val DOCUMENT = """
        {
            "version": 1,
            "song": "the_animals-house_of_the_rising_sun.cho",
            "title": "House of the Rising Sun",
            "artist": "The Animals",
            "bases": {
                "0011223344556677": "{title: House of the Rising Sun}\n\nThere [Am]is a \"house\" in [C]New Orleans\n"
            },
            "items": [
                {
                    "id": "a1",
                    "base": "0011223344556677",
                    "line": 2,
                    "stroke": "tool=\"pen\" color=\"red\" at=\"6\" path=\"0 -40 12 3 40 -8\""
                },
                {
                    "id": "b2",
                    "base": "0011223344556677",
                    "line": 2,
                    "note": "Wait for the drums"
                },
                {
                    "id": "c3",
                    "note": "Ask Anna for the intro"
                },
                {
                    "id": "d4",
                    "base": "0011223344556677",
                    "line": 2,
                    "picture": "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08.jpg",
                    "width": "50%"
                }
            ],
            "removed": [
                "e5",
                "f6"
            ]
        }
    """.trimIndent()
}
