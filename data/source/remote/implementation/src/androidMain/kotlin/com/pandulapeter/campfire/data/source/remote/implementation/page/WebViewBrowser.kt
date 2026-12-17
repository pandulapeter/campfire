/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.page

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.view.View
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.ServiceWorkerClient
import android.webkit.ServiceWorkerController
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import com.pandulapeter.campfire.data.source.remote.implementation.network.isPublicHttpsAddress
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * A page in a `WebView` laid out at the screen's size but attached to no window, so it is drawn as a phone would show it
 * and never seen. Touched only on the main thread, as a `WebView` must be.
 *
 * Scripts run, since most chord sites draw their song with them; files, content addresses, and geolocation stay off, and
 * nothing the page asks of a host that is not a public `https` one is fetched: its own navigations are refused in
 * [WebViewClient.shouldOverrideUrlLoading], and every other request (a script, a frame, a picture) is answered empty in
 * [WebViewClient.shouldInterceptRequest] (and a service worker's in its [ServiceWorkerClient]), `data:` and `blob:`
 * addresses aside, which go nowhere. Cookies are the app's own `WebView` jar, which nothing else in the app uses;
 * third-party ones are refused. The jar, the page's storage, and the cache are process-wide and kept on disk, so [close]
 * empties them: nothing a page left outlives its read. The page's process may die under it (it crashed, or the system took
 * its memory), which is a page that failed to load; of its view nothing may be asked from then on but [WebView.destroy], so
 * the cache alone waits for the next read's [close].
 */
@SuppressLint("SetJavaScriptEnabled")
internal class WebViewBrowser private constructor(private val webView: WebView) : OffscreenBrowser {

    @Volatile
    private var isLoaded = false

    @Volatile
    private var hasFailed = false

    @Volatile
    private var isUnreachable = false

    /** Completed once the page's process has ended, after which no script is ever answered; main thread only. */
    private val rendererGone = CompletableDeferred<Unit>()

    init {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            setGeolocationEnabled(false)
            mediaPlaybackRequiresUserGesture = true
            blockNetworkImage = true
            cacheMode = WebSettings.LOAD_NO_CACHE
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, false)
        webView.webViewClient = object : WebViewClient() {

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = !isPublicHttpsAddress(request.url.toString())

            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest) = refusalOf(request)

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                isLoaded = false
            }

            override fun onPageFinished(view: WebView, url: String?) {
                isLoaded = true
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) {
                    hasFailed = true
                    isUnreachable = error.errorCode in UNREACHABLE_ERROR_CODES
                }
            }

            override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, errorResponse: WebResourceResponse) {
                if (request.isForMainFrame && errorResponse.statusCode in GONE_STATUS_CODES) hasFailed = true
            }

            /** Answered as handled, since the system otherwise ends the app along with the page's process. */
            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                hasFailed = true
                rendererGone.complete(Unit)
                return true
            }
        }
    }

    override suspend fun open(address: String) = withContext(Dispatchers.Main) {
        webView.loadUrl(address)
    }

    override suspend fun look(): PageLook = withContext(Dispatchers.Main) {
        val json = if (rendererGone.isCompleted) null else evaluateSnapshotScript()
        // The script's string comes back as a JSON literal of that string, "null" where it threw.
        val snapshot = json?.takeIf { it != "null" }?.let { literal -> runCatching { Json.decodeFromString<String>(literal) }.getOrNull() }
        PageLook(snapshot = PageSnapshot.decode(snapshot), isLoaded = isLoaded, hasFailed = hasFailed, isUnreachable = isUnreachable)
    }

    /** What the script answers, or null where the page's process ends before it does. */
    private suspend fun evaluateSnapshotScript(): String? {
        val answer = CompletableDeferred<String?>()
        webView.evaluateJavascript(PAGE_SNAPSHOT_SCRIPT) { result -> answer.complete(result) }
        return select {
            answer.onAwait { it }
            rendererGone.onAwait { null }
        }
    }

    override suspend fun close() = withContext(Dispatchers.Main) {
        if (!rendererGone.isCompleted) {
            webView.stopLoading()
            webView.clearCache(true)
            webView.clearHistory()
        }
        // The removal runs asynchronously, so the jar is written to disk once it has finished, not before.
        CookieManager.getInstance().removeAllCookies { CookieManager.getInstance().flush() }
        WebStorage.getInstance().deleteAllData()
        webView.destroy()
    }

    companion object {

        /** Set once a process, on the main thread: the controller is process-wide. */
        private var isServiceWorkerGuarded = false

        /**
         * The errors the network causes rather than the page: no connection (which Chromium reports as a host it could
         * not look up), a host not found, not answering, or dropping the connection, and a request that timed out.
         */
        private val UNREACHABLE_ERROR_CODES = setOf(
            WebViewClient.ERROR_HOST_LOOKUP,
            WebViewClient.ERROR_CONNECT,
            WebViewClient.ERROR_TIMEOUT,
            WebViewClient.ERROR_IO,
        )

        /** Built on the main thread and laid out at the screen's size, which is what `innerText` and responsive pages measure. */
        suspend fun create(context: Context) = withContext(Dispatchers.Main) {
            val metrics = context.resources.displayMetrics
            val webView = WebView(context)
            webView.measure(
                View.MeasureSpec.makeMeasureSpec(metrics.widthPixels, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(metrics.heightPixels, View.MeasureSpec.EXACTLY),
            )
            webView.layout(0, 0, metrics.widthPixels, metrics.heightPixels)
            if (!isServiceWorkerGuarded) {
                // A service worker's requests never reach the WebViewClient, so a page's worker gets the same refusal.
                ServiceWorkerController.getInstance().setServiceWorkerClient(
                    object : ServiceWorkerClient() {
                        override fun shouldInterceptRequest(request: WebResourceRequest) = refusalOf(request)
                    },
                )
                isServiceWorkerGuarded = true
            }
            WebViewBrowser(webView)
        }
    }
}

/** Null where [request] may go out (a public `https` address, or a `data:` or `blob:` one, which go nowhere), else an empty 403. */
private fun refusalOf(request: WebResourceRequest): WebResourceResponse? {
    val scheme = request.url.scheme?.lowercase()
    return if (scheme == "data" || scheme == "blob" || isPublicHttpsAddress(request.url.toString())) {
        null
    } else {
        WebResourceResponse("text/plain", "utf-8", 403, "Refused", emptyMap(), ByteArray(0).inputStream())
    }
}
