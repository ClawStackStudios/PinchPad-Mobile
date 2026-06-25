# 🥥 PinchPad Android Native Library: Architectural Specification

This document is a technical blueprint for scaffolding a secure, high-performance native Kotlin library (`PinchPadClient`) to connect an Android application to a sovereign **PinchPad** server over LAN or Cloudflare.

Use this specification directly in your LLM/Agent generation prompt in Google AI Studio to get highly accurate, complete, and robust code.

---

## 📐 1. Architecture & Network Topology

The library utilizes the **Repository Pattern** to decouple networking layers from UI states, ensuring offline-first compatibility and clean state management.

```
 ┌──────────────────────┐
 │    UI / ViewModel    │ (Jetpack Compose / standard Views)
 └──────────────────────┘
            │
            ▼
 ┌──────────────────────┐
 │  PinchPadRepository  │ (Orchestrates cache vs network, handles token injection)
 └──────────────────────┘
            │
            ▼
 ┌──────────────────────┐
 │   HTTP API Client    │ (Ktor Client with Coroutines + kotlinx.serialization)
 └──────────────────────┘
```

### Protocol Constraints & Network Seams:
* **Base URL:** Must support local IP addresses with custom ports (`http://192.168.x.x:8282`) as well as secure HTTPS Cloudflare Tunnel domains (`https://*.trycloudflare.com`).
* **Authentication Bearer:** All authenticated data endpoints require an `Authorization` header with the format: `Bearer api-<token_hash>`.
* **Serialization:** Pure Kotlin standard `kotlinx.serialization` (JSON parsing).

---

## 🔐 2. Cryptographic Handshake Protocol

To protect the master identity key, **the server never receives the `hu-` key in plaintext.** The Android library must perform local SHA-256 pre-hashing before sending authentication requests.

```
  ┌────────────────────────────────────────────────────────┐
  │ 1. User inputs raw "hu-..." Master Key                 │
  └────────────────────────────────────────────────────────┘
                              │
                              ▼
  ┌────────────────────────────────────────────────────────┐
  │ 2. Compute SHA-256 hash of the full "hu-..." string    │
  └────────────────────────────────────────────────────────┘
                              │
                              ▼
  ┌────────────────────────────────────────────────────────┐
  │ 3. Convert hash to 64-char lowercase Hex String        │
  └────────────────────────────────────────────────────────┘
                              │
                              ▼
  ┌────────────────────────────────────────────────────────┐
  │ 4. Send Hex String as "keyHash" to POST /api/auth/token│
  └────────────────────────────────────────────────────────┘
```

### Kotlin Cryptographic Utility implementation:
Ensure the Agent implements the SHA-256 pre-hash correctly, **specifically avoiding Kotlin/Java's signed byte promotion**:

> [!IMPORTANT]
> **Zod 64-Character Boundary Invariant**: The server's `AuthSchemas.token` strictly enforces `z.string().length(64)`. If you format signed bytes without bitwise masking (`and 0xFF`), negative bytes will be sign-extended (e.g., `-1` becomes `"ffffffff"`), resulting in a hash much longer than 64 characters and triggering a `400 Bad Request`.

```kotlin
package com.clawstackstudios.pinchpad.crypto

import java.security.MessageDigest

object PinchCrypto {
    /**
     * Hashes a plaintext hu- key using SHA-256 and returns a lowercase 64-char hex string.
     */
    fun hashHumanKey(rawKey: String): String {
        require(rawKey.startsWith("hu-")) { "Key must begin with 'hu-' prefix" }
        val digest = MessageDigest.getInstance("SHA-256")
        val hashBytes = digest.digest(rawKey.toByteArray(Charsets.UTF_8))
        // CRITICAL INVARIANT: Mask with 0xFF to prevent signed-byte sign extension ("ffffffff")
        return hashBytes.joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    }
}
```

---

## 📦 3. Data Schema & Models (Kotlin Data Classes)

These models strictly map to the Zod validation schemas and SQLite row structures implemented on the PinchPad backend. 

> [!NOTE]
> SQLite stores boolean values as integers (`0` or `1`). The raw JSON API returns `starred` and `pinned` as integers (`0` | `1`) rather than booleans. Similarly, `tags` are returned as a serialized JSON string array (`"[\"tag1\", \"tag2\"]"`). The Kotlin models map these structures explicitly to preserve performance and prevent JSON parse errors.

