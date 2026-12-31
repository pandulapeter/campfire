/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.testing.dropbox

import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.decodeURLQueryComponent
import io.ktor.http.headers
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Answers a request the provider sends, in Dropbox's own shapes (as recorded), applying it to [dropbox]: the calls of the
 * provider's `dropbox` package, each at the host it belongs to, and nothing else, which fails the test.
 */
internal suspend fun MockRequestHandleScope.handleDropbox(dropbox: FakeDropbox, request: HttpRequestData): HttpResponseData {
    val call = request.url.encodedPath.removePrefix("/2/").removePrefix("/")
    require(request.method.value == "POST" && request.url.protocol.name == "https" && request.url.host == hostOf(call)) {
        "FakeDropbox does not know ${request.method.value} ${request.url}"
    }
    val described = FakeDropboxRequest(
        call = call,
        argument = argumentOf(call, request),
        parameters = request.url.parameters.entries().associate { (key, values) -> key to values.first() },
    )
    dropbox.beforeRequest(described)
    val refusal = dropbox.locked {
        requests += described
        answerInstead(described)?.let(::errorAnswer)
    }
    val answer = refusal
        // Waited for outside the lock, since what ends the wait is another request.
        ?: if (call == LONGPOLL) dropbox.longpoll(described) else dropbox.locked { route(request, described) }
    if (dropbox.landsThenTimesOut(described)) throw SocketTimeoutException("The answer never came.")
    return respond(
        content = answer.body,
        status = HttpStatusCode.fromValue(answer.status),
        headers = headers { answer.headers.forEach { (name, value) -> append(name, value) } },
    )
}

private fun hostOf(call: String) = when (call) {
    UPLOAD, DOWNLOAD -> "content.dropboxapi.com"
    LONGPOLL -> "notify.dropboxapi.com"
    else -> "api.dropboxapi.com"
}

/** The call's argument: JSON in a header where the body is a file's, a form at the token endpoint, and otherwise the body. */
private fun argumentOf(call: String, request: HttpRequestData): JsonObject = when (call) {
    UPLOAD, DOWNLOAD -> request.headers.getAll("Dropbox-API-Arg")!!.single().let { argument ->
        require(argument.all { it in ' '..'~' }) { "A header takes ASCII alone: $argument" }
        Json.parseToJsonElement(argument).jsonObject
    }
    TOKEN -> JsonObject(
        request.bytes().decodeToString().split('&').associate {
            it.substringBefore('=').decodeURLQueryComponent() to JsonPrimitive(it.substringAfter('=').decodeURLQueryComponent())
        },
    )
    else -> request.bytes().decodeToString().let { if (it.isEmpty()) JsonObject(emptyMap()) else Json.parseToJsonElement(it).jsonObject }
}

private suspend fun FakeDropbox.longpoll(request: FakeDropboxRequest): Answer {
    val hasChanges = awaitChange(cursor = request.text("cursor")!!, timeoutMillis = request.argument.getValue("timeout").jsonPrimitive.int * 1000L)
    return if (hasChanges == null) conflict("reset") else ok { put("changes", hasChanges) }
}

private fun FakeDropbox.route(request: HttpRequestData, described: FakeDropboxRequest): Answer {
    if (described.call == TOKEN) return token(described)
    val token = request.headers["Authorization"]?.removePrefix("Bearer ")
    refusalOf(token)?.let { return errorAnswer(FakeDropboxError(status = 401, summary = it)) }
    return when (described.call) {
        "auth/token/revoke" -> revoke(token!!).let { Answer(200, "null") }
        "users/get_current_account" -> ok {
            put("account_id", ACCOUNT_ID)
            putJsonObject("name") { put("display_name", "Test User") }
            put("email", "test@example.com")
        }
        "files/list_folder" -> {
            require(described.path == "" && described.argument["recursive"] == JsonPrimitive(true) && described.argument["include_deleted"] == JsonPrimitive(false)) {
                "FakeDropbox lists the whole folder alone: ${described.argument}"
            }
            pageAnswer(cursor = null)
        }
        "files/list_folder/continue" -> pageAnswer(cursor = described.text("cursor")!!)
        UPLOAD -> upload(described, request.bytes())
        DOWNLOAD -> downloaded(described.path!!)?.let { file ->
            Answer(200, file.bytes!!, mapOf("Content-Type" to "application/octet-stream", "Dropbox-API-Result" to json { putMetadata(file) }.toString()))
        } ?: conflict("path/not_found")
        "files/get_metadata" -> entry(described.path!!)?.let { ok { putEntry(it) } } ?: conflict("path/not_found")
        "files/delete_v2" -> entry(described.path!!)?.let { entry ->
            delete(entry.path)
            ok { putJsonObject("metadata") { putEntry(entry) } }
        } ?: conflict("path_lookup/not_found")
        "files/delete_batch" -> deleteBatch(described)
        "files/delete_batch/check" -> checkBatch(described)
        "files/list_revisions" -> listRevisions(described)
        "files/restore" -> restore(described.path!!, described.text("rev")!!)?.let { ok { putMetadata(it) } } ?: conflict("invalid_revision")
        "sharing/create_shared_link_with_settings" -> when {
            fileAt(described.path!!) == null -> conflict("path/not_found")
            createLink(described.path!!) == null -> conflict("shared_link_already_exists")
            else -> ok { putLink(entry(described.path!!)!!, linkOf(described.path!!)!!) }
        }
        "sharing/list_shared_links" -> if (fileAt(described.path!!) == null) {
            conflict("path/not_found")
        } else {
            ok {
                put("has_more", false)
                putJsonArray("links") { linkOf(described.path!!)?.let { link -> addJsonObject { putLink(entry(described.path!!)!!, link) } } }
            }
        }
        else -> throw IllegalArgumentException("FakeDropbox does not know ${described.call}")
    }
}

