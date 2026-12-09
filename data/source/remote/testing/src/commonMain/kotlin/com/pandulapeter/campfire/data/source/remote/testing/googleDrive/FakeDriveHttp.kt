/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.testing.googleDrive

import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.content.OutgoingContent
import io.ktor.http.Headers
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import io.ktor.http.decodeURLQueryComponent
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Answers a request the provider sends, in Drive's own shapes (as S7 saw them), applying it to [FakeDrive]: the REST
 * calls of `DriveRequests`, the anonymous media download a shared link makes, the token endpoint, and nothing else,
 * which fails the test.
 */
internal suspend fun MockRequestHandleScope.handleDrive(drive: FakeDrive, request: HttpRequestData): HttpResponseData {
    val url = request.url
    val path = url.encodedPath
    val parameters = url.parameters.entries().associate { (key, values) -> key to values.first() }
    val fileId = FILE_PATH.find(path)?.groupValues?.get(2)?.takeIf { it != "generateIds" }
    val described = FakeDriveRequest(method = request.method.value, path = path, parameters = parameters, fileId = fileId)
    drive.beforeRequest(described)
    val answer = drive.locked {
        requests += described
        answerInstead(described)?.let { error -> return@locked error(error.status, error.reason) }
        route(request, described)
    }
    if (drive.landsThenTimesOut(described)) throw SocketTimeoutException("The answer never came.")
    return respond(content = answer.body, status = HttpStatusCode.fromValue(answer.status), headers = answer.headers)
}

private fun FakeDrive.route(request: HttpRequestData, described: FakeDriveRequest): Answer {
    val authorization = request.headers["Authorization"]
    val authorized = authorization?.startsWith("Bearer ") == true
    val path = described.path
    val parameters = described.parameters
    val id = described.fileId
    if (described.method == "POST" && path == "/token") {
        tokenRequests += request.text().split('&').associate { it.substringBefore('=').decodeURLQueryComponent() to it.substringAfter('=').decodeURLQueryComponent() }
        return token()
    }
    if (authorized && authorization.removePrefix("Bearer ") in refusedTokens) return error(401, "authError")
    if (!authorized && !(path.startsWith(API_PATH + "/files/") && parameters["alt"] == "media" && parameters["key"] != null)) {
        return error(if (parameters["alt"] == "media") 403 else 401, "authError")
    }
    return when {
        described.method == "GET" && path == "$API_PATH/files" -> list(parameters)
        described.method == "GET" && path == "$API_PATH/files/generateIds" ->
            ok(buildJsonObject { put("ids", buildJsonArray { generateIds(parameters["count"]?.toInt() ?: 10).forEach { add(JsonPrimitive(it)) } }) })
        described.method == "GET" && path == "$API_PATH/changes/startPageToken" -> ok(buildJsonObject { put("startPageToken", startPageToken.toString()) })
        described.method == "GET" && path == "$API_PATH/changes" -> changes(parameters)
        described.method == "GET" && path == "$API_PATH/about" ->
            ok(
                buildJsonObject {
                    put(
                        "user",
                        buildJsonObject {
                            put("permissionId", ACCOUNT_ID)
                            put("displayName", "Test User")
                            put("emailAddress", "test@example.com")
                        },
                    )
                },
            )
        described.method == "GET" && id != null && parameters["alt"] == "media" -> media(id, anonymous = !authorized)
        described.method == "GET" && id != null -> file(id)?.let { ok(jsonOf(it, parameters["fields"])) } ?: notFound()
        described.method == "POST" && path == "$API_PATH/files" ->
            createFrom(JsonObject(Json.parseToJsonElement(request.text()).jsonObject), bytes = null, fields = parameters["fields"])
        described.method == "POST" && path == "$UPLOAD_PATH/files" && parameters["uploadType"] == "multipart" ->
            multipart(request).let { (metadata, bytes) -> createFrom(metadata, bytes, fields = parameters["fields"]) }
        described.method == "POST" && path == "$UPLOAD_PATH/files" && parameters["uploadType"] == "resumable" -> startSession(request, fileId = null)
        described.method == "PATCH" && path.startsWith("$UPLOAD_PATH/files/") && parameters["uploadType"] == "resumable" -> startSession(request, fileId = id)
        described.method == "PUT" && path == "$UPLOAD_PATH/files" -> finishSession(parameters.getValue("upload_id"), request.bytes())
        described.method == "PATCH" && path.startsWith("$UPLOAD_PATH/files/") ->
            multipart(request).let { (_, bytes) -> update(id!!, bytes = bytes)?.let { ok(jsonOf(it, parameters["fields"])) } ?: notFound() }
        described.method == "PATCH" && id != null -> patch(id, request.text(), parameters)
        described.method == "DELETE" && id != null -> if (delete(id)) Answer(204, "") else notFound()
        described.method == "POST" && path.endsWith("/permissions") && id != null ->
            if (share(id)) {
                ok(
                    buildJsonObject {
                        put("id", "anyoneWithLink")
                        put("type", "anyone")
                        put("role", "reader")
                    },
                )
            } else {
                notFound()
            }
        else -> throw IllegalArgumentException("FakeDrive does not know ${described.method} $path")
    }
}

