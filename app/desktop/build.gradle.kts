/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
import com.pandulapeter.campfire.buildLogic.caching.PathSystemProperty
import com.pandulapeter.campfire.buildLogic.tasks.AddLaunchAfterInstallToMsi
import com.pandulapeter.campfire.buildLogic.tasks.CompileWebViewHelper
import com.pandulapeter.campfire.buildLogic.tasks.PackageAppImage
import com.pandulapeter.campfire.buildLogic.tasks.PackageMsix
import com.pandulapeter.campfire.buildLogic.tasks.RecordClassDataArchive
import com.pandulapeter.campfire.buildLogic.tasks.RewriteDebDesktopEntry
import com.pandulapeter.campfire.buildLogic.tasks.appImageArchitecture
import com.pandulapeter.campfire.buildLogic.tasks.msixPackageVersion
import com.pandulapeter.campfire.buildLogic.tasks.verifyReleaseBytecode
import java.nio.file.FileSystems
import java.nio.file.Files
import java.util.zip.ZipFile
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.compose.desktop.application.tasks.AbstractJLinkTask

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose)
    alias(libs.plugins.compose.compiler)
    id("campfire-style")
}

/**
 * The ANGLE libraries skiko renders through on Windows, kept off the runtime classpath: ProGuard would join them into
 * the jar, from which skiko would unpack them into the user's home on every new version. They are copied next to
 * skiko's own library instead (see `createReleaseDistributable` below).
 */
val angleRuntime: Configuration = configurations.create("angleRuntime")

dependencies {
    implementation(project(":app:di"))
    implementation(project(":data:model"))
    implementation(project(":domain:api"))
    implementation(project(":presentation:shell"))
    implementation(libs.compose.components.resources)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.jbr.api)
    implementation(libs.koin.compose.viewmodel)
    runtimeOnly(libs.kotlin.coroutines.swing) // Provides Dispatchers.Main for viewModelScope.
    angleRuntime(libs.skiko.angle.windows.x64)
    testImplementation(kotlin("test"))
    testImplementation(libs.kotlin.coroutines.test)
    testRuntimeOnly(libs.junit.platformLauncher)
}

tasks.test {
    useJUnitPlatform()
    filter.excludeTestsMatching("*AudienceWindowTest")
    filter.excludeTestsMatching("*SongFullscreenWindowTest")
}

/** The tests that open windows, which take a display and the focus of it: run by CI under Xvfb and on Windows, never beside the others. */
tasks.register<Test>("audienceWindowTest") {
    val test = tasks.test.get()
    testClassesDirs = test.testClassesDirs
    classpath = test.classpath
    useJUnitPlatform()
    filter.includeTestsMatching("*AudienceWindowTest")
    filter.includeTestsMatching("*SongFullscreenWindowTest")
    // Windows' full screen is the helper's, which a host without the C++ tools builds none of.
    if (isWindowsHost) {
        dependsOn(compileWebViewHelper)
        jvmArgumentProviders.add(PathSystemProperty("compose.application.resources.dir", compileWebViewHelper.get().outputDirectory.get().asFile))
    }
    // As the app has them, whose full screen is asked for and reported through them.
    if (isMacHost) jvmArgs("--add-exports=java.desktop/com.apple.eawt=ALL-UNNAMED")
    if (isLinuxHost) jvmArgs("--add-opens=java.desktop/sun.awt.X11=ALL-UNNAMED", "--add-exports=java.desktop/sun.awt=ALL-UNNAMED")
}

/** The name the multiplatform modules' tests run by on the desktop, so that whatever runs those runs these with them. */
tasks.register("desktopTest") {
    dependsOn(tasks.test)
}

val versionName = project.property("campfire.versionName").toString()

/** The line the packages give under the app's name: the installers' description and the AppImage's desktop entry. */
val appDescription = "Your songbook, on every screen you own"

group = "com.pandulapeter.campfire"
version = versionName

/**
 * Whether this is the build that goes to the Mac App Store, which is sandboxed and packaged as a signed `.pkg`. The
 * `.pkg` is made for nothing else, so asking for one is asking for the store build; every other Mac build - `run`, an
 * app image or a `.dmg` made by hand - stays an ordinary app, signed ad hoc, that starts on the machine it was made on,
 * which a sandboxed one tied to its App ID does not.
 */
val isMacAppStoreBuild = gradle.startParameter.taskNames.any { it.substringAfterLast(':').endsWith("Pkg") }

/** Empty for an unsigned store build, which on Apple silicon still gets the ad hoc signature it needs to start at all. */
val macSigningIdentity = project.property("campfire.mac.signingIdentity").toString()