/** Dropbox's token endpoint: a renewal answers no refresh token, and what it refuses is a 400 in OAuth's own shape. */
private fun FakeDropbox.token(request: FakeDropboxRequest): Answer {
    val isExchange = request.text("grant_type") == "authorization_code"
    val refreshToken = if (isExchange) grant() else request.text("refresh_token")
    val accessToken = renew(refreshToken) ?: return Answer(400, json { put("error", "invalid_grant") }.toString())
    return ok {
        put("access_token", accessToken)
        put("token_type", "bearer")
        put("expires_in", 14_400)
        if (isExchange) {
            put("refresh_token", refreshToken)
            put("account_id", ACCOUNT_ID)
        }
    }
}

private fun FakeDropbox.fileAt(path: String) = entry(path)?.takeIf { !it.isFolder }

/** The file at [path], or the version `rev:` and a revision name, a deleted file's too. */
private fun FakeDropbox.downloaded(path: String) = if (path.startsWith("rev:")) version(path.removePrefix("rev:")) else fileAt(path)

private fun FakeDropbox.pageAnswer(cursor: String?): Answer {
    val page = page(cursor) ?: return conflict("reset")
    return ok {
        putJsonArray("entries") {
            page.entries.forEach { (entry, isDeleted) ->
                addJsonObject {
                    if (isDeleted) {
                        put(".tag", "deleted")
                        putNames(entry)
                    } else {
                        putEntry(entry)
                    }
                }
            }
        }
        put("cursor", page.cursor)
        put("has_more", page.hasMore)
    }
}

private fun FakeDropbox.upload(request: FakeDropboxRequest, bytes: ByteArray): Answer {
    val mode = request.argument.getValue("mode").jsonObject
    require(request.argument["autorename"] == JsonPrimitive(false)) { "Autorename would make up a name." }
    require(request.argument["mute"] == JsonPrimitive(true)) { "Dropbox would notify the user of every file synced." }
    val expectedRevision = mode["update"]?.jsonPrimitive?.contentOrNull
    if (expectedRevision != null && !isRevision(expectedRevision)) return malformed(request, expectedRevision)
    return upload(request.path!!, bytes, expectedRevision)?.let { ok { putMetadata(it) } } ?: Answer(
        status = 409,
        // An upload's conflict carries its reason under a name of its own, unlike every other call's.
        text = json {
            putJsonObject("error") {
                put(".tag", "path")
                put("reason", tagged("conflict/file"))
            }
            put("error_summary", "path/conflict/file/")
        }.toString(),
    )
}

/** A job is always answered as one to ask about, however small, as it was each time. */
private fun FakeDropbox.deleteBatch(request: FakeDropboxRequest): Answer {
    val deletions = request.argument.getValue("entries").jsonArray.map { entry ->
        FakeDropboxDeletion(
            path = entry.jsonObject.getValue("path").jsonPrimitive.content,
            expectedRevision = entry.jsonObject["parent_rev"]?.jsonPrimitive?.content,
        )
    }
    deletions.firstNotNullOfOrNull { deletion -> deletion.expectedRevision?.takeIf { !isRevision(it) } }?.let { return malformed(request, it) }
    return ok {
        put(".tag", "async_job_id")
        put("async_job_id", startDeletion(request, deletions))
    }
}