private fun FakeDrive.list(parameters: Map<String, String>): Answer {
    val query = parameters.getValue("q")
    val files = CHILDREN_QUERY.matchEntire(query)?.let { listedChildren(it.groupValues[1], trashed = it.groupValues[2] == "true") }
        ?: MARK_QUERY.matchEntire(query)?.let { foldersMarked(it.groupValues[1]) }
        ?: throw IllegalArgumentException("FakeDrive does not know the query $query")
    val pageSize = parameters["pageSize"]?.toInt() ?: 100
    val offset = parameters["pageToken"]?.toInt() ?: 0
    val page = files.drop(offset).take(pageSize)
    return ok(
        buildJsonObject {
            put("files", buildJsonArray { page.forEach { add(jsonOf(it)) } })
            put("incompleteSearch", isListingIncomplete)
            if (offset + pageSize < files.size) put("nextPageToken", (offset + pageSize).toString())
        },
    )
}

/** Google's token endpoint, for an exchange or a renewal alike: tokens that outlive any test, with [FakeDrive.grantedScope]. */
private fun FakeDrive.token() = ok(
    buildJsonObject {
        put("access_token", "access")
        put("refresh_token", "refresh")
        put("expires_in", 3600)
        put("scope", grantedScope)
    },
)

private fun FakeDrive.changes(parameters: Map<String, String>): Answer {
    val token = parameters.getValue("pageToken").toIntOrNull() ?: return error(400, "invalidPageToken")
    if (token > startPageToken) return error(400, "invalidPageToken")
    return ok(
        buildJsonObject {
            put(
                "changes",
                buildJsonArray {
                    changesFrom(token).forEach { (id, file) ->
                        add(
                            buildJsonObject {
                                put("fileId", id)
                                put("removed", file == null)
                                if (file != null) put("file", jsonOf(file))
                            },
                        )
                    }
                },
            )
            put("newStartPageToken", startPageToken.toString())
        },
    )
}

private fun FakeDrive.media(id: String, anonymous: Boolean): Answer {
    val file = file(id)?.takeUnless { anonymous && (!it.isPublic || it.trashed) } ?: return notFound()
    return Answer(200, file.bytes ?: return error(403, "fileNotDownloadable"), headersOf("Content-Length", file.bytes.size.toString()))
}

private fun FakeDrive.createFrom(metadata: JsonObject, bytes: ByteArray?, fields: String?): Answer {
    val id = metadata["id"]?.jsonPrimitive?.contentOrNull
    if (id != null && isSpent(id)) return error(400, "invalid")
    val created = create(
        id = id,
        name = metadata.getValue("name").jsonPrimitive.content,
        parentId = metadata["parents"]?.jsonArray?.firstOrNull()?.jsonPrimitive?.content,
        bytes = bytes,
        mimeType = metadata["mimeType"]?.jsonPrimitive?.content ?: "application/octet-stream",
        appProperties = metadata["appProperties"]?.jsonObject?.mapValues { it.value.jsonPrimitive.content }.orEmpty(),
    ) ?: return error(409, "fileIdInUse")
    return ok(jsonOf(created, fields))
}

private fun FakeDrive.patch(id: String, body: String, parameters: Map<String, String>): Answer {
    val metadata = Json.parseToJsonElement(body).jsonObject
    val updated = update(
        id = id,
        name = metadata["name"]?.jsonPrimitive?.content,
        trashed = metadata["trashed"]?.jsonPrimitive?.boolean,
        appProperties = metadata["appProperties"]?.jsonObject?.mapValues { it.value.jsonPrimitive.contentOrNull }.orEmpty(),
        addParents = parameters["addParents"]?.split(',').orEmpty(),
        removeParents = parameters["removeParents"]?.split(',').orEmpty(),
    ) ?: return notFound()
    return ok(jsonOf(updated, parameters["fields"]))
}