```kotlin
package com.clawstackstudios.pinchpad.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class HealthResponse(
    val success: Boolean,
    val status: String,
    val service: String,
    val mode: String
)

@Serializable
data class CountsResponse(
    val data: NoteCounts
)

@Serializable
data class NoteCounts(
    val all: Int,
    val starred: Int,
    val pinned: Int,
    val archived: Int,
    val tags: Int
)

@Serializable
data class TokenRequest(
    val type: String = "human",
    val uuid: String? = null,
    val keyHash: String
)

@Serializable
data class TokenResponse(
    val success: Boolean,
    val data: SessionData? = null,
    val error: String? = null
)

@Serializable
data class SessionData(
    val token: String, // The session "api-xxxx..." token used for Bearer auth
    val type: String,  // "human"
    val createdAt: String,
    val expiresAt: String,
    val user: UserInfo
)

@Serializable
data class UserInfo(
    val uuid: String,
    val username: String
)

// ─── NOTE (PEARL) MODELS ─────────────────────────────────────────────

@Serializable
data class Note(
    val id: String,
    val user_uuid: String,
    val title: String,
    val content: String,
    val starred: Int = 0, // SQLite 0 or 1
    val pinned: Int = 0,  // SQLite 0 or 1
    val archived: Int = 0, // SQLite 0 or 1
    val pot_id: String? = null, // Nullable parent Pot ID
    val tags: String = "[]", // Serialized JSON string array
    val created_at: String,
    val updated_at: String,
    val photos: List<PearlPhoto> = emptyList()
) {
    val isStarred: Boolean get() = starred == 1
    val isPinned: Boolean get() = pinned == 1
    val isArchived: Boolean get() = archived == 1

    /**
     * Parses the server's raw tags JSON string e.g. "[\"work\", \"home\"]"
     */
    fun getTagsList(json: kotlinx.serialization.json.Json): List<String> {
        return try {
            json.decodeFromString(tags)
        } catch (e: Exception) {
            emptyList()
        }
    }
}

@Serializable
data class PearlPhoto(
    val id: String,
    @SerialName("pearl_id") val pearlId: String? = null,
    val filename: String,
    @SerialName("mime_type") val mimeTypeDb: String? = null,
    @SerialName("mimeType") val mimeTypeApi: String? = null,
    val url: String,
    val tokenUrl: String? = null
) {
    // Bridges server database 'mime_type' and API upload camelCase 'mimeType'
    val mimeType: String get() = mimeTypeDb ?: mimeTypeApi ?: "image/jpeg"
}

@Serializable
data class NoteCreateRequest(
    val id: String? = null,
    val title: String,
    val content: String,
    val starred: Int? = null,
    val pinned: Int? = null,
    val archived: Int? = null,
    @SerialName("pot_id") val potId: String? = null,
    val tags: List<String> = emptyList()
)

@Serializable
data class NoteUpdateRequest(
    val title: String? = null,
    val content: String? = null,
    val starred: Int? = null,
    val pinned: Int? = null,
    val archived: Int? = null,
    @SerialName("pot_id") val potId: String? = null,
    val tags: List<String>? = null
)

@Serializable
data class NotesResponse(
    val data: List<Note>,
    val pagination: PaginationInfo
)

@Serializable
data class NoteSingleResponse(
    val data: Note
)

@Serializable
data class PaginationInfo(
    val page: Int,
    val limit: Int,
    val offset: Int,
    val total: Int,
    val pages: Int
)

// ─── POT (FOLDER COLLECTION) MODELS ──────────────────────────────────────────

@Serializable
data class Pot(
    val id: String,
    val user_uuid: String? = null,
    val name: String,
    val color: String = "#f59e0b",
    val created_at: String,
    @SerialName("pearl_count") val pearlCount: Int = 0 // Aggregate count returned on GET /api/pots
)

@Serializable
data class PotCreateRequest(
    val name: String,
    val color: String? = null
)

@Serializable
data class PotUpdateRequest(
    val name: String? = null,
    val color: String? = null
)

@Serializable
data class PotsResponse(
    val data: List<Pot>
)

@Serializable
data class PotSingleResponse(
    val data: Pot
)
```

