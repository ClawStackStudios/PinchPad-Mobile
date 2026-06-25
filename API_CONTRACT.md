# Relational State Boundary: Client & Server (PinchPad Mobile)

The PinchPad Mobile Client interacts with the PinchPad Sovereign Server via a stateless, versioned API boundary. To ensure reliability throughout version mismatches or network state issues, this boundary relies heavily on unidirectional data flows and graceful parsing mechanisms.

## Stability Mechanisms

### 1. Versioned API Contracts
API Version headers (`X-API-Version`, `X-Client-Version` and `Accept-Version`) are natively injected into the HTTP stack configuration inside `PinchPadClient.kt`. 
- **Graceful Fallbacks:** The server detects the `Accept-Version` and may downgrade endpoints transparently, or ignore certain non-supported queries.
- **Fail-Safe Evolution (Server Constraints):** The client explicitly declares its protocol capability string via `X-API-Version: 1.0` and `X-Client-Version: 1.0` so the server can conditionally block out-of-date clients if a dangerous persistence break (like auth-key structural redesign) emerges in future releases. This ensures authentication backwards compatibility limits are rigidly enforced, preventing insecure state syncs.

### 2. Bidirectional Data Transformation
All incoming models go through rigorous DTO translation arrays, managed by `Models.kt`.
- `kotlinx.serialization` is configured with `ignoreUnknownKeys = true` restricting future API fields from causing random JSON parser crashes. 
- Incoming lists or collections use `encodeDefaults = true` and `coerceInputValues = true` so null-arrays or empty server subsets map gracefully to empty arrays in memory without throwing `NullPointerExceptions`. 
- Outbound requests (e.g. `NoteCreateRequest`, `NoteUpdateRequest`) pass through `.sanitize()` pure functions exactly at the border to discard trailing spaces entirely on the client, standardizing string structures statelessly before transport ever begins.

### 3. Stateless Connection Protocols
The client adheres to standard HTTP protocol limitations without locking into persistent WebSockets (barring distinct collaborative features). This means:
- The connection is fully stateless.
- Session Tokens (Human/Agent Keys) govern pure Bearer auth across endpoints, leaving standard network timeouts as the only transport failure condition.
- Offline behavior acts as a distinct layer behind the Boundary (handled locally via Room) which simply mirrors API constructs upon network reconciliation.

### 4. Continuous Integration Validation
Boundary translation is explicitly tested within `ApiStateValidationTest.kt` using Ktor's `MockEngine`.
- This test verifies the JSON serialization engines are properly configured to ignore garbage data injected into API responses asynchronously by new web-backend pushes.
- Automated tests ensure structural state validation logic guarantees the client gracefully avoids runtime crashes due to unaligned state boundaries.

## Error Handling

Validation failures triggered by `400 Bad Request` or mismatched parsing are funneled through `handleNetworkDiagnostics()` inside `PinchPadClient.kt`. When structurally compromised, the fallback degrades into atomic warning logs allowing developers to repair client-side mappers quickly, while strictly terminating requests with explicit HTTP codes to downstream layers (e.g., throwing actionable errors to ViewModels to present to Users).
