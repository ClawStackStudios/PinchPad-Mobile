package com.example.data.remote

import io.ktor.client.engine.mock.*
import io.ktor.http.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ApiStateValidationTest {

    private fun createClient(mockResponse: String, status: HttpStatusCode = HttpStatusCode.OK): PinchPadClient {
        val mockEngine = MockEngine { request ->
            respond(
                content = mockResponse,
                status = status,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }
        return PinchPadClient("http://localhost:8282", engine = mockEngine)
    }

    @Test
    fun `boundary safely ignores unknown keys injected by future server versions`() = runBlocking {
        val serverResponse = """
            {
                "success": true,
                "data": [{
                    "id": "pearl_123",
                    "user_uuid": "user_456",
                    "title": "Grocery List",
                    "content": "Milk, eggs, bread",
                    "created_at": "2026-10-10T12:00:00Z",
                    "updated_at": "2026-10-10T12:00:00Z",
                    "ai_summary": "Food items",
                    "future_flag_v2": true
                }],
                "pagination": { "page": 1, "limit": 100, "offset": 0, "total": 1, "pages": 1 }
            }
        """.trimIndent()

        val client = createClient(serverResponse)

        val result = client.fetchNotes("mock_token")
        
        if (result.isFailure) {
            throw result.exceptionOrNull()!!
        }
        val note = result.getOrThrow().data.first()
        assertEquals("pearl_123", note.id)
        assertEquals("Grocery List", note.title)
        assertEquals(0, note.archived) // checks default logic
    }

    @Test
    fun `boundary coherently coerces missing arrays into graceful defaults`() = runBlocking {
        // Ensure missing arrays or collections coerce to application defaults rather than throwing errors. 
        val serverResponse = """
            {
                "success": true,
                "data": {
                    "id": "pearl_123",
                    "user_uuid": "user_456",
                    "title": "Ghost Pearl",
                    "content": "No media attached",
                    "created_at": "2026-10-10T12:00:00Z",
                    "updated_at": "2026-10-10T12:00:00Z"
                }
            }
        """.trimIndent()

        val client = createClient(serverResponse, HttpStatusCode.Created)
        val rawRequest = NoteCreateRequest(title = "Title", content = "Content", potId = null)

        val result = client.createNote("mock_token", rawRequest)

        if (result.isFailure) {
            throw result.exceptionOrNull()!!
        }
        val note = result.getOrThrow()
        assertEquals("[]", note.tags)
        assertTrue(note.photos.isEmpty()) // Fallback works safely
    }

    @Test
    fun `boundary successfully transforms client DTO mutations statelessly`() {
        val rawRequest = NoteCreateRequest(
            title = "   My New Request   ",
            content = "   ",
            potId = ""
        )

        val safePayload = rawRequest.sanitize()

        assertEquals("My New Request", safePayload.title)
        assertEquals("Empty Pearl", safePayload.content)
        assertNull("Empty strings must collapse to structural nulls statelessly", safePayload.potId)
    }
}
