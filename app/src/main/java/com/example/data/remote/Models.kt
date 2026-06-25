package com.example.data.remote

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
    val pot_id: String? = null, // Nullable parent Pot ID
    val tags: String = "[]", // Serialized JSON string array
    val created_at: String,
    val updated_at: String,
    val photos: List<PearlPhoto> = emptyList(),
    val archived: Int = 0 // SQLite 0 or 1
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

@Serializable
data class ValidationErrorDetails(
    val path: String,
    val message: String
)

@Serializable
data class ValidationExceptionResponse(
    val success: Boolean,
    val error: String,
    val details: List<ValidationErrorDetails> = emptyList()
)

@Serializable
data class TagsResponse(
    val success: Boolean,
    val data: List<String>
)

@Serializable
data class PhotoUploadResponse(
    val success: Boolean,
    val data: PearlPhoto
)
