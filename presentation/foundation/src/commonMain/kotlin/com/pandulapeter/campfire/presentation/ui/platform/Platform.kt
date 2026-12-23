/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Dp

/**
 * True on platforms driven by a pointer rather than touch, where holding a song row opens nothing: the long press
 * that opens the row's overflow menu is a touch gesture, and the button and the right click that open the same menu are
 * one click away.
 * It is also what the interface scale is decided by (see `interfaceScale`).
 */
expect val isDesktopPlatform: Boolean

/**
 * Whether the app's own launch screen is the whole of the startup the user watches, from the first frame the window
 * paints to the app: true only in the desktop application. Android and the web put a startup screen of their own over
 * it (the system splash, the page's loading screen) and iOS shows its storyboard first, so there the launch screen's
 * exit is never watched and is kept short. Not [isDesktopPlatform], which on the web says which input the page is
 * used with rather than what is on screen before it.
 */
expect val isLaunchScreenWholeStartup: Boolean

/**
 * Whether a startup screen of the platform's own stays over the app until `onAppReady` - the Android activity's
 * pre-draw gate, the web page's loading screen - so that nothing the launch screen does is ever seen. False on iOS,
 * whose storyboard the system removes at the first frame, and on the desktop, where the launch screen is the whole
 * startup.
 */
expect val isStartupScreenHeldUntilAppReady: Boolean

/**
 * Whether an import goes with the page it runs in: true only on the web, where closing the tab ends it, and where the
 * import screen therefore asks for the tab to be kept open. The other platforms keep the app working once it is left
 * (a foreground service, a continued processing task, or the desktop's own process asking before it quits).
 */
expect val isImportBoundToPage: Boolean

/**
 * Whether Navigation 3 follows a back gesture started while a navigation transition is still running: true only on
 * Android, whose app takes Google's newer NavDisplay. Everywhere else it seeks the running transition, which replays the
 * card's slide inside the strip the finger uncovers, so `MidTransitionBackHandler` takes such a gesture instead.
 */
expect val isBackGestureFollowedMidTransition: Boolean

/** Whether the library is a folder the user can reach from outside the app, and so edit behind its back. */
expect val isLibraryEditableOutsideApp: Boolean

/** Which of the app's icons follows the theme color here (see [AppIconSurface]), or null where none can. */
expect val appIconSurface: AppIconSurface?

/**
 * The app store of the platform the app is **running on**, which is the one official way to get Campfire there: every
 * platform has exactly one, and a build made by hand is still a build of that platform. The settings screen's rating
 * row opens its listing, and it decides [canAskForDonations]. Null where the platform has no store - Linux has none,
 * and the web build runs on all of them, so any one choice would be a guess.
 *
 * A build that goes through App Review only ever runs on an Apple platform, so this never names another company's
 * store to one (guideline 2.3.10) without a rule of its own having to say so.
 */
expect val platformStore: Distribution?

/**
 * Whether the settings screen may offer a link that asks for money: everywhere but on Apple's platforms.
 *
 * The App Store and the Mac App Store forbid pointing at any way of paying the developer other than an in-app
 * purchase (guideline 3.1.1), and a tip is such a payment. Their builds are the only official ones on iOS and macOS,
 * so the platform decides it rather than the build. Play's billing is only required for purchases of digital content,
 * which a donation that buys nothing is not; the Microsoft Store has no such rule; and the Linux package and the web
 * build answer to no store at all.
 */
val canAskForDonations get() = platformStore?.isApple != true

/**
 * How far a scroll wheel event turned the wheel, in notches (positive towards the user and to the right), which is the unit a
 * pointer event reports it in everywhere but the web: a browser hands over the DOM event's own delta, which is in
 * pixels there - about a hundred for a notch - or in lines.
 */
expect fun PointerEvent.wheelNotches(): Offset

/**
 * What presses with [change], asked of the event it is pressed in: on the web Compose calls a pen a finger, and only the
 * browser's own event, which is about the one pointer pressed, says that it is a pen.
 */
expect fun PointerEvent.pressedWith(change: PointerInputChange): PointerType

/** How far one of [wheelNotches] scrolls, which is as far as it scrolls a list: macOS counts a notch as many small ones. */
expect val wheelNotchDistance: Dp

/**
 * The app stores Campfire is published on.
 *
 * @property listingUrl The page a rating is left on, or null for as long as the app is not on that store: it is
 *   filled in on the day the listing goes live, which is the whole of what publishing costs the app. It is an https
 *   address rather than a store's own scheme (`market://`, `ms-windows-store://`) so that it also opens in a
 *   browser, on a desktop where the store app may not be installed at all.
 * @property isApple Whether the store is one of Apple's, which is what decides [canAskForDonations].
 * @property reviewUrl Where the app's own request to spread the word sends a rating, straight to the store's review
 *   form where it has an address for one, or null where the app may not ask in a dialog of its own: Apple's guideline
 *   5.6.1 allows only the system's review prompt, which may not show at all.
 */
enum class Distribution(
    val listingUrl: String?,
    val isApple: Boolean = false,
    val reviewUrl: String? = null,
) {
    PLAY_STORE(
        listingUrl = "https://play.google.com/store/apps/details?id=com.pandulapeter.campfire",
        reviewUrl = "https://play.google.com/store/apps/details?id=com.pandulapeter.campfire",
    ),
    APP_STORE(listingUrl = "https://apps.apple.com/app/id6815160850", isApple = true),
    MAC_APP_STORE(listingUrl = "https://apps.apple.com/app/id6815160850", isApple = true),
    MICROSOFT_STORE(
        listingUrl = "https://apps.microsoft.com/detail/9MSR62F288M1",
        reviewUrl = "ms-windows-store://review/?ProductId=9MSR62F288M1",
    ),
}

/** The builds Campfire is handed out as, each shipping a different set of libraries and assets. */
enum class AppBuild { ANDROID, IOS, MACOS, WINDOWS, LINUX, WEB }

/** The build this is, which decides what the Open-source licenses sheet lists: only what it actually ships. */
expect val appBuild: AppBuild

/**
 * Whether this is a debug build, told by the build itself, never by its name or address: Android's debug build type,
 * the Debug configuration's Kotlin framework on iOS, a desktop `run` (`campfire.debug`), and the web's development build
 * (`wasmJsBrowserDevelopmentRun`, whose server marks the page). Settings names its version with a `-debug` suffix.
 */
expect val isDebugBuild: Boolean
