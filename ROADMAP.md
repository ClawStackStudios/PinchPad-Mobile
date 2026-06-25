# Development Roadmap — PinchPad©™ Mobile

Here are the completed milestones and future companion app upgrades.

## ✔️ Phase 1: Core Mechanics (Completed)
- [x] Initial design integration aligning with official brand design guidelines.
- [x] Dynamic amber and deep slate cosmic colors configuration.
- [x] Modular segmented login form layout (Upload File vs Paste ClawKey).
- [x] Background OAuth bearer injector interceptor with automated token refresh.
- [x] Responsive sidebar drawer navigation displaying databases stats, search inputs, and dynamic Pots lists.
- [x] Dialog wizards to add Pearl bookmarks and generate custom Pots.
- [x] Diagnostic connection details page in settings panel.

## 🚀 Phase 2: Offline Capabilities (In Progress)
- [x] Implement secure local storage for the ClawKey. When a user uploads or pastes a ClawKey, store it securely on the device using Android's EncryptedSharedPreferences. The application should retrieve this stored key on startup to pre-fill the login form if a valid session exists. Add a 'Clear Key' or 'Logout' function that securely deletes the stored key.
- [ ] Local Room database replication for working offline.
- [ ] Smart conflict-resolving sync algorithm when host connectivity shifts.
- [ ] Push notification alerts for real-time multiplayer board activity.

## 🛡️ Phase 3: Hardware Protections (Plan)
- [ ] Bio-metric fingerprint authentication integration to lock key access.
- [ ] Secure hardware Keystore-backed cryptography for local storage.

# Future Phases:

- [ ] Use only native android libraries ie. jetpack compose, kotlin, ROOM, any other native android library that is appropriate for the purpose using KISS principal.

- [ ] Implement a mechanism to persist the last used server URL. Use Android's SharedPreferences to save the URL after the user successfully connects to a server. When the login screen is displayed, pre-fill the URL input field with the last saved URL. Ensure that entering a new URL and successfully connecting updates the saved URL.

- [ ] Implement secure local storage for the ClawKey using Android's EncryptedSharedPreferences, or ROOM or a combination of both. Whatever is the most efficient, and robust without sacrificing performance. The application should save the ClawKey after a successful upload or paste operation. When the app starts, it should attempt to retrieve the stored ClawKey and use it to re-authenticate with the server, maintaining the user's session. Ensure there's a clear logout function that removes the stored ClawKey.

- [ ] Develop a background service using Kotlin Coroutines or WorkManager to periodically check the validity of the active server session token. If the token is found to be expired (e.g., via a 401 Unauthorized response from an API call), the service should automatically attempt to re-authenticate with the server using the locally stored ClawKey. If re-authentication is successful, the new session token should be used for subsequent requests. If it fails, the user should be prompted to log in manually. This process should be transparent to the user.

---

- [ ] Create a background service in the Android app that periodically checks the validity of the server session token. If the token is found to be expired, the service should automatically use the locally stored ClawKey to re-authenticate with the server and obtain a new token. This should happen seamlessly without requiring user interaction.
  * Implement a background service that periodically checks the validity of the server's session token. If the token is found to be expired, the service should use the securely stored ClawKey to re-authenticate with the server and obtain a new token. This process should be seamless to the user, ensuring no interruption or manual re-login is required as long as the ClawKey is still valid and stored locally.

- [ ] Implement secure local storage for the ClawKey using Android's EncryptedSharedPreferences. When a user uploads or pastes a ClawKey, store it securely. The application should retrieve this key on startup to maintain the login state and enable automatic session token refreshing.
  * Implement secure local storage for the ClawKey file within the Android application. The key should be encrypted and stored using Android's Keystore system. The application should retrieve this key upon startup to maintain the user's logged-in state, enabling a seamless experience until the user explicitly logs out or the session expires. Ensure the 'Paste ClawKey' functionality also utilizes this secure storage.

- [ ] Modify the login form to persistently store the last entered server URL. Use Android's SharedPreferences to save the URL. When the login screen is displayed, pre-fill the URL input field with the previously saved URL. This setting should be updated whenever the user manually enters and submits a new URL.

## EXPERIMENTAL DO NOT Implement

- [ ] Build a background service that fetches and synchronizes notes from the configured PinchPad server.

- [ ] Create a main UI component to display a list of synchronized notes with pull-to-refresh functionality.