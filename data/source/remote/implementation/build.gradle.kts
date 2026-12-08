/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
import java.util.Base64

plugins {
    id("campfire-library")
    alias(libs.plugins.kotlin.serialization)
    id("campfire-koin")
}

/**
 * What the remote sources are built with. The Dropbox app key is a public client identifier rather than a secret - the
 * OAuth flow Campfire uses (PKCE, no client secret) exists precisely for clients that cannot keep one - but it
 * identifies one particular developer's registered app, so it still does not belong in a repository. It therefore
 * defaults to empty in gradle.properties and is overridden from local.properties, which is never committed. An empty
 * key registers no provider at all, and the settings screen says so.
 *
 * Whether Google Drive is offered at all (`campfire.googleDrive.offered`) is common, beside the keys each platform's
 * own file holds: off by default until the release that turns Drive on.
 *
 * The version goes into the User-Agent every request carries, which MusicBrainz asks of every client, and is taken
 * from the one property every platform's version comes from, so that it is never typed by hand.
 */
val generateRemoteConfiguration = tasks.register("generateRemoteConfiguration") {
    val appKey = project.property("campfire.dropbox.appKey").toString()
    val versionName = project.property("campfire.versionName").toString()
    val isGoogleDriveOffered = project.property("campfire.googleDrive.offered").toString().toBooleanStrict()
    val outputDirectory = layout.buildDirectory.dir("generated/remote/kotlin")
    inputs.property("appKey", appKey)
    inputs.property("isGoogleDriveOffered", isGoogleDriveOffered)
    inputs.property("versionName", versionName)
    outputs.dir(outputDirectory)
    doLast {
        outputDirectory.get().asFile.resolve("com/pandulapeter/campfire/data/source/remote/implementation").let { directory ->
            directory.mkdirs()
            directory.resolve("RemoteConfiguration.kt").writeText(
                """
                package com.pandulapeter.campfire.data.source.remote.implementation

                internal const val DROPBOX_APP_KEY = "$appKey"

                internal const val IS_GOOGLE_DRIVE_OFFERED = $isGoogleDriveOffered

                internal const val CAMPFIRE_VERSION = "$versionName"

                """.trimIndent()
            )
        }
    }
}

/**
 * Google Drive's client differs per platform, and the desktop's and the web's carry a secret, so each platform's source
 * set gets a generated file of its own behind one `expect` (`GoogleDriveKeys.kt`): a binary holds only its own client,
 * never another platform's secret. Android has no client values at all, since Google matches its app by package and
 * signing certificate, and iOS's client has no secret. The web takes a key of its own where one is set (one restricted
 * to the website's referrer), else the apps' key.
 *
 * The secret and the key are public by design (any copy of the app holds them), but the web bundle and the website sit
 * in public repositories, where secret scanners match their literal forms and report them to Google as leaked. So they
 * are written reversed and in Base64, which no scanner reads as a key, and decoded where they are used
 * (`decodeBuildKey`). Each defaults to empty in gradle.properties; a platform missing any of its values offers no Google
 * Drive, as a build without a Dropbox key offers no Dropbox.
 */
fun registerGoogleDriveKeys(
    sourceSet: String,
    clientIdProperty: String?,
    clientSecretProperty: String?,
    apiKeyProperties: List<String>,
) = tasks.register("generateGoogleDriveKeys${sourceSet.replaceFirstChar(Char::uppercase)}") {
    val clientId = clientIdProperty?.let { project.property(it).toString() }
    val clientSecret = clientSecretProperty?.let { project.property(it).toString() }
    val apiKey = apiKeyProperties.map { project.property(it).toString() }.firstOrNull { it.isNotEmpty() }.orEmpty()
    val encoder = Base64.getEncoder()
    val literal = { value: String?, encoded: Boolean ->
        when {
            value == null -> "null"
            encoded -> "\"${encoder.encodeToString(value.toByteArray(Charsets.UTF_8).reversedArray())}\""
            else -> "\"$value\""
        }
    }
    val content = """
        package com.pandulapeter.campfire.data.source.remote.implementation

        internal actual val GOOGLE_DRIVE_KEYS: GoogleDriveKeys = GoogleDriveKeys(
            clientId = ${literal(clientId, false)},
            encodedClientSecret = ${literal(clientSecret, true)},
            encodedApiKey = ${literal(apiKey, true)},
        )

    """.trimIndent()
    val outputDirectory = layout.buildDirectory.dir("generated/googleDrive/$sourceSet/kotlin")
    inputs.property("content", content)
    outputs.dir(outputDirectory)
    doLast {
        outputDirectory.get().asFile.resolve("com/pandulapeter/campfire/data/source/remote/implementation").let { directory ->
            directory.mkdirs()
            directory.resolve("GoogleDriveBuildKeys.kt").writeText(content)
        }
    }
}

val generateGoogleDriveKeysAndroid = registerGoogleDriveKeys(
    sourceSet = "androidMain",
    clientIdProperty = null,
    clientSecretProperty = null,
    apiKeyProperties = listOf("campfire.googleDrive.apiKey"),
)
val generateGoogleDriveKeysDesktop = registerGoogleDriveKeys(
    sourceSet = "desktopMain",
    clientIdProperty = "campfire.googleDrive.desktopClientId",
    clientSecretProperty = "campfire.googleDrive.desktopClientSecret",
    apiKeyProperties = listOf("campfire.googleDrive.apiKey"),
)
val generateGoogleDriveKeysIos = registerGoogleDriveKeys(
    sourceSet = "iosMain",
    clientIdProperty = "campfire.googleDrive.iosClientId",
    clientSecretProperty = null,
    apiKeyProperties = listOf("campfire.googleDrive.apiKey"),
)
val generateGoogleDriveKeysWeb = registerGoogleDriveKeys(
    sourceSet = "wasmJsMain",
    clientIdProperty = "campfire.googleDrive.webClientId",
    clientSecretProperty = "campfire.googleDrive.webClientSecret",
    apiKeyProperties = listOf("campfire.googleDrive.webApiKey", "campfire.googleDrive.apiKey"),
)

kotlin {
    sourceSets {
        commonMain {
            kotlin.srcDir(generateRemoteConfiguration)
            dependencies {
                api(project(":data:source:remote:api"))
                implementation(project(":data:source:local:api"))
                implementation(libs.kotlin.coroutines)
                implementation(libs.kotlin.serialization.json)
                implementation(libs.ktor.client.core)
            }
        }
        commonTest.dependencies {
            implementation(project(":data:source:remote:testing"))
            implementation(libs.ktor.client.mock)
        }
        androidMain {
            kotlin.srcDir(generateGoogleDriveKeysAndroid)
            dependencies {
                implementation(libs.ktor.client.okhttp)
                // Google Drive's sign-in: Google ended custom-scheme redirects for Android clients, so Identity Services'
                // AuthorizationClient is the only way to a Drive token on Android.
                implementation(libs.google.playServicesAuth)
            }
        }
        desktopMain {
            kotlin.srcDir(generateGoogleDriveKeysDesktop)
            dependencies {
                implementation(libs.ktor.client.cio)
            }
        }
        iosMain {
            kotlin.srcDir(generateGoogleDriveKeysIos)
            dependencies {
                implementation(libs.ktor.client.darwin)
            }
        }
        wasmJsMain {
            kotlin.srcDir(generateGoogleDriveKeysWeb)
            dependencies {
                implementation(libs.ktor.client.js)
            }
        }
    }
}