---

## 📡 4. REST Endpoints Specification

PinchPad Android client will query the following unified API routes:

| HTTP Method | Route Path | Auth Required | Description |
|:---|:---|:---:|:---|
| `GET` | `/api/health` | No | Connectivity & ping check. Returns status `ok`. |
| `POST` | `/api/auth/token` | No | Token handshake. Submits `keyHash` and receives token. |
| `GET` | `/api/notes` | Yes | Retrieves paginated notes (pearls) for current user. Supports query params: `limit`, `offset`, `page`. |
| `POST` | `/api/notes` | Yes | Creates a new note (pearl). |
| `PUT` | `/api/notes/{id}` | Yes | Updates a note's title, content, starred, pinned, or pot. |
| `PATCH` | `/api/notes/{id}/starred` | Yes | Toggles the starred status of a note. |
| `PATCH` | `/api/notes/{id}/pinned` | Yes | Toggles the pinned status of a note. |
| `PATCH` | `/api/notes/{id}/archived` | Yes | Toggles the archived status of a note. |
| `DELETE` | `/api/notes/{id}` | Yes | Deletes a specific note (pearl). |
| `GET` | `/api/notes/counts` | Yes | Fast query for totals (`all`, `starred`, `pinned`, `archived`, `tags`). |
| `POST` | `/api/notes/bulk` | Yes | Syncs multiple notes in bulk. |
| `GET` | `/api/notes/export` | Yes | Exports notes into standard formats (`zip`/`markdown`). |
| `GET` | `/api/pots` | Yes | Fetches all Pots (folders) with live pearl counts. |
| `POST` | `/api/pots` | Yes | Creates a new Pot (folder). |
| `PATCH` | `/api/pots/{id}` | Yes | Renames or changes color of a Pot. |
| `DELETE` | `/api/pots/{id}` | Yes | Deletes a Pot (associated pearls are unpotted). |
| `POST` | `/api/photos/upload` | Yes | Uploads attachment image (multipart/form-data). |
| `GET` | `/api/photos/{id}` | Yes | Serves attachment image binary (supports query parameter `token`). |
| `DELETE` | `/api/photos/{id}` | Yes | Deletes attachment photo. |

---

## 🛠️ 5. Coroutine-Based Ktor Networking Service

Here is the complete production-ready network client implementation using the **Ktor HTTP Client engine**.

```kotlin
package com.clawstackstudios.pinchpad.network

import com.clawstackstudios.pinchpad.crypto.PinchCrypto
import com.clawstackstudios.pinchpad.model.*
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

class PinchPadClient(
    private val baseUrl: String // Format: http://192.168.1.150:8282 or https://domain.com
) {
    // 🛡️ Security Check: Ensure standard JSON parser ignores unknown elements (stability lock)
    private val jsonConfig = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
    }

    private val client = HttpClient {
        install(ContentNegotiation) {
            json(jsonConfig)
        }
        defaultRequest {
            url {
                // Ensure proper trailing slash handling
                val base = baseUrl.removeSuffix("/")
                takeFrom(base)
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
     * Takes the plaintext hu- key, hashes it locally, and requests a session token.
     */
    suspend fun authenticate(rawHumanKey: String): Result<SessionData> = withContext(Dispatchers.IO) {
        runCatching {
            val keyHash = PinchCrypto.hashHumanKey(rawHumanKey)
            val requestBody = TokenRequest(type = "human", keyHash = keyHash)
            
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
                setBody(noteRequest)
            }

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
            val response: HttpResponse = client.put("api/notes/$noteId") {
                header(HttpHeaders.Authorization, "Bearer $sessionToken")
                contentType(ContentType.Application.Json)
                setBody(noteRequest)
            }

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
     * 7b. Toggle Archived Status
     */
    suspend fun toggleArchived(
        sessionToken: String,
        noteId: String,
        archived: Boolean
    ): Result<Note> = withContext(Dispatchers.IO) {
        runCatching {
            val response: HttpResponse = client.patch("api/notes/$noteId/archived") {
                header(HttpHeaders.Authorization, "Bearer $sessionToken")
                contentType(ContentType.Application.Json)
                setBody(mapOf("value" to if (archived) 1 else 0))
            }

            if (response.status == HttpStatusCode.OK) {
                response.body<NoteSingleResponse>().data
            } else {
                throw Exception("Toggle archived failed: ${response.status.value}")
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
            if (response.status == HttpStatusCode.Created || response.status == HttpStatusCode.OK) {
                response.body<PotSingleResponse>().data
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
            if (response.status == HttpStatusCode.OK) {
                response.body<PotSingleResponse>().data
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
                        append(HttpHeaders.ContentDisposition, "filename=\"$filename\"")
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
```

