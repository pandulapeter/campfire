/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalWasmJsInterop::class)

package com.pandulapeter.campfire.abc.implementation

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.await
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.Promise

internal actual fun createAbcScriptEngine(): AbcScriptEngine = WebAbcScriptEngine()

/**
 * abc2svg in a dedicated worker of the browser's, started by the first render and kept for the next: a script cannot be
 * interrupted, so a render past [AbcScriptEngine.TIME_LIMIT_MILLIS] has its worker terminated, which the page's own
 * thread could never be (the tab would freeze). The worker's script is built from text the binary holds (a `blob:`
 * address), so nothing is downloaded for it and the offline copy needs no file of its own. Starting it reads abc2svg
 * once, the one longer pause, on the first tune shown and after a tune that was given up.
 *
 * Renders take turns, so the limit counts one render alone, and one the caller stops waiting for is still seen to its end:
 * terminating its worker would read abc2svg again for the next tune, which every resize and scroll would pay. The tune and the modules are handed over as values
 * ([AbcScriptGlobals]), and every error is caught on the script's side and handed back as text: an exception thrown in
 * a script would reach Kotlin as something no `catch` of an `Exception` catches.
 */
private class WebAbcScriptEngine : AbcScriptEngine {

    private val mutex = Mutex()
    private var worker: JsAny? = null

    override suspend fun render(source: String): String = mutex.withLock {
        withContext(NonCancellable) {
            ask(worker ?: start(), renderMessage(source)) ?: throw AbcScriptTimeout()
        }
    }

    private suspend fun start(): JsAny {
        val started = createAbcWorker().also { worker = it }
        val modules = emptyModules()
        AbcScriptGlobals.modules(abcScripts).forEach { (name, script) -> putModule(modules, name, script.value) }
        val message = startMessage(
            prelude = AbcScriptGlobals.PRELUDE,
            modules = modules,
            host = abcScripts.getValue(AbcScriptGlobals.HOST).value,
            core = abcScripts.getValue(AbcScriptGlobals.CORE).value,
        )
        val failure = ask(started, message) ?: throw IllegalStateException("abc2svg did not start in time")
        if (failure.isNotEmpty()) {
            abandon()
            throw IllegalStateException(failure.removePrefix("\u0000"))
        }
        return started
    }

    /** What [worker] answered [message], or null where it did not within the limit; a worker not answering is terminated. */
    private suspend fun ask(worker: JsAny, message: JsAny): String? {
        val reply = try {
            askAbcWorker(worker, message, AbcScriptEngine.TIME_LIMIT_MILLIS.toInt()).await<JsString?>()
        } catch (throwable: Throwable) {
            abandon()
            throw throwable
        }
        if (reply == null) abandon()
        return reply?.toString()
    }

    private fun abandon() {
        worker?.let(::terminateAbcWorker)
        worker = null
    }
}

/**
 * A worker that evaluates the scripts of a start message (the prelude, the modules, the host, and abc2svg, answering
 * an empty text or the failure) and renders each later message's source, answering what `campfireRender()` returned.
 * Its `blob:` address is made once per page and kept, as every worker started from it reads it.
 */
private fun createAbcWorker(): JsAny = js(
    """{
        if (!globalThis.__campfireAbcWorkerAddress) {
            var script = "onmessage = function (event) {\n" +
                "    var message = event.data, reply;\n" +
                "    try {\n" +
                "        if (message.scripts) {\n" +
                "            (0, eval)(message.scripts[0]);\n" +
                "            Object.assign(campfireModules, message.modules);\n" +
                "            (0, eval)(message.scripts[1]);\n" +
                "            (0, eval)(message.scripts[2]);\n" +
                "            reply = '';\n" +
                "        } else {\n" +
                "            campfireRenderInput = message.source;\n" +
                "            reply = campfireRender();\n" +
                "        }\n" +
                "    } catch (error) {\n" +
                "        reply = '\\u0000' + String(error);\n" +
                "    }\n" +
                "    postMessage(reply);\n" +
                "};\n";
            globalThis.__campfireAbcWorkerAddress = URL.createObjectURL(new Blob([script], { type: 'text/javascript' }));
        }
        return new Worker(globalThis.__campfireAbcWorkerAddress);
    }"""
)

/** Posts [message] to [worker], resolving to its answer, or to null once [limitMillis] pass without one. */
private fun askAbcWorker(worker: JsAny, message: JsAny, limitMillis: Int): Promise<JsString?> = js(
    """new Promise(function (resolve) {
        var timer = setTimeout(function () { resolve(null); }, limitMillis);
        worker.onmessage = function (event) { clearTimeout(timer); resolve(event.data); };
        worker.onerror = function (event) {
            event.preventDefault();
            clearTimeout(timer);
            resolve('\u0000' + (event.message || 'abc2svg stopped'));
        };
        worker.postMessage(message);
    })"""
)

private fun terminateAbcWorker(worker: JsAny): Unit = js("worker.terminate()")

private fun emptyModules(): JsAny = js("({})")

private fun putModule(modules: JsAny, name: String, source: String): Unit = js("{ modules[name] = source; }")

private fun startMessage(prelude: String, modules: JsAny, host: String, core: String): JsAny = js("({ scripts: [prelude, host, core], modules: modules })")

private fun renderMessage(source: String): JsAny = js("({ source: source })")