private fun FakeDropbox.checkBatch(request: FakeDropboxRequest): Answer {
    val outcomes = checkDeletion(request.text("async_job_id")!!) ?: return ok { put(".tag", "in_progress") }
    return ok {
        put(".tag", "complete")
        putJsonArray("entries") {
            outcomes.forEach { refusal ->
                addJsonObject {
                    put(".tag", if (refusal.isEmpty()) "success" else "failure")
                    if (refusal.isNotEmpty()) put("failure", tagged(refusal))
                }
            }
        }
    }
}

private fun FakeDropbox.listRevisions(request: FakeDropboxRequest): Answer {
    val revisions = revisionsOf(request.path!!).ifEmpty { return conflict("path/not_found") }
    return ok {
        put("is_deleted", entry(request.path!!) == null)
        putJsonArray("entries") { revisions.take(request.argument.getValue("limit").jsonPrimitive.int).forEach { addJsonObject { putMetadata(it) } } }
        put("has_more", false)
    }
}

private fun JsonObjectBuilder.putEntry(entry: FakeDropboxEntry) {
    put(".tag", if (entry.isFolder) "folder" else "file")
    if (entry.isFolder) putNames(entry) else putMetadata(entry)
}

private fun JsonObjectBuilder.putMetadata(file: FakeDropboxEntry) {
    putNames(file)
    put("rev", file.revision)
    put("size", file.bytes!!.size)
    put("content_hash", file.contentHash)
}

private fun JsonObjectBuilder.putNames(entry: FakeDropboxEntry) {
    put("name", entry.name)
    put("path_lower", entry.lowerPath)
    put("path_display", entry.path)
}

private fun JsonObjectBuilder.putLink(file: FakeDropboxEntry, link: FakeDropboxLink) {
    putEntry(file)
    put("url", "https://www.dropbox.com/scl/fi/${link.fileId}/${file.name}?rlkey=${link.key}&dl=0")
    putJsonObject("link_permissions") {
        putJsonObject("resolved_visibility") { put(".tag", "public") }
        putJsonObject("effective_audience") { put(".tag", "public") }
    }
}

private class Answer(val status: Int, val body: ByteArray, val headers: Map<String, String>) {
    constructor(status: Int, text: String, headers: Map<String, String> = mapOf("Content-Type" to "application/json")) : this(status, text.encodeToByteArray(), headers)
}

private fun json(build: JsonObjectBuilder.() -> Unit) = buildJsonObject(build)

private fun ok(build: JsonObjectBuilder.() -> Unit) = Answer(200, json(build).toString())

private fun conflict(summary: String) = errorAnswer(FakeDropboxError(status = 409, summary = summary))

/** A 400 is plain text, unlike every other refusal. */
private fun malformed(request: FakeDropboxRequest, revision: String) =
    Answer(400, "Error in call to API function \"${request.call}\": 'parent_rev' is not well-formed: \"$revision\"", mapOf("Content-Type" to "text/plain; charset=utf-8"))

/** A 429 has its reason and its wait in `error`, and an empty summary. */
private fun errorAnswer(error: FakeDropboxError) = if (error.retryAfterSeconds != null) {
    Answer(
        status = error.status,
        text = json {
            putJsonObject("error") {
                put("reason", tagged(error.summary))
                put("retry_after", error.retryAfterSeconds)
            }
            put("error_summary", "")
        }.toString(),
        headers = mapOf("Content-Type" to "application/json", "Retry-After" to error.retryAfterSeconds.toString()),
    )
} else {
    Answer(
        status = error.status,
        text = json {
            put("error", tagged(error.summary))
            put("error_summary", error.summary + "/")
        }.toString(),
    )
}

/** `path_lookup/not_found` as the tagged union it sums up: `{".tag":"path_lookup","path_lookup":{".tag":"not_found"}}`. */
private fun tagged(summary: String): JsonObject = json {
    val tag = summary.substringBefore('/')
    put(".tag", tag)
    if ('/' in summary) put(tag, tagged(summary.substringAfter('/')))
}

private fun HttpRequestData.bytes() = (body as? OutgoingContent.ByteArrayContent)?.bytes() ?: ByteArray(0)

private const val UPLOAD = "files/upload"
private const val DOWNLOAD = "files/download"
private const val LONGPOLL = "files/list_folder/longpoll"
private const val TOKEN = "oauth2/token"
private const val ACCOUNT_ID = "dbid:fake-account"