/** The runtime every build that is handed out is made with, see [toolchainLauncher]. */
val jetBrainsRuntimeLauncher: Provider<JavaLauncher> = javaToolchains.launcherFor {
    languageVersion = JavaLanguageVersion.of(libs.versions.jvmTarget.get().toInt())
    vendor = JvmVendorSpec.JETBRAINS
}

/** Whether [toolchainLauncher] is a stand-in, with which a debug build works and a release build is never made. */
val isJetBrainsRuntimeMissing = runCatching { jetBrainsRuntimeLauncher.get() }.isFailure

/**
 * The JDK whose runtime image, `jpackage` and `java` the packaging and `run` use. It is the JetBrains Runtime rather
 * than whichever JDK of that version is installed, because only it lets the content be laid out under a title bar
 * that still behaves as one (its custom title bar, see TitleBar.kt) and lets a window follow the app's own light or
 * dark theme on macOS (`apple.awt.windowAppearance`), without which the window buttons disappear into the app's
 * background.
 * Foojay, which Gradle provisions toolchains from, lists no JetBrains Runtime of this version, so Gradle cannot download
 * it: it has to be installed where Gradle looks for JDKs, which the workflows do with `setup-java` and which the IDE's
 * own runtime is when it starts Gradle. Where there is none, any JDK of the version stands in, so that a fresh clone
 * still builds every module - `javaHome` below asks for the toolchain while every project of the build is configured -
 * and only the release builds, which are what is handed out, refuse to be made with it.
 */
val toolchainLauncher: Provider<JavaLauncher> = if (isJetBrainsRuntimeMissing) {
    logger.warn(
        "No JetBrains Runtime ${libs.versions.jvmTarget.get()} was found, so :app:desktop runs on another JDK, without its " +
            "custom title bar, and its release builds cannot be made.",
    )
    javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(libs.versions.jvmTarget.get().toInt()) }
} else {
    jetBrainsRuntimeLauncher
}

/**
 * A `run` is a debug build, apart from an installed one: `desktopDataDirectory()` (`:data:model`) gives it a sibling data
 * folder, so it keeps a library and a single-instance guard of its own. `runRelease` is the release build as it ships, and
 * `runDistributable` starts the image's own launcher, which no property reaches: both share the installed build's folder.
 */
tasks.withType<JavaExec>().matching { it.name == "run" }.configureEach {
    systemProperty("campfire.debug", "true")
}

/**
 * Every build that leaves the machine is a release one - the `.deb`, the `.msix` and the Mac App Store `.pkg` are all
 * made of `createReleaseDistributable` - so a stand-in runtime stops each of them before it starts, rather than
 * shipping a window that keeps the system's title bar and draws its buttons for the wrong theme.
 */
tasks.matching { it.name.startsWith("createRelease") || it.name.startsWith("packageRelease") || it.name == "runRelease" }.configureEach {
    // Copied into a local, as every script-level value a task action reads is: the configuration cache stores the
    // action, and cannot store the build script it would otherwise reach the value through.
    val runtimeMissing = isJetBrainsRuntimeMissing
    doFirst {
        if (runtimeMissing) {
            throw GradleException("$path is a release build, which has to bundle the JetBrains Runtime, and none was found.")
        }
    }
}

