/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import com.pandulapeter.campfire.screenshots.Composition.Background
import com.pandulapeter.campfire.screenshots.Composition.Caption
import com.pandulapeter.campfire.screenshots.Composition.Logo
import com.pandulapeter.campfire.screenshots.Composition.Output
import com.pandulapeter.campfire.screenshots.Composition.Screen

/**
 * Every [Composition], laid out as the owner arranged them by hand: each device has a box, tilt included, and its frame
 * is as large as fits it. A screen's slot is its
 * place in its [Banner]'s slots, and the elements are listed back to front.
 */
internal val compositions: List<Composition> = listOf(
    *readmeCompositions.toTypedArray(),
    // The Play Store's feature graphic: the library and a song on the Android phone, beside the mark.
    Composition(
        widthPx = 1024,
        heightPx = 500,
        background = Background.LINEAR,
        banner = "Play Store - Banner",
        elements = listOf(
            Screen(slot = 0, kind = FrameKind.PHONE, x = 328, y = 40, width = 399, height = 843, rotation = -12.25f),
            Logo(x = 49, y = 308, width = 154, height = 154),
            Screen(slot = 1, kind = FrameKind.PHONE, x = 612, y = 7, width = 399, height = 843),
        ),
        output = Output("google-play/{language}/feature-graphic.png"),
    ),
    Composition(
        widthPx = 512,
        heightPx = 512,
        background = Background.LINEAR,
        elements = listOf(Logo(x = 63, y = 63, width = 385, height = 385)),
        output = Output("google-play/icon.png", hasAlpha = true),
    ),
    // Apple's product page header (21:9) and search results image (3:2), for iOS 27 and later.
    Composition(
        widthPx = 3840,
        heightPx = 1646,
        background = Background.RADIAL_PURPLE,
        banner = "App Store - Header",
        elements = listOf(
            Screen(slot = 1, kind = FrameKind.LAPTOP, x = 845, y = -47, width = 2150, height = 1417),
            Screen(slot = 0, kind = FrameKind.TABLET, x = 380, y = 511, width = 1350, height = 1035),
            Screen(slot = 2, kind = FrameKind.PHONE, x = 2762, y = 437, width = 580, height = 1184),
        ),
        output = Output("app-store/{language}/header.png"),
    ),
    Composition(
        widthPx = 3840,
        heightPx = 2560,
        background = Background.RADIAL_PURPLE,
        banner = "App Store - Search results",
        elements = listOf(
            Screen(slot = 1, kind = FrameKind.PHONE, x = 2640, y = 480, width = 1000, height = 2041),
            Screen(slot = 0, kind = FrameKind.TABLET, x = 250, y = 440, width = 2700, height = 2070),
            Caption(textId = "search-results", size = 140, x = 120, y = 80, width = 3600, height = 260),
        ),
        output = Output("app-store/{language}/search-results.png"),
    ),
    // Microsoft's poster and box art: the mark alone, and the same in every language, but Partner Center keeps the images
    // per listing, so each listing is handed its own copy.
    Composition(
        widthPx = 1440,
        heightPx = 2160,
        background = Background.LINEAR,
        elements = listOf(Logo(x = 358, y = 691, width = 724, height = 779)),
        output = Output("microsoft-store/{language}/poster-art.png"),
    ),
    Composition(
        widthPx = 2160,
        heightPx = 2160,
        background = Background.LINEAR,
        elements = listOf(Logo(x = 578, y = 578, width = 1003, height = 1003)),
        output = Output("microsoft-store/{language}/box-art.png"),
    ),
    // The website's link preview, which the website-screenshots skill turns into its og-image.jpg.
    Composition(
        widthPx = 1200,
        heightPx = 630,
        background = Background.LINEAR,
        banner = "Website - Link preview",
        elements = listOf(
            Screen(slot = 0, kind = FrameKind.LAPTOP, x = 169, y = 88, width = 1018, height = 671),
            Logo(x = 23, y = 420, width = 181, height = 181),
            Screen(slot = 1, kind = FrameKind.PHONE, x = 768, y = 35, width = 466, height = 951, rotation = 9.1f),
        ),
        output = Output("link-preview.png"),
    ),
)

/**
 * The README's two images, each in the dark and the light theme, on the link preview's gradient and at twice the width GitHub
 * shows them at: the hero, whose iPad and iPhone cover the lower corners of the laptop, and the phones over the
 * features, which run off the lower edge so that their screens are larger.
 */
private val readmeCompositions
    get() = listOf("dark", "light").flatMap { theme ->
        listOf(
            Composition(
                widthPx = 1660,
                heightPx = 980,
                background = Background.LINEAR,
                banner = "GitHub - Hero $theme",
                elements = listOf(
                    Screen(slot = 0, kind = FrameKind.LAPTOP, x = 406, y = 24, width = 1180, height = 780),
                    Screen(slot = 1, kind = FrameKind.TABLET, x = 50, y = 250, width = 890, height = 690),
                    Screen(slot = 2, kind = FrameKind.PHONE, x = 1330, y = 380, width = 270, height = 560),
                ),
                output = Output("hero-$theme.webp", isReadme = true),
                cornerRadius = README_CORNER_RADIUS,
            ),
            Composition(
                widthPx = 1660,
                heightPx = 760,
                background = Background.LINEAR,
                banner = "GitHub - Features $theme",
                // A box taller than the canvas is centered over its place, so this y puts the phones' tops at 50.
                elements = (0..2).map { slot -> Screen(slot = slot, kind = FrameKind.PHONE, x = 70 + slot * 530, y = 160, width = 460, height = 980) },
                output = Output("features-$theme.webp", isReadme = true),
                cornerRadius = README_CORNER_RADIUS,
            ),
        )
    }

private const val README_CORNER_RADIUS = 40
