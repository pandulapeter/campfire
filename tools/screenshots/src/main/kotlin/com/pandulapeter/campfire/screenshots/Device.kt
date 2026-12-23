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

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform

/**
 * A device the shots are taken on: its screen, in pixels, the density the platform draws that screen at, and the system
 * chrome around the app there.
 *
 * The pixel sizes are real devices' screens: the iPhone 17 Pro Max, the iPhone Duo's inner display unfolded and on its
 * side, the 13" iPad Pro, the Pixel 9, and the 14" and 16" MacBook Pros, and for the Android tablets a screen a little
 * narrower than 16:10. The densities are the platforms' own for those screens, which decides how much of the app fits, so
 * the shots show as much of a song as the device would; but the Mac and the PC are drawn larger than their own 2x, since a
 * store shows a computer's screenshot so small that nothing in it could be read otherwise.
 *
 * @property folder The name of the folder the shots are written to.
 */
internal enum class Device(
    val folder: String,
    val platform: ImpersonatedPlatform,
    val widthPx: Int,
    val heightPx: Int,
    val density: Float,
    val chrome: SystemChrome,
    val isInListing: Boolean = true,
) {
    ANDROID_PHONE(
        folder = "Play Store - Android Phone",
        platform = ImpersonatedPlatform.ANDROID,
        widthPx = 1080,
        heightPx = 2424,
        density = 2.625f,
        chrome = SystemChrome.AndroidPhone,
    ),
    ANDROID_SMALL_TABLET(
        folder = "Play Store - Android Small Tablet",
        platform = ImpersonatedPlatform.ANDROID,
        widthPx = 1554,
        heightPx = 2560,
        density = 2f,
        chrome = SystemChrome.AndroidTablet,
    ),
    ANDROID_LARGE_TABLET(
        folder = "Play Store - Android Large Tablet",
        platform = ImpersonatedPlatform.ANDROID,
        widthPx = 2560,
        heightPx = 1554,
        density = 2f,
        chrome = SystemChrome.AndroidTablet,
    ),

    /**
     * The foldables of Google Play's foldable screenshots, at the pixels of its `foldable_1_1` and `foldable_4_3`
     * emulators: a square one and a 4:3 one, both unfolded, and the 4:3 one folded, upright.
     */
    ANDROID_FOLDABLE_SQUARE(
        folder = "Play Store - Android Foldable Square",
        platform = ImpersonatedPlatform.ANDROID,
        widthPx = 2106,
        heightPx = 2106,
        density = 2.625f,
        chrome = SystemChrome.AndroidFoldable,
    ),
    ANDROID_FOLDABLE_LANDSCAPE(
        folder = "Play Store - Android Foldable Landscape",
        platform = ImpersonatedPlatform.ANDROID,
        widthPx = 2688,
        heightPx = 2016,
        density = 2.625f,
        chrome = SystemChrome.AndroidFoldable,
    ),
    ANDROID_FOLDABLE_FOLDED(
        folder = "Play Store - Android Foldable Folded",
        platform = ImpersonatedPlatform.ANDROID,
        widthPx = 1260,
        heightPx = 2016,
        density = 2.625f,
        chrome = SystemChrome.AndroidPhone,
    ),
    CHROMEBOOK(
        folder = "Play Store - Chromebook",
        platform = ImpersonatedPlatform.ANDROID,
        widthPx = 3024,
        heightPx = 1964,
        density = 2f,
        chrome = SystemChrome.ChromeOs,
    ),
    IPHONE(
        folder = "App Store - iPhone",
        platform = ImpersonatedPlatform.IOS,
        widthPx = 1320,
        heightPx = 2868,
        density = 3f,
        chrome = SystemChrome.IPhone,
    ),

    /**
     * The iPhone Duo opened into its inner display and held on its side: 951 by 669 points at the iPhone's 3x, with the
     * status bar in a strip along its trailing edge rather than across its top.
     */
    IPHONE_DUO(
        folder = "App Store - iPhone Duo",
        platform = ImpersonatedPlatform.IOS,
        widthPx = 2853,
        heightPx = 2007,
        density = 3f,
        chrome = SystemChrome.IPhoneDuo,
    ),
    IPAD(
        folder = "App Store - iPad",
        platform = ImpersonatedPlatform.IOS,
        widthPx = 2752,
        heightPx = 2064,
        density = 2f,
        chrome = SystemChrome.IPad,
    ),

    /** The same iPad held upright, for the promotional video, where it stands beside the laptop at its real size. */
    IPAD_PORTRAIT(
        folder = "Promo",
        platform = ImpersonatedPlatform.IOS,
        widthPx = 2064,
        heightPx = 2752,
        density = 2f,
        chrome = SystemChrome.IPad,
        isInListing = false,
    ),
    MAC(
        folder = "Mac App Store - Mac",
        platform = ImpersonatedPlatform.MACOS,
        widthPx = 3456,
        heightPx = 2234,
        density = 2.7f,
        chrome = SystemChrome.MacOs,
    ),

    /** The same Mac with the app in full screen, for the README's banners: the app alone, with no menu bar over it. */
    MAC_FULL_SCREEN(
        folder = "GitHub",
        platform = ImpersonatedPlatform.MACOS,
        widthPx = 3456,
        heightPx = 2234,
        density = 2.7f,
        chrome = SystemChrome.None,
        isInListing = false,
    ),
    WINDOWS(
        folder = "Microsoft Store - Windows",
        platform = ImpersonatedPlatform.WINDOWS,
        widthPx = 3456,
        heightPx = 2234,
        density = 2.7f,
        chrome = SystemChrome.Windows,
    ),

    /**
     * The website's laptop: the Mac app's window and nothing around it, which the page frames itself, at the density
     * that gives a window of a 14" MacBook Pro's screen at its default scaling (about 1512 by 950 points), so a song
     * fills as much of the page as it does in the app maximized there.
     */
    LAPTOP(
        folder = "Website",
        platform = ImpersonatedPlatform.MACOS,
        widthPx = 2000,
        heightPx = 1255,
        density = 1.32f,
        chrome = SystemChrome.None,
        isInListing = false,
    ),

    /**
     * The screen the website's guides show: a phone's width, but only as tall as a guide needs, with no system
     * chrome, so that a picture beside a guide's steps is short, its words are readable, and it is the same size in every
     * language, with nothing cut out of it.
     */
    GUIDE(
        folder = "Website",
        platform = ImpersonatedPlatform.ANDROID,
        widthPx = 800,
        heightPx = 1200,
        density = 2f,
        chrome = SystemChrome.None,
        isInListing = false,
    );

    val isPhone get() = this == ANDROID_PHONE || this == GUIDE || this == ANDROID_FOLDABLE_FOLDED || this == IPHONE

    /** Whether the app has an upright screen too narrow for what a wide one shows side by side. */
    val isUpright get() = widthPx < heightPx

    /** Whether the system chrome drawn around the app is set in Apple's own fonts ([Fonts]), which only a Mac has. */
    val hasAppleChrome get() = chrome != SystemChrome.None && (platform == ImpersonatedPlatform.IOS || platform == ImpersonatedPlatform.MACOS)

    val width: Dp get() = (widthPx / density).dp

    val height: Dp get() = (heightPx / density).dp
}