compose.desktop {
    application {
        mainClass = "com.pandulapeter.campfire.CampfireDesktopApplicationKt"
        // Compose turns a composable into one method, and HotSpot never compiles one over 8,000 bytes of bytecode: the
        // song details screen and the dialog host crossed it and were interpreted on every recomposition for good.
        jvmArgs("-XX:-DontCompileHugeMethods")
        // The X11 toolkit's app class name is what a Linux desktop matches a window to its launcher by, and it is a
        // private field of a package java.desktop does not export. Only on a Linux host, since jpackage packages for
        // the machine it runs on and an --add-opens naming a package the runtime does not have warns on every start.
        if (isLinuxHost) {
            // The window manager's full screen is reached there too, by the peer sun.awt knows (X11WindowFullscreen.kt).
            jvmArgs("--add-opens=java.desktop/sun.awt.X11=ALL-UNNAMED", "--add-exports=java.desktop/sun.awt=ALL-UNNAMED")
        }
        // The packages the JDK hands a trackpad pinch and the full screen notifications to only exist on macOS, and
        // are not exported either (see TouchpadMagnification.kt and TitleBar.kt), nor is the way to its main thread
        // (see ProcessEnd.kt).
        if (isMacHost) {
            jvmArgs(
                "--add-exports=java.desktop/com.apple.eawt=ALL-UNNAMED",
                "--add-exports=java.desktop/com.apple.eawt.event=ALL-UNNAMED",
                "--add-opens=java.desktop/sun.lwawt.macosx=ALL-UNNAMED",
            )
        }
        // The one place that names the QuickJS library file: `main` points the loader at the app resources only where
        // the file it is told of is there. A host with no library packages none, so it is told of none.
        if (quickJsHostFolder != null) {
            jvmArgs("-Dcampfire.quickJsLibraryName=$quickJsLibraryName")
        }
        buildTypes.release.proguard {
            configurationFiles.from(project.file("proguard-rules.pro"))
            // One jar instead of a hundred. Windows Defender scans every file the app opens again whenever its
            // signatures have been updated since, which happens several times a day, and it takes as long over a jar of
            // thirty kilobytes as over one of twenty megabytes: the first start after an update took six seconds with
            // every dependency in a jar of its own and under two with one jar. Nothing is lost in the merge, as long as
            // no two jars carry a META-INF/services file of the same name - ProGuard keeps the first copy of a duplicate.
            joinOutputJars = true
        }
        // Package with the toolchain JDK rather than the JVM running Gradle, which may lack jpackage.
        javaHome = toolchainLauncher.get().metadata.installationPath.asFile.absolutePath
        nativeDistributions {
            // Holds the native libraries for the host in its common/ folder (see collectNativeLibraries).
            appResourcesRootDir.set(layout.buildDirectory.dir("nativeLibraries"))
            targetFormats(TargetFormat.Dmg, TargetFormat.Pkg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "Campfire"
            packageVersion = versionName
            description = appDescription
            vendor = "Pandula Péter"
            copyright = "Copyright (c) Pandula Péter 2017-2026"
            // What jdeps finds on top of the modules Compose Desktop includes by itself, plus the two it cannot:
            // `jdk.localedata` is found through ServiceLoader at run time, so no class file names it, and without it
            // Locale.getDisplayLanguage answers in English whatever language it is asked in - the language filter
            // chips and the language picker would read "German" in a Hungarian app. `jdk.accessibility` is loaded by
            // the JDK itself and is what the Java Access Bridge lives in, without which Narrator and NVDA get nothing
            // from the Windows build. The packaged runtime holds the listed modules and nothing else, so one that is
            // missing is a NoClassDefFoundError - or, for these two, a silent wrong answer - that only an installed
            // build can show. `./gradlew :app:desktop:suggestRuntimeModules` prints what jdeps can see.
            modules("java.instrument", "java.management", "jdk.accessibility", "jdk.localedata", "jdk.unsupported")
            macOS {
                iconFile.set(project.file("src/main/resources/appIcon.icns"))
                bundleID = "com.pandulapeter.campfire"
                appCategory = "public.app-category.music"
                // The App Store takes a Mac app built for Apple silicon alone only from macOS 12 on. The bundled JDK and
                // skiko would run on 11, and the plugin's own default is older than either.
                minimumSystemVersion = "12.0"
                packageBuildVersion = project.property("campfire.buildNumber").toString()
                // Not fileAssociation(): the plugin writes its own document type with the "****" OS type, which claims
                // every kind of file, and with no rank or content type. These are the iOS app's document types, and the
                // answer to the export compliance question the iOS app's Info.plist gives; anything that adds encryption
                // of its own has to change both. The URL type is the `campfire://s/` scheme the landing page's Open in
                // Campfire opens, which reaches the app as an Apple event (SystemRequests.kt). The localizations are the
                // iOS app's too: macOS cannot see the Compose strings, and without them the store lists the app as
                // English only and System Settings offers it no language of its own. The
                // fragments carry no comment, since every line of them lands in the bundle's Info.plist.
                infoPlist {
                    extraKeysRawXml = listOf("document-types.plist", "export-compliance.plist", "localizations.plist", "microphone.plist", "url-types.plist")
                        .joinToString("\n") { project.file("macos/$it").readText().trim() }
                }
                if (isMacAppStoreBuild) {
                    // Only the store build is signed. A real signature enforces the hardened runtime, under which the
                    // JVM needs the entitlements that only this build is given; a .dmg built by hand keeps its ad hoc
                    // signature, which does not.
                    if (macSigningIdentity.isNotEmpty()) {
                        signing {
                            sign = true
                            identity = macSigningIdentity
                            project.property("campfire.mac.signingKeychain").toString().takeIf { it.isNotEmpty() }?.let {
                                keychain = it
                            }
                        }
                    }
                    appStore = true
                    entitlementsFile = project.file("app-store.entitlements")
                    runtimeEntitlementsFile = project.file("app-store-runtime.entitlements")
                    project.property("campfire.mac.provisioningProfile").toString().takeIf { it.isNotEmpty() }?.let {
                        provisioningProfile = project.file(it)
                    }
                    project.property("campfire.mac.runtimeProvisioningProfile").toString().takeIf { it.isNotEmpty() }?.let {
                        runtimeProvisioningProfile = project.file(it)
                    }
                }
            }
            windows {
                iconFile.set(project.file("src/main/resources/appIcon.ico"))
                chordProFileAssociations()
                // jpackage creates no shortcut it is not asked for, and an installer asked for none installs an application
                // that is nowhere to be found: these are the Start menu entry and the one on the desktop.
                menu = true
                menuGroup = "Campfire"
                shortcut = true
                // Installs into the user's own profile, so the installer never asks for an administrator.
                perUserInstall = true
                // What makes a newer installer replace the installed version rather than land next to it. Windows
                // Installer only looks for a product with the same upgrade code in the context it is installing into
                // itself, so this and perUserInstall above both have to stay what they are for as long as the app
                // exists: changing either leaves every existing installation where it is, with a second one in Apps.
                // 4.2.2 is that installation - per machine, under the code jpackage derives when it is given none -
                // and 4.2.3 was the change.
                upgradeUuid = "243e51a3-b5a0-49a7-9a61-2c276db59db9"
            }
            linux {
                iconFile.set(project.file("src/main/composeResources/drawable/app_icon.png"))
                // jpackage writes the .desktop entry — and with it the icon — only for a package that asks for a
                // shortcut or declares file associations, and this one declares none: a MIME type is what a Linux
                // association is keyed by, and ChordPro files have none of their own to claim.
                shortcut = true
                menuGroup = "AudioVideo;Audio;Music"
                appCategory = "sound"
                debMaintainer = "pandulapeter@gmail.com"
            }
        }
    }
}

/**
 * Writes the class data sharing archive of the JDK's own classes into the runtime image, which every JDK ships in
 * `lib/server` (`bin/server` on Windows) and the JVM maps at startup instead of loading and verifying those classes one
 * by one. jlink leaves it out of the image the Compose plugin asks for, and its own `--generate-cds-archive` cannot
 * put it back: that runs the image's `java`, which `--strip-native-commands` has removed. So the toolchain's launcher
 * - the image is jlinked from that same JDK - is put into the image for as long as the archive takes to write. A JVM
 * that finds the archive does not match ignores it without a word, so the worst it can do is nothing.
 *
 * The app's own classes are archived on top of it by `recordClassDataArchive`, below.
 */
tasks.withType<AbstractJLinkTask>().configureEach {
    val runtimeImage = destinationDir
    val java = toolchainLauncher.map { it.executablePath.asFile }
    doLast {
        val launcher = runtimeImage.get().asFile.resolve("bin/${java.get().name}")
        java.get().copyTo(launcher, overwrite = true)
        launcher.setExecutable(true)
        try {
            val dump = ProcessBuilder(launcher.absolutePath, "-Xshare:dump").redirectErrorStream(true).start()
            val output = dump.inputStream.bufferedReader().readText()
            if (dump.waitFor() != 0) throw GradleException("Could not write the class data sharing archive:\n$output")
        } finally {
            launcher.delete()
            // copyTo created the folder, which the stripped image does not have, and jpackage refuses a Mac App Store
            // runtime that has one at all, empty or not.
            launcher.parentFile.takeIf { it.list().isNullOrEmpty() }?.delete()
        }
        // The JVM writes it read-only, which on Windows stops the next jlink run from clearing its output directory.
        runtimeImage.get().asFile.walkTopDown().filter { it.extension == "jsa" }.forEach { it.setWritable(true) }
    }
}

/**
 * Puts the ANGLE libraries into the Windows release image's `$APPDIR`, which is the `skiko.library.path` the launcher
 * sets, so `main` finds them there and turns ANGLE on (see `CampfireDesktopApplication.kt`). The packaging only moves
 * skiko's own library and its ICU data out of the jar, and the `.msi` and the `.msix` are both made of this image. A
 * `doLast` of the image's own task, so the libraries are already there when `recordClassDataArchive` trains it.
 */
tasks.matching { isWindowsHost && it.name == "createReleaseDistributable" }.configureEach {
    val libraries = files(angleRuntime)
    val appDirectory = layout.buildDirectory.dir("compose/binaries/main-release/app/Campfire/app")
    inputs.files(libraries)
    doLast {
        val names = setOf("libEGL.dll", "libGLESv2.dll")
        val copied = libraries.files.flatMap { jar ->
            ZipFile(jar).use { zip ->
                zip.entries().asSequence().filter { it.name in names }.map { entry ->
                    zip.getInputStream(entry).use { input -> appDirectory.get().asFile.resolve(entry.name).outputStream().use { input.copyTo(it) } }
                    entry.name
                }.toList()
            }
        }
        if (copied.toSet() != names) throw GradleException("Expected $names in the ANGLE runtime, found $copied.")
    }
}

/**
 * Records a dynamic class data sharing archive of the app's own classes into the release image on Windows and Linux,
 * and points the launcher at it. A start loads about eleven thousand classes, and only a sixth of them come from the
 * JDK's archive above; the rest are read and verified one by one out of the joined jar, which on a small machine is
 * most of the time it takes to show the library. With this archive nearly all of them are mapped instead.
 *
 * The archive is recorded once, here, by a training run of the image (`-XX:ArchiveClassesAtExit`) that the app ends
 * by itself once the demo library is on screen (`campfire.trainingRun` in `TrainingRun.kt`), since a
 * killed JVM writes nothing. It is shipped inside the image, so the package installs and removes it with everything
 * else, and it is recorded again with every image: the JVM checks the jar's size and the base archive it was recorded
 * on, so an archive written for other jars is never used - it prints a warning and starts without it, as it does on
 * any other mismatch, and never fails. The run gets a throwaway home and data directory, so nothing of it lands in the
 * image or in the builder's profile, and it trains the image `createReleaseDistributable` wrote, never `PackageMsix`'s
 * copy, whose launcher names the Store package's data folder.
 *
 * Not on macOS: the only Mac build that ships is the Mac App Store `.pkg`, signed inside `createReleaseDistributable`,
 * so a file added to the bundle afterwards breaks its seal, and the store-signed bundle starts nowhere but TestFlight,
 * so it cannot be trained. Doing it would mean training a copy signed ad hoc and signing the bundle a second time, for
 * the one build that runs on Apple silicon alone, where the start is already under a second.
 */
val recordClassDataArchive = tasks.register<RecordClassDataArchive>("recordClassDataArchive") {
    val trainsOnThisHost = isWindowsHost || isLinuxHost
    onlyIf { trainsOnThisHost }
    dependsOn("createReleaseDistributable")
    doNotTrackState("Edits the release app image in place")
    appImage = layout.buildDirectory.dir("compose/binaries/main-release/app/Campfire")
    targetsWindows = isWindowsHost
}
tasks.matching { it.name == "packageReleaseDeb" || it.name == "packageReleaseMsi" || it.name == "packageReleaseMsix" }.configureEach {
    dependsOn(recordClassDataArchive)
}

/**
 * Rewrites the desktop entry jpackage writes. StartupWMClass is the key that ties the running window to the installed
 * launcher: without it GNOME and KDE show the window under its WM_CLASS and a pin creates a second, iconless entry.
 * The `campfire` scheme handler is what the landing page's Open in Campfire starts the app through, with the
 * `campfire://s/` address as its argument. jpackage would take a .desktop template through --resource-dir, but the
 * Compose plugin fixes that directory, clears it inside its own task action and passes the flag after any freeArgs, so
 * there is no way to hand it one - the keys go into the finished package instead. The class name is what
 * `setLinuxWindowClassName` in `:app:desktop`'s entry point sets the toolkit's app class name to; the two have to agree.
 */
val rewriteDebDesktopEntry = tasks.register<RewriteDebDesktopEntry>("rewriteDebDesktopEntry") {
    val linux = isLinuxHost
    onlyIf { linux }
    val packages = fileTree(layout.buildDirectory.dir("compose/binaries")) { include("main/deb/*.deb", "main-release/deb/*.deb") }
    this.packages.from(packages)
    windowClassName = "Campfire"
    urlScheme = "campfire"
    // What reads a page from a link, loaded by the web view helper only when it runs: the app starts without it.
    recommends = "libwebkit2gtk-4.1-0 | libwebkit2gtk-4.0-37"
    workingDirectory = layout.buildDirectory.dir("tmp/rewriteDebDesktopEntry")
    // The package is rewritten in place, so it is both what the task reads and what it leaves behind: an unchanged
    // package is not unpacked and built again on every run.
    inputs.files(packages)
    outputs.files(packages)
}
tasks.matching { it.name == "packageDeb" || it.name == "packageReleaseDeb" }.configureEach {
    finalizedBy(rewriteDebDesktopEntry)
}

/**
 * Builds the AppImage the GitHub release carries beside the `.deb`, for the distributions that take no Debian package.
 * It is the release app image as the `.deb` holds it, so it gets the same desktop entry keys, which have to agree with
 * `setLinuxWindowClassName` in the same way. jpackage makes no AppImage, and appimagetool is not part of any JDK: the
 * one it packs with and the runtime it puts in front are `campfire.linux.*` properties, which publish-linux.yml points at
 * the copies it downloads and checks.
 */
tasks.register<PackageAppImage>("packageReleaseAppImage") {
    val linux = isLinuxHost
    val architectureName = appImageArchitecture(System.getProperty("os.arch").orEmpty())
    // Elsewhere the release image is never built for nothing: the missing input stops the task before anything runs.
    if (linux && architectureName != null) dependsOn(recordClassDataArchive)
    doFirst {
        if (!linux || architectureName == null) throw GradleException("An AppImage is made on a Linux host running on x86_64 or aarch64.")
    }
    appImage = layout.buildDirectory.dir("compose/binaries/main-release/app/Campfire")
    icon = project.file("src/main/composeResources/drawable/app_icon.png")
    applicationName = "Campfire"
    comment = appDescription
    categories = "AudioVideo;Audio;Music;"
    windowClassName = "Campfire"
    urlScheme = "campfire"
    appImageTool = project.property("campfire.linux.appImageTool").toString()
    runtimeFile = project.property("campfire.linux.appImageRuntime").toString()
    architecture = architectureName.orEmpty()
    outputFile = layout.buildDirectory.file("compose/binaries/main-release/appimage/Campfire-$versionName-${architectureName.orEmpty()}.AppImage")
}

/**
 * Puts a ticked "Launch Campfire" checkbox on the last page of the Windows installer, which starts the app when the
 * installer is closed with Finish. jpackage has no option for it and takes WiX sources only through the --resource-dir
 * the Compose plugin owns, so `add-launch-after-install.ps1` adds it to the finished .msi - the script says how. It is
 * a finalizer of the packaging task, so whatever builds the .msi gets it without asking, and a script that cannot find
 * what it edits fails that build rather than letting an installer out without it.
 */
val addLaunchAfterInstallToMsi = tasks.register<AddLaunchAfterInstallToMsi>("addLaunchAfterInstallToMsi") {
    val windows = isWindowsHost
    onlyIf { windows }
    // Rooted at the two msi folders, never at compose/binaries: an output tree is registered by its root, which would
    // then hold the release app image that packageReleaseMsix reads, and Gradle fails a build running both.
    val packages = files(
        fileTree(layout.buildDirectory.dir("compose/binaries/main/msi")) { include("*.msi") },
        fileTree(layout.buildDirectory.dir("compose/binaries/main-release/msi")) { include("*.msi") },
    )
    this.packages.from(packages)
    script = project.file("add-launch-after-install.ps1")
    launcherName = "Campfire.exe"
    checkboxText = "Launch Campfire"
    // As with the .deb, the package is rewritten in place, so it is both what the task reads and what it leaves behind.
    inputs.files(packages)
    outputs.files(packages)
}
tasks.matching { it.name == "packageMsi" || it.name == "packageReleaseMsi" }.configureEach {
    finalizedBy(addLaunchAfterInstallToMsi)
}

/**
 * Builds the `.msix` the Microsoft Store is given. The Compose plugin makes no such package, but the release app image
 * is already everything one holds apart from `AppxManifest.xml` and its logos, so the image is packed as it is with the
 * Windows SDK's makeappx. The package is left unsigned: Partner Center signs what it certifies, and a package is only
 * installed outside the Store once somebody signs it with a certificate the machine trusts.
 */
tasks.register<PackageMsix>("packageReleaseMsix") {
    dependsOn("createReleaseDistributable")
    appImage = layout.buildDirectory.dir("compose/binaries/main-release/app/Campfire")
    manifest = project.file("AppxManifest.xml")
    icon = project.file("src/main/composeResources/drawable/app_icon.png")
    displayName = project.property("campfire.windows.displayName").toString()
    identityName = project.property("campfire.windows.identityName").toString()
    publisher = project.property("campfire.windows.publisher").toString()
    publisherDisplayName = project.property("campfire.windows.publisherDisplayName").toString()
    // A package version has four parts, and the Store keeps the last one for itself.
    packageVersion = msixPackageVersion(versionName)
    sdkBinDirectory = project.property("campfire.windows.sdkBinDirectory").toString()
    outputFile = layout.buildDirectory.file("compose/binaries/main-release/msix/Campfire-$versionName.msix")
}

/**
 * Clears the extended attributes of the provisioning profiles before they are copied into the bundle. A profile is
 * downloaded through a browser, which marks it with `com.apple.quarantine`, the copy keeps the mark, and App Store
 * Connect refuses a build with a quarantined file anywhere in it - after the upload, by mail.
 */
tasks.matching { isMacAppStoreBuild && (it.name == "createDistributable" || it.name == "createReleaseDistributable") }.configureEach {
    val profiles = listOf("campfire.mac.provisioningProfile", "campfire.mac.runtimeProvisioningProfile")
        .map { project.property(it).toString() }
        .filter { it.isNotEmpty() }
        .map { project.file(it) }
    doFirst {
        profiles.filter { it.isFile }.forEach { profile ->
            val xattr = ProcessBuilder("xattr", "-c", profile.absolutePath).redirectErrorStream(true).start()
            val output = xattr.inputStream.bufferedReader().readText()
            if (xattr.waitFor() != 0) throw GradleException("Could not clear the attributes of ${profile.name}:\n$output")
        }
    }
}

/**
 * QuickJS's library for the host, out of the quickjs-kt jar, which carries one for each of five platforms and would
 * otherwise unpack it into the temporary folder on every launch. It goes into the app resources' `common/` folder, so
 * every package carries it inside the image (signed with the bundle on macOS) and `main` points the loader at it. A
 * host the jar has no library for (Windows on ARM) gets nothing, as tunes stay text there anyway, rather than a
 * failing `run`; on the five it has, a library missing from the jar fails the build.
 */
val extractQuickJsLibrary = tasks.register<Sync>("extractQuickJsLibrary") {
    val quickJsJar = configurations.runtimeClasspath.get().incoming.artifactView {
        componentFilter { it is ModuleComponentIdentifier && it.group == "io.github.dokar3" && it.module == "quickjs-kt-jvm" }
    }.files
    val hostFolder = quickJsHostFolder
    val libraryName = quickJsLibraryName
    val destination = layout.buildDirectory.dir("quickjsLibrary")
    from({ quickJsJar.map { zipTree(it) } })
    // The whole jni/ folder is the source and eachFile picks the one file, so that a library missing from the jar (or
    // renamed in it) still runs the task and its check, rather than leaving a source that matches nothing and skips both.
    if (hostFolder == null) exclude("**") else include("jni/**")
    eachFile { if (relativePath.pathString == "jni/$hostFolder/$libraryName") path = name else exclude() }
    includeEmptyDirs = false
    into(destination)
    doLast {
        if (hostFolder != null && !destination.get().file(libraryName).asFile.isFile) {
            throw GradleException("Expected QuickJS's library for $hostFolder in the quickjs-kt jar as $libraryName, found none.")
        }
    }
}

/**
 * The web view helper the desktop reads pages in (`NativeWebView.kt` in `:data:source:remote:implementation`, whose
 * `src/desktopMain/native/` holds its sources), compiled for the host with its operating system's toolchain, or left
 * out where there is none (`CompileWebViewHelper`). The JNI headers are the packaged runtime's.
 */
val compileWebViewHelper = tasks.register<CompileWebViewHelper>("compileWebViewHelper") {
    sources = rootProject.layout.projectDirectory.dir("data/source/remote/implementation/src/desktopMain/native")
    javaHome = toolchainLauncher.map { it.metadata.installationPath.asFile.absolutePath }
    webView2Version = libs.versions.webview2
    // The SHA-256 of that version's NuGet package; a version bump takes it from the package, downloaded once by hand.
    webView2Sha256 = "1c0dacac84b70109b3fd42f90c53a0ba942abc3a87590d7a4e0ccd86e4a06cf4"
    downloadDirectory = layout.buildDirectory.dir("webView2Sdk")
    outputDirectory = layout.buildDirectory.dir("webViewHelper")
}

/** The library the desktop sends MIDI through, compiled where its tests are (`compileMidiHelper`), or empty on Linux. */
val midiHelper: Configuration = configurations.create("midiHelper") { isCanBeConsumed = false }

dependencies {
    midiHelper(project(path = ":libs:midi:implementation", configuration = "midiHelperElements"))
}

/** The app resources' `common/` folder: QuickJS's library and the web view and MIDI helpers, each where the host has one. */
val collectNativeLibraries = tasks.register<Sync>("collectNativeLibraries") {
    from(extractQuickJsLibrary)
    from(compileWebViewHelper)
    from(midiHelper)
    into(layout.buildDirectory.dir("nativeLibraries/common"))
}

tasks.matching { it.name == "prepareAppResources" }.configureEach { dependsOn(collectNativeLibraries) }

/**
 * Takes the native libraries no image loads out of the jar ProGuard joins everything into. On every host that is the
 * quickjs-kt jar's `jni/` folder, the libraries of five platforms, as the host's is an app resource
 * (`extractQuickJsLibrary`). On a Mac it is also the skiko library of the other kind of Mac: the macOS skiko runtime
 * jar carries the libraries of both processors, and the packaging moves the one for the machine it runs on into the
 * bundle and signs it there, leaving the other one in the jar, unsigned. Neither is ever loaded, but they are megabytes
 * of every download, and a native binary without a signature inside a jar is exactly what the Mac App Store's
 * validation and notarization look for.
 *
 * Then has the JetBrains Runtime the release's own is cut from verify every class of the jar (`verifyReleaseBytecode`): a
 * class ProGuard's optimizer left with wrong stack maps gets them computed again, and any other bytecode it broke stops
 * the build rather than the app on the first screen that reaches it.
 */
tasks.matching { it.name == "proguardReleaseJars" }.configureEach {
    val proguardOutput = layout.buildDirectory.dir("compose/tmp/main-release/proguard")
    val java = toolchainLauncher.map { it.executablePath.asFile }
    doLast {
        val unusedSkiko = if (System.getProperty("os.name").orEmpty().lowercase().contains("mac")) {
            val otherArchitecture = if (System.getProperty("os.arch") == "aarch64") "x64" else "arm64"
            listOf("libskiko-macos-$otherArchitecture.dylib", "libskiko-macos-$otherArchitecture.dylib.sha256")
        } else {
            emptyList()
        }
        proguardOutput.get().asFile.listFiles { file -> file.extension == "jar" }.orEmpty().forEach { jar ->
            FileSystems.newFileSystem(jar.toPath()).use { zip ->
                unusedSkiko.map { zip.getPath(it) }.forEach { Files.deleteIfExists(it) }
                val jni = zip.getPath("jni")
                if (Files.exists(jni)) {
                    Files.walk(jni).use { paths -> paths.sorted(Comparator.reverseOrder()).toList() }.forEach { Files.delete(it) }
                }
            }
        }
        verifyReleaseBytecode(java.get(), proguardOutput.get().asFile.listFiles { file -> file.extension == "jar" }.orEmpty().toList())
            .forEach { logger.lifecycle("Recomputed the stack maps ProGuard got wrong in $it") }
    }
}

compose.resources {
    publicResClass = false
    packageOfResClass = "com.pandulapeter.campfire.resources"
    generateResClass = always
}

kotlin {
    jvmToolchain(libs.versions.jvmTarget.get().toInt())
}

/** Whether this build runs on Linux, which is the only host jpackage builds the .deb on. */
val isLinuxHost get() = System.getProperty("os.name").orEmpty().lowercase().contains("linux")

/** Whether this build runs on macOS, the only host whose runtime has the trackpad gesture package in it. */
val isMacHost get() = System.getProperty("os.name").orEmpty().lowercase().contains("mac")

/** Whether this build runs on Windows, which is the only host jpackage builds the .msi on. */
val isWindowsHost get() = System.getProperty("os.name").orEmpty().lowercase().contains("windows")

/** The folder of the quickjs-kt jar's `jni/` that holds the host's library, as its loader names it; null for a host it has none for. */
val quickJsHostFolder: String?
    get() {
        val system = when {
            isMacHost -> "macos"
            isWindowsHost -> "windows"
            isLinuxHost -> "linux"
            else -> return null
        }
        val architecture = when (System.getProperty("os.arch")) {
            "aarch64", "arm64" -> "aarch64"
            "amd64", "x86_64" -> "x64"
            else -> return null
        }
        return "${system}_$architecture".takeIf { it in setOf("linux_aarch64", "linux_x64", "macos_aarch64", "macos_x64", "windows_x64") }
    }

/**
 * The file name quickjs-kt's loader looks for in `com.dokar.quickjs.library.path`, handed to `main` as the
 * `campfire.quickJsLibraryName` system property: Windows's has no `lib` prefix.
 */
val quickJsLibraryName: String
    get() = when {
        isWindowsHost -> "quickjs.dll"
        isMacHost -> "libquickjs.dylib"
        else -> "libquickjs.so"
    }

/**
 * The ChordPro extensions the Windows installer claims: the ones no other application uses. An MSI can only make an
 * application an extension's handler outright - there is no Alternate rank to register the shared ones with, the
 * way iOS and macOS do - so ".crd", ".chord" and ".pro" (Qt's project files among others) are left to whoever has
 * them, and are imported from inside the app. They are all registered as plain text, which is what they are; zip and
 * .txt are deliberately not here, since an app that claims those would be answering for every archive and note on
 * the machine.
 *
 * A subset of `LibraryFiles.SONG_EXTENSIONS` in `:data:model`, which the build file cannot see.
 */
fun org.jetbrains.compose.desktop.application.dsl.AbstractPlatformSettings.chordProFileAssociations() =
    listOf("cho", "chopro", "chordpro").forEach { extension ->
        fileAssociation(mimeType = "text/plain", extension = extension, description = "ChordPro song")
    }

// The app is a friend of :presentation and the modules it is split into, so that the training run (`TrainingRun.kt`) can
// drive the view model, opening a song and a sheet, which the archive it records would otherwise lack.
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile>().configureEach {
    val presentationDirectory = rootProject.file("presentation").invariantSeparatorsPath + "/"
    val presentation = configurations.compileClasspath.map { classpath -> classpath.files.filter { it.invariantSeparatorsPath.startsWith(presentationDirectory) } }
    compilerOptions.freeCompilerArgs.addAll(presentation.map { files -> files.map { "-Xfriend-paths=${it.absolutePath}" } })
}
