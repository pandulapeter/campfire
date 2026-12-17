/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.abc.implementation

import kotlinx.cinterop.BetaInteropApi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.newSingleThreadContext
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import platform.Foundation.NSString
import platform.Foundation.create
import platform.JavaScriptCore.JSContext
import platform.JavaScriptCore.setObject
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

internal actual fun createAbcScriptEngine(): AbcScriptEngine = JavaScriptCoreAbcScriptEngine()

/**
 * abc2svg in the system's JavaScriptCore, which adds nothing to the app's size, on a thread of its own ([Runner]).
 *
 * JavaScriptCore offers no public way to stop a script, so a render past [AbcScriptEngine.TIME_LIMIT_MILLIS] is
 * abandoned: its thread is left to it, and the next render starts a new thread and context. The limit counts from when
 * the render starts, since one queued behind another is not its fault, and a render that cannot start within it is
 * behind one nobody waits for any more (its caller cancelled), so it abandons that thread itself and starts again.
 * The times are kept on the default dispatcher, whose clock is real even under a test's virtual time.
 */
@OptIn(ExperimentalAtomicApi::class)
private class JavaScriptCoreAbcScriptEngine : AbcScriptEngine {

    private val runner = AtomicReference(Runner())

    override suspend fun render(source: String): String = withContext(Dispatchers.Default) { renderOnRunner(source) }

    private tailrec suspend fun renderOnRunner(source: String): String = attempt(source) ?: renderOnRunner(source)

    /** [source] rendered on the current [Runner], or null where it could not start there and is to be tried again. */
    private suspend fun attempt(source: String): String? {
        val current = runner.load()
        val started = CompletableDeferred<Unit>()
        val rendered = current.scope.async {
            started.complete(Unit)
            current.render(source)
        }
        if (withTimeoutOrNull(AbcScriptEngine.TIME_LIMIT_MILLIS) { started.await() } == null) {
            rendered.cancel()
            abandon(current)
            return null
        }
        return withTimeoutOrNull(AbcScriptEngine.TIME_LIMIT_MILLIS) { rendered.await() } ?: run {
            abandon(current)
            throw AbcScriptTimeout()
        }
    }

    /** Replaces [stuck], unless another render already has: renders run on several threads of the default dispatcher. */
    private fun abandon(stuck: Runner) {
        val next = Runner()
        if (!runner.compareAndSet(stuck, next)) next.close()
    }
}

/**
 * One thread and the context on it, started by its first render: a context's virtual machine locks itself to one thread
 * at a time, and a render holds it for its whole length. The tune and the modules are handed over as values
 * ([AbcScriptGlobals]), never as Kotlin functions, so no Kotlin object lives on in the engine's heap; the system runs
 * scripts there with the JIT off, as on every iPhone app, which still renders a tune in a few milliseconds.
 */
@OptIn(BetaInteropApi::class, DelicateCoroutinesApi::class, ExperimentalCoroutinesApi::class)
private class Runner {

    private val thread = newSingleThreadContext("abc2svg")
    val scope = CoroutineScope(SupervisorJob() + thread)
    private var context: JSContext? = null

    /** Ends the thread of a runner that never rendered; a stuck one's is left to its script. */
    fun close() = thread.close()

    fun render(source: String): String {
        val context = context ?: start().also { context = it }
        context.setObject(source, forKeyedSubscript = NSString.create(string = AbcScriptGlobals.RENDER_INPUT))
        val result = context.evaluateChecked("campfireRender()")
        return checkNotNull(result?.toString_()) { "abc2svg returned nothing" }
    }

    private fun start() = JSContext().apply {
        evaluateChecked(AbcScriptGlobals.PRELUDE)
        setObject(AbcScriptGlobals.modules(abcScripts).mapValues { it.value.value }, forKeyedSubscript = NSString.create(string = AbcScriptGlobals.MODULES))
        evaluateChecked(abcScripts.getValue(AbcScriptGlobals.HOST).value)
        evaluateChecked(abcScripts.getValue(AbcScriptGlobals.CORE).value)
    }

    /** Evaluates [script], throwing what it threw, which JavaScriptCore otherwise only leaves on the context. */
    private fun JSContext.evaluateChecked(script: String) = evaluateScript(script).also {
        exception?.let { thrown ->
            exception = null
            throw IllegalStateException(thrown.toString_())
        }
    }
}
