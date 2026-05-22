---
Brand: ClawStack Studios©™
Project: PinchPad Companion App
Maintained by CrustAgent©™
---

# 🦞 CrustAgent Topology Map: PinchPad Client

## Phase 1: Cartography (The Skeleton)
The foundation of the PinchPad Android companion application has been set up with strict adherence to the CrustCode©™ protocol. The Android app is exclusively a **Dumb Client** interface for an existing self-hosted server based on the README specs provided by Lucas.

### Core Load-Bearing Walls:
1. **`GatewayScreen.kt` (UI Layer)**: The primary authentication boundary. Replicates the setup wizard structure from the main application, routing users logically. Uses the `Server URL` input to define the REST target.
2. **`AuthRepository.kt` (Domain Layer)**: The mediator. Stores the `apiUrl` and Token into local `DataStore` and manages the `ApiClient` lifecycle.
3. **`ApiClient.kt` (Network Layer)**: Powered by Retrofit. Configured with auth interceptors to inject the stateless `api-` token onto every request automatically. Re-initializes targeting the user's sovereign URL.
4. **`DashboardScreen.kt`**: A stateless view that fetches live `/api/bookmarks` directly from the server. No local caching or Room databases. Keep it simple and light.

## Phase 2: Invariants (What Must Always Be True)
1. **Network Isolation**: The `ApiClient` MUST never be called without a valid `serverUrl`.
2. **No Local Monolith**: The client must rely on the network to view the truth. Offline mode is explicitly discarded in favor of simplicity and alignment with server state.
3. **Local-First Compatibility**: The application explicitly allows cleartext traffic over HTTP to support LAN connections (e.g. `http://192.168.1.100`), while seamlessly supporting secure HTTPS boundaries.
4. **Reactive Truth**: Navigation is strictly bound to `onLoginSuccess` callbacks emitted from state streams.

## Phase 3: The Iteration
We are skipping unnecessary heavy-lifting (Room databases) to provide immediate value. The app acts as a remote for the server.

## Phase 4: Performance Enhancements & Efficiency
1. **Lifecycle Aware Collection**: Replaced `collectAsState` with `collectAsStateWithLifecycle` throughout the Jetpack Compose UI (Dashboard and Gateway screens). Stateflows logically pause and stop fetching when the app is docked or backgrounded—avoiding idle CPU drain from UI recompositions when the user is not actively interacting with the device screen.
2. **Strict Rendering Laziness**: Added unique identifiers (`key = { it.id }`) to the `LazyColumn` iterations in the Dashboard. When new Pearls are inserted, deleted, or shifted, Compose efficiently skips redundant recompositions of the other Pearls in the list.
3. **On-Demand Demand Fetching**: Caching architectures rely purely on on-demand polling. State structures fetch directly from the network upon visual request cycles rather than constantly hammering background threads or polling continuously on an arbitrary timer scale.
4. **Shared Z-Axis Overlay**: Refactored `AddNoteDialog` from an isolated system-window `Dialog` object to a natively controlled `Box` composable overlay. Using `AnimatedVisibility` inside the main layout screen allows robust `.imePadding()` handling (soft keyboards) and full-screen constraints natively so long Pearlescent documents can dynamically scroll in-frame while preserving the action footers.
5. **Decoupled Animation Hierarchy**: Modified visual rendering of the `AddNoteDialog` so the dark-transparent background overlay perfectly fades in linearly (`fadeIn`), decoupled from the active form's initial popup scaler (`scale(0.9 -> 1.0)`). Eliminates the visible "square scaling" artifact seen when applying full-component scaling targets.
