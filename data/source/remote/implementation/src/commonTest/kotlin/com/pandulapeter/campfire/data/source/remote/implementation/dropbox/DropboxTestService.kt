/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.dropbox

import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.source.local.api.SyncCredentialsLocalSource
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncProvider
import com.pandulapeter.campfire.data.source.remote.implementation.CAMPFIRE_OAUTH_REDIRECT
import com.pandulapeter.campfire.data.source.remote.implementation.auth.StoredSyncCredentials
import com.pandulapeter.campfire.data.source.remote.implementation.auth.SyncCredentialsStore
import com.pandulapeter.campfire.data.source.remote.implementation.auth.connectedCredentials
import com.pandulapeter.campfire.data.source.remote.implementation.network.HttpClientHolder
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * A Dropbox provider whose service is [handler], connected through [storage], built as a consumer builds one.
 *
 * @param engineDispatcher Where the engine runs and the client is built, and with them the client's request timeout: a
 *   test whose bound has to expire passes the test's own dispatcher, or the bound is waited in real time, and so does
 *   one whose request runs under a virtual time bound, which would otherwise expire before the request was answered.
 */
internal fun dropboxProvider(
    configure: HttpClientConfig<*>.() -> Unit = {},
    storage: SyncCredentialsLocalSource = StoredSyncCredentials(connectedCredentials()),
    engineDispatcher: CoroutineDispatcher? = null,
    handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
) = dropboxSyncProvider(
    configuration = TEST_CONFIGURATION,
    credentials = storage,
    logger = Logger.Standard,
    dispatcher = engineDispatcher ?: Dispatchers.Default,
    createHttpClient = { mockClient(configure, engineDispatcher, handler) },
)

/** A Dropbox provider keeping its credentials in [credentialsStore], the one store the app's providers share. */
internal fun dropboxProvider(
    credentialsStore: SyncCredentialsStore,
    handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
): SyncProvider = DropboxSyncProvider(
    httpClientHolder = HttpClientHolder(dispatcher = Dispatchers.Default) { mockClient(configure = {}, engineDispatcher = null, handler = handler) },
    credentialsStore = credentialsStore,
    configuration = TEST_CONFIGURATION,
    logger = Logger.Standard,
)

private fun mockClient(
    configure: HttpClientConfig<*>.() -> Unit,
    engineDispatcher: CoroutineDispatcher?,
    handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
): HttpClient {
    val engine = MockEngineConfig().apply {
        if (engineDispatcher != null) dispatcher = engineDispatcher
        addHandler(handler)
    }
    return HttpClient(MockEngine(engine), configure)
}

internal val TEST_CONFIGURATION = DropboxConfiguration(
    appKey = "test-app-key",
    redirect = CAMPFIRE_OAUTH_REDIRECT,
    collections = LibraryCollections.all,
    maxDocumentSize = MAXIMUM_DOCUMENT_SIZE,
)

internal fun MockRequestHandleScope.respondJson(content: String, status: HttpStatusCode = HttpStatusCode.OK) = respond(
    content = content,
    status = status,
    headers = headersOf("Content-Type", "application/json"),
)

/** The largest folder document the provider downloads, Campfire's own limit. */
internal const val MAXIMUM_DOCUMENT_SIZE = LibraryCollections.MAX_FOLDER_DOCUMENT_SIZE

/** An empty last page of a listing, the answer of a request whose own content does not matter. */
internal const val EMPTY_LISTING = """{"entries":[],"cursor":"","has_more":false}"""

internal const val TOKEN_URL = "https://api.dropboxapi.com/oauth2/token"