private fun FakeDrive.startSession(request: HttpRequestData, fileId: String?): Answer {
    val sessionId = "session${uploadSessions.size}"
    uploadSessions[sessionId] = FakeDriveUploadSession(
        fileId = fileId,
        metadata = Json.parseToJsonElement(request.text()).jsonObject,
        fields = request.url.parameters["fields"],
    )
    return Answer(200, "", headersOf("Location", "https://www.googleapis.com$UPLOAD_PATH/files?uploadType=resumable&upload_id=$sessionId"))
}

private fun FakeDrive.finishSession(sessionId: String, bytes: ByteArray): Answer {
    val session = uploadSessions.getValue(sessionId)
    if (session.fileId != null) return update(session.fileId, bytes = bytes)?.let { ok(jsonOf(it, session.fields)) } ?: notFound()
    return createFrom(session.metadata, bytes, session.fields)
}

/** The metadata and the media of a `multipart/related` body, the boundary read from its content type. */
private fun multipart(request: HttpRequestData): Pair<JsonObject, ByteArray> {
    val boundary = request.body.contentType?.parameter("boundary") ?: throw IllegalArgumentException("No boundary")
    val body = request.bytes()
    val delimiter = "--$boundary".encodeToByteArray()
    val starts = body.indicesOf(delimiter)
    val parts = starts.zipWithNext { start, end -> body.copyOfRange(start + delimiter.size, end) }.map { part ->
        val separator = part.indicesOf("\r\n\r\n".encodeToByteArray()).first()
        part.copyOfRange(separator + 4, part.size - 2)
    }
    return Json.parseToJsonElement(parts[0].decodeToString()).jsonObject to parts[1]
}

private fun ByteArray.indicesOf(needle: ByteArray) = (0..size - needle.size).filter { start -> needle.indices.all { this[start + it] == needle[it] } }

private fun HttpRequestData.bytes() = (body as? OutgoingContent.ByteArrayContent)?.bytes() ?: ByteArray(0)

private fun HttpRequestData.text() = bytes().decodeToString()

/**
 * The file in Drive's shape, as a single file's answer carries it: only the top-level fields [fields] names, Drive's
 * default ones where it names none. A listing's and the change feed's entries are written whole, by the overload
 * without a mask.
 */
private fun FakeDrive.jsonOf(file: FakeDriveFile, fields: String?) = JsonObject(
    jsonOf(file).filterKeys { it in (fields?.split(',')?.map { field -> field.trim() } ?: DEFAULT_FIELDS) },
)

private fun FakeDrive.jsonOf(file: FakeDriveFile) = with(file) {
    buildJsonObject {
    put("kind", "drive#file")
    put("id", id)
    put("name", name)
    put("mimeType", mimeType)
    put("parents", buildJsonArray { parents.forEach { add(JsonPrimitive(it)) } })
    put("trashed", trashed)
    put("createdTime", createdTime)
    if (appProperties.isNotEmpty()) put("appProperties", buildJsonObject { appProperties.forEach { (key, value) -> put(key, value) } })
    if (bytes != null) {
        put("headRevisionId", headRevisionId)
        put("size", bytes.size.toString())
        if (id !in withoutChecksum) sha256?.let { put("sha256Checksum", it) }
    }
    }
}

private class Answer(val status: Int, val body: ByteArray, val headers: Headers = headersOf("Content-Type", "application/json")) {
    constructor(status: Int, text: String, headers: Headers = headersOf("Content-Type", "application/json")) : this(status, text.encodeToByteArray(), headers)
}

private fun ok(json: JsonObject) = Answer(200, json.toString())

private fun notFound() = error(404, "notFound")

private fun error(status: Int, reason: String) = Answer(
    status,
    buildJsonObject {
        put(
            "error",
            buildJsonObject {
                put("code", status)
                put("message", reason)
                put(
                    "errors",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("reason", reason)
                                put("domain", "global")
                            },
                        )
                    },
                )
            },
        )
    }.toString(),
)

private const val API_PATH = "/drive/v3"
private const val UPLOAD_PATH = "/upload/drive/v3"
private const val ACCOUNT_ID = "fake-permission-id"
private val DEFAULT_FIELDS = listOf("kind", "id", "name", "mimeType")
private val FILE_PATH = Regex("^(/upload)?/drive/v3/files/([^/]+)")
private val CHILDREN_QUERY = Regex("""'([^']+)' in parents and trashed = (true|false)""")
private val MARK_QUERY = Regex("""appProperties has \{ key='campfire' and value='([^']+)' \} and trashed = false""")
