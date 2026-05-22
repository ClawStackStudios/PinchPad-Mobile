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
- [ ] Local Room database replication for working offline.
- [ ] Smart conflict-resolving sync algorithm when host connectivity shifts.
- [ ] Push notification alerts for real-time multiplayer board activity.

## 🛡️ Phase 3: Hardware Protections (Plan)
- [ ] Bio-metric fingerprint authentication integration to lock key access.
- [ ] Secure hardware Keystore-backed cryptography for local storage.

# Future Phases:

- [ ] Create a background service in the Android app that periodically checks the validity of the server session token. If the token is found to be expired, the service should automatically use the locally stored ClawKey to re-authenticate with the server and obtain a new token. This should happen seamlessly without requiring user interaction.

- [ ] Implement secure local storage for the ClawKey using Android's EncryptedSharedPreferences. When a user uploads or pastes a ClawKey, store it securely. The application should retrieve this key on startup to maintain the login state and enable automatic session token refreshing.

- [ ] Modify the login form to persistently store the last entered server URL. Use Android's SharedPreferences to save the URL. When the login screen is displayed, pre-fill the URL input field with the previously saved URL. This setting should be updated whenever the user manually enters and submits a new URL.