---

## 🔒 6. Security Invariants

When scaffolding the Android client app, the code generator agent MUST strictly follow these rules:

1. **Cleartext Traffic Policy:** If the server is private HTTP over LAN, the agent must generate a `res/xml/network_security_config.xml` file whitelist allowing private domains/IP ranges (`192.168.0.0/16`, `10.0.0.0/8`), rather than globally enabling cleartext traffic (`cleartextTrafficPermitted="true"` on all domains).
2. **Encrypted Storage:** The `api-` session token represents active user authorization and must **never** be stored in cleartext XML SharedPreferences. Instruct the agent to use Jetpack's `EncryptedSharedPreferences` for token persistence.
3. **Graceful Revocation (401 Handler):** The Ktor client should be set up with an HTTP interceptor or custom exception handling that intercepts `HttpStatusCode.Unauthorized` (401), automatically flushes the local encrypted storage, and forces a redirect to the App's Login screen to prevent silent failures.

---

## ⚡ 7. Android Implementation Stability Upgrades (Zod & Scroll Invariants)

To guarantee 100% stable integration between the Android application and the strict backend Zod verification layers, the following architectural upgrades must be strictly followed in any client codebases:

### 🧩 7a. Zod-Compliant Kotlin DTO Sanitizers
The backend Zod schemas (`/src/server/validation/schemas.ts`) require that `title` and `content` in notes have `.min(1)` (at least 1 character). Sending empty strings (`""`) will trigger a `400 Bad Request` validation block. Furthermore, Ktor's `encodeDefaults = true` configuration serializes uninstantiated optional request fields as `null` (e.g. `"pot_id": null`). 

To prevent validation failures, all Kotlin request DTOs must be sanitized prior to transit using the following rules:
* Title must default to `"Untitled"` if it is blank or empty.
* Content must default to `"Empty Pearl"` if it is blank or empty.
* Any optional nullable identifiers (`potId`) must be strictly filtered: if it is blank or contains only whitespace, convert it to a literal `null`.

#### Implementation Pattern:
```kotlin
fun NoteCreateRequest.sanitize(): NoteCreateRequest {
    return this.copy(
        title = if (title.isBlank()) "Untitled" else title.trim(),
        content = if (content.isBlank()) "Empty Pearl" else content.trim(),
        potId = if (potId.isNullOrBlank()) null else potId.trim(),
        starred = starred ?: 0,
        pinned = pinned ?: 0,
        archived = archived ?: 0
    )
}

fun NoteUpdateRequest.sanitize(): NoteUpdateRequest {
    return this.copy(
        title = if (title.isNullOrBlank()) null else title.trim(),
        content = if (content.isNullOrBlank()) null else content.trim(),
        potId = if (potId.isNullOrBlank()) null else potId.trim(),
        starred = starred ?: 0,
        pinned = pinned ?: 0,
        archived = archived ?: 0
    )
}
```

> [!WARNING]
> **Pot Removal Invariant (explicitNulls):** In Ktor, `explicitNulls = false` will entirely omit any property with a `null` value from the JSON payload. However, the server's `PUT /api/notes/:id` endpoint uses `coalesce` and `CASE WHEN pot_id !== undefined` logic. If you omit `pot_id` from the payload, the server interprets this as "do not change the pot". To explicitly remove a pot ("unpot"), the JSON payload MUST contain `"pot_id": null`. You may need to toggle `explicitNulls = true` for the `updateNote` endpoint or use a custom `JsonObject` builder if explicit un-potting is required from the mobile client.

### 📈 7b. Jetpack Compose Infinite Scroll Pagination Pattern
To prevent heavy network payloads and UI frame-rate stutters as user collections grow to thousands of pearls, load pages dynamically using Compose's lightweight scroll state telemetry.

