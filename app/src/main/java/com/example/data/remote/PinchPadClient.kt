package com.example.data.remote

import android.util.Log
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

suspend fun handleNetworkDiagnostics(response: HttpResponse) {
    if (response.status.value == 400) {
        val responseBody = response.bodyAsText()
        try {
            val errorDetails = Json { ignoreUnknownKeys = true }.decodeFromString<ValidationExceptionResponse>(responseBody)
            Log.e("PinchPadClient", "🚨 [VALIDATION ERROR 400]: ${errorDetails.error}")
            errorDetails.details.forEach { issue ->
                Log.e("PinchPadClient", "  → Field [${issue.path}]: ${issue.message}")
            }
        } catch (e: Exception) {
            Log.e("PinchPadClient", "🚨 [HTTP 400 RAW]: $responseBody", e)
        }
    }
}

class PinchPadClient(
    private val baseUrl: String, // Format: http://192.168.1.150:8282 or https://domain.com
    private val onUnauthorized: (() -> Unit)? = null,
    engine: io.ktor.client.engine.HttpClientEngine? = null
) {
    // 🛡️ Security Check: Ensure standard JSON parser ignores unknown elements (stability lock)
    private val jsonConfig = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
        explicitNulls = false
    }

    private val client = if (engine != null) {
        HttpClient(engine) {
            install(ContentNegotiation) {
                json(jsonConfig)
            }
            defaultRequest {
                header("X-API-Version", "1.0")
                header("X-Client-Version", "1.0")
                header("Accept-Version", "v1")
                
                val parsedUrl = io.ktor.http.Url(baseUrl)
                url.protocol = parsedUrl.protocol
                url.host = parsedUrl.host
                url.port = parsedUrl.port
                val baseSegments = parsedUrl.pathSegments.filter { it.isNotEmpty() }
                if (baseSegments.isNotEmpty()) {
                    val originalSegments = url.pathSegments.filter { it.isNotEmpty() }
                    url.pathSegments = baseSegments + originalSegments
                }
            }
            HttpResponseValidator {
                validateResponse { response ->
                    if (response.status == HttpStatusCode.Unauthorized || response.status == HttpStatusCode.Forbidden) {
                        onUnauthorized?.invoke()
                    }
                }
            }
        }
    } else {
        HttpClient {
            install(ContentNegotiation) {
                json(jsonConfig)
            }
            defaultRequest {
                header("X-API-Version", "1.0")
                header("X-Client-Version", "1.0")
                header("Accept-Version", "v1")
                
                val parsedUrl = io.ktor.http.Url(baseUrl)
                url.protocol = parsedUrl.protocol
                url.host = parsedUrl.host
                url.port = parsedUrl.port
                val baseSegments = parsedUrl.pathSegments.filter { it.isNotEmpty() }
                if (baseSegments.isNotEmpty()) {
                    val originalSegments = url.pathSegments.filter { it.isNotEmpty() }
                    url.pathSegments = baseSegments + originalSegments
                }
            }
            HttpResponseValidator {
                validateResponse { response ->
                    if (response.status == HttpStatusCode.Unauthorized || response.status == HttpStatusCode.Forbidden) {
                        onUnauthorized?.invoke()
                    }
                }
            }
        }
    }

    /**
     * 1. Public Health Check
     */
    suspend fun getHealth(): Result<HealthResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val response: HttpResponse = client.get("api/health")
            if (response.status == HttpStatusCode.OK) {
                response.body<HealthResponse>()
            } else {
                throw Exception("Health check failed with status: ${response.status}")
            }
        }
    }

    /**
     * 2. Authentication Handshake
     */
    suspend fun authenticate(rawHumanKey: String): Result<SessionData> = withContext(Dispatchers.IO) {
        runCatching {
            val keyHash = ClawCrypto.hashHumanKey(rawHumanKey)
            val requestBody = TokenRequest(type = if (rawHumanKey.startsWith("hu-")) "human" else "agent", keyHash = keyHash)
            
            val response: HttpResponse = client.post("api/auth/token") {
                contentType(ContentType.Application.Json)
                setBody(requestBody)
            }

            if (response.status == HttpStatusCode.Created || response.status == HttpStatusCode.OK) {
                val tokenResponse = response.body<TokenResponse>()
                if (tokenResponse.success && tokenResponse.data != null) {
                    tokenResponse.data
                } else {
                    throw Exception(tokenResponse.error ?: "Authentication failed: Unknown error")
                }
            } else {
                throw Exception("Auth request failed: ${response.status.value}")
            }
        }
    }

    // ─── NOTES (PEARLS) CLIENT ───────────────────────────────────────────────

    /**
     * 3. Fetch Notes (Pearls)
     */
    suspend fun fetchNotes(
        sessionToken: String,
        limit: Int = 100,
        page: Int = 1,
        offset: Int? = null
    ): Result<NotesResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val response: HttpResponse = client.get("api/notes") {
                header(HttpHeaders.Authorization, "Bearer $sessionToken")
                parameter("limit", limit)
                parameter("page", page)
                offset?.let { parameter("offset", it) }
            }

            if (response.status == HttpStatusCode.OK) {
                response.body<NotesResponse>()
            } else {
                throw Exception("Fetch notes failed: ${response.status.value}")
            }
        }
    }

    /**
     * 4. Create Note (Pearl)
     */
    suspend fun createNote(
        sessionToken: String,
        noteRequest: NoteCreateRequest
    ): Result<Note> = withContext(Dispatchers.IO) {
        runCatching {
            val response: HttpResponse = client.post("api/notes") {
                header(HttpHeaders.Authorization, "Bearer $sessionToken")
                contentType(ContentType.Application.Json)
                setBody(noteRequest.sanitize())
            }
            handleNetworkDiagnostics(response)
            
            if (response.status == HttpStatusCode.Created || response.status == HttpStatusCode.OK) {
                val res = response.body<NoteSingleResponse>()
                res.data
            } else {
                throw Exception("Create note failed: ${response.status.value}")
            }
        }
    }

    /**
     * 5. Update Note (Pearl)
     */
    suspend fun updateNote(
        sessionToken: String,
        noteId: String,
        noteRequest: NoteUpdateRequest
    ): Result<Note> = withContext(Dispatchers.IO) {
        runCatching {
            // 🛡️ Security Check: Pot Removal Invariant
            // explicitNulls = true is strictly required here to explicitly send "pot_id": null 
            // when un-potting a note, otherwise the server will omit the field and ignore the change.
            val updateJsonConfig = Json {
                ignoreUnknownKeys = true
                encodeDefaults = true
                explicitNulls = true
            }
            val jsonPayload = updateJsonConfig.encodeToString(NoteUpdateRequest.serializer(), noteRequest.sanitize())

            val response: HttpResponse = client.put("api/notes/$noteId") {
                header(HttpHeaders.Authorization, "Bearer $sessionToken")
                contentType(ContentType.Application.Json)
                setBody(jsonPayload)
            }
            handleNetworkDiagnostics(response)

            if (response.status == HttpStatusCode.OK) {
                val res = response.body<NoteSingleResponse>()
                res.data
            } else {
                throw Exception("Update note failed: ${response.status.value}")
            }
        }
    }

    /**
     * 6. Toggle Starred Status
     */
    suspend fun toggleStarred(
        sessionToken: String,
        noteId: String,
        starred: Boolean
    ): Result<Note> = withContext(Dispatchers.IO) {
        runCatching {
            val response: HttpResponse = client.patch("api/notes/$noteId/starred") {
                header(HttpHeaders.Authorization, "Bearer $sessionToken")
                contentType(ContentType.Application.Json)
                setBody(mapOf("value" to if (starred) 1 else 0))
            }

            if (response.status == HttpStatusCode.OK) {
                response.body<NoteSingleResponse>().data
            } else {
                throw Exception("Toggle starred failed: ${response.status.value}")
            }
        }
    }

    /**
     * 7. Toggle Pinned Status
     */
    suspend fun togglePinned(
        sessionToken: String,
        noteId: String,
        pinned: Boolean
    ): Result<Note> = withContext(Dispatchers.IO) {
        runCatching {
            val response: HttpResponse = client.patch("api/notes/$noteId/pinned") {
                header(HttpHeaders.Authorization, "Bearer $sessionToken")
                contentType(ContentType.Application.Json)
                setBody(mapOf("value" to if (pinned) 1 else 0))
            }

            if (response.status == HttpStatusCode.OK) {
                response.body<NoteSingleResponse>().data
            } else {
                throw Exception("Toggle pinned failed: ${response.status.value}")
            }
        }
    }

    /**
     * 8. Delete Note (Pearl)
     */
    suspend fun deleteNote(sessionToken: String, noteId: String): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val response: HttpResponse = client.delete("api/notes/$noteId") {
                header(HttpHeaders.Authorization, "Bearer $sessionToken")
            }
            response.status == HttpStatusCode.OK
        }
    }

    /**
     * 9. Fetch Census Counts
     */
    suspend fun fetchCounts(sessionToken: String): Result<NoteCounts> = withContext(Dispatchers.IO) {
        runCatching {
            val response: HttpResponse = client.get("api/notes/counts") {
                header(HttpHeaders.Authorization, "Bearer $sessionToken")
            }
            if (response.status == HttpStatusCode.OK) {
                response.body<CountsResponse>().data
            } else {
                throw Exception("Fetch counts failed: ${response.status.value}")
            }
        }
    }

    // ─── POTS (FOLDERS) CLIENT ───────────────────────────────────────────────

    /**
     * 10. Fetch Pots
     */
    suspend fun fetchPots(sessionToken: String): Result<List<Pot>> = withContext(Dispatchers.IO) {
        runCatching {
            val response: HttpResponse = client.get("api/pots") {
                header(HttpHeaders.Authorization, "Bearer $sessionToken")
            }
            if (response.status == HttpStatusCode.OK) {
                response.body<PotsResponse>().data
            } else {
                throw Exception("Fetch pots failed: ${response.status.value}")
            }
        }
    }

    /**
     * 11. Create Pot (Folder)
     */
    suspend fun createPot(
        sessionToken: String,
        potRequest: PotCreateRequest
    ): Result<Pot> = withContext(Dispatchers.IO) {
        runCatching {
            val response: HttpResponse = client.post("api/pots") {
                header(HttpHeaders.Authorization, "Bearer $sessionToken")
                contentType(ContentType.Application.Json)
                setBody(potRequest)
            }
            handleNetworkDiagnostics(response)
            
            if (response.status == HttpStatusCode.Created || response.status == HttpStatusCode.OK) {
                val res = response.body<PotSingleResponse>()
                res.data
            } else {
                throw Exception("Create pot failed: ${response.status.value}")
            }
        }
    }

    /**
     * 12. Update Pot (Folder)
     */
    suspend fun updatePot(
        sessionToken: String,
        potId: String,
        potRequest: PotUpdateRequest
    ): Result<Pot> = withContext(Dispatchers.IO) {
        runCatching {
            val response: HttpResponse = client.patch("api/pots/$potId") {
                header(HttpHeaders.Authorization, "Bearer $sessionToken")
                contentType(ContentType.Application.Json)
                setBody(potRequest)
            }
            handleNetworkDiagnostics(response)
            
            if (response.status == HttpStatusCode.OK) {
                val res = response.body<PotSingleResponse>()
                res.data
            } else {
                throw Exception("Update pot failed: ${response.status.value}")
            }
        }
    }

    /**
     * 13. Delete Pot
     */
    suspend fun deletePot(sessionToken: String, potId: String): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val response: HttpResponse = client.delete("api/pots/$potId") {
                header(HttpHeaders.Authorization, "Bearer $sessionToken")
            }
            response.status == HttpStatusCode.OK
        }
    }

    // ─── PHOTO ATTACHMENTS CLIENT ────────────────────────────────────────────

    /**
     * 14. Upload Attachment Photo
     */
    suspend fun uploadPhoto(
        sessionToken: String,
        pearlId: String,
        filename: String,
        mimeType: String,
        fileBytes: ByteArray
    ): Result<PearlPhoto> = withContext(Dispatchers.IO) {
        runCatching {
            val response: HttpResponse = client.submitFormWithBinaryData(
                url = "api/photos/upload",
                formData = formData {
                    append("pearlId", pearlId)
                    append("photo", fileBytes, Headers.build {
                        append(HttpHeaders.ContentType, mimeType)
                        append(HttpHeaders.ContentDisposition, "filename=\"${filename}\"")
                    })
                }
            ) {
                header(HttpHeaders.Authorization, "Bearer $sessionToken")
            }

            if (response.status == HttpStatusCode.Created || response.status == HttpStatusCode.OK) {
                val uploadResponse = response.body<PhotoUploadResponse>()
                if (uploadResponse.success) {
                    uploadResponse.data
                } else {
                    throw Exception("Photo upload failed on server side")
                }
            } else {
                throw Exception("Photo upload failed: ${response.status.value}")
            }
        }
    }

    /**
     * 15. Delete Photo Attachment
     */
    suspend fun deletePhoto(sessionToken: String, photoId: String): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val response: HttpResponse = client.delete("api/photos/$photoId") {
                header(HttpHeaders.Authorization, "Bearer $sessionToken")
            }
            response.status == HttpStatusCode.OK
        }
    }

    fun close() {
        client.close()
    }
}