#### ViewModel State Management:
```kotlin
sealed interface DashboardState {
    object Loading : DashboardState
    data class Success(
        val notes: List<Note>,
        val pots: List<Pot>,
        val isLoadingMore: Boolean = false,
        val isLastPage: Boolean = false
    ) : DashboardState
    data class Error(val message: String) : DashboardState
}

// Inside ViewModel:
private val loadedNotes = mutableListOf<Note>()
private var currentPage = 1
private var isLastPage = false
private var isCurrentlyLoading = false
private val pageSize = 50

fun loadNotes(reset: Boolean = true) {
    if (isCurrentlyLoading) return
    if (!reset && isLastPage) return
    isCurrentlyLoading = true

    viewModelScope.launch {
        if (reset) {
            currentPage = 1
            isLastPage = false
            loadedNotes.clear()
            _uiState.value = DashboardState.Loading
        } else {
            val currentState = _uiState.value
            if (currentState is DashboardState.Success) {
                _uiState.value = currentState.copy(isLoadingMore = true)
            }
        }

        try {
            val client = ApiClient.getCurrentClient()
            val token = ApiClient.authToken ?: throw Exception("Not logged in")
            val result = client.fetchNotes(token, page = currentPage, limit = pageSize)
            
            if (result.isSuccess) {
                val response = result.getOrThrow()
                val newNotes = response.data
                loadedNotes.addAll(newNotes)
                if (newNotes.size < pageSize) isLastPage = true else currentPage++

                _uiState.value = DashboardState.Success(
                    notes = loadedNotes.toList(),
                    pots = cachedPots,
                    isLoadingMore = false,
                    isLastPage = isLastPage
                )
            }
        } finally {
            isCurrentlyLoading = false
        }
    }
}
```

#### Jetpack Compose UI Trigger:
Use Compose's `derivedStateOf` to monitor the scroll position relative to the end of the loaded list, triggering lazy fetches without redundant UI recomposition.
```kotlin
val listState = rememberLazyListState()
val shouldLoadMore = remember {
    derivedStateOf {
        val lastVisibleItem = listState.layoutInfo.visibleItemsInfo.lastOrNull()
            ?: return@derivedStateOf false
        lastVisibleItem.index >= listState.layoutInfo.totalItemsCount - 5
    }
}

LaunchedEffect(shouldLoadMore.value) {
    if (shouldLoadMore.value && uiState is DashboardState.Success) {
        viewModel.loadNotes(reset = false)
    }
}

// In LazyColumn:
LazyColumn(
    state = listState,
    modifier = Modifier.fillMaxSize()
) {
    items(state.notes) { note ->
        PearlCard(note = note, ...)
    }
    if (state.isLoadingMore) {
        item {
            Box(modifier = Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), color = AmberAccent)
            }
        }
    }
}
```

---
### 🎨 7c. High-Fidelity Custom Navigation Drawer
To maintain visual and functional parity with the web dashboard sidebar, the Android navigation drawer uses a styled Compose custom layout inside `ModalNavigationDrawer`:
* **Interactive Brand Header:** Displays the bold amber/cyan application title ("PinchPad") accompanied by the lobster (`🦞`) and coconut (`🥥`) emojis and a smaller copyright subtitle ("ClawStack Studios©™").
* **Granular Search Integration:** Includes an `OutlinedTextField` inside the drawer that directly binds to the ViewModel's `searchQuery` and triggers live, debounced network queries upon keystroke changes.
* **Premium Colored Navigation Tabs:** Built using a customized `DrawerNavItem` which renders custom background highlights (12% alpha) and distinct accent text colors for each system tab (Amber for Pinned, Red for Starred, Teal/Sky for Tags), along with circular trailing count badges.
* **Dynamic Pots (Folders) Listing:** Dynamically parses custom Hex colors from the API to draw custom colored canvas dots (`Canvas` circular shapes) beside each user Pot item.
* **Dynamic TopAppBar Titles:** Seamlessly tracks active drawer state filters to update the top scaffold bar's title depending on whether the user is browsing All notes, Starred notes, Pinned notes, or a specific Pot.

---
*Maintained by CrustAgent©™*
