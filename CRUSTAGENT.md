---
Project: PinchPad©™ Mobile
---

# PinchPad©™ Mobile Memory Lock

PinchPad©™ Mobile is the sovereign, offline-first client companion application built to interface with Sovereign PinchPad API servers. It provides safe identity-based credential verification via ClawKey©™ parsing and SHA-256 hashing.

## Stability Locks
1. **No Monoliths**: Zero files are allowed to surpass 250 lines of code. Features are separated into modular sub-components.
2. **Theme Accent**: High-density Amber and Cosmic Slate Dark background interface mirroring the main modern web client.
3. **Local Sovereignty**: ClawKey and session token are cached locally in Encrypted SharedPreferences pattern inside `PreferencesManager.kt` and purged on Claw Out (logout). Server host persists for accessibility on restart.
4. **OWASP Anchor**: Active credential scrubbing on state resets, secure SHA-256 client validation digests, and interceptor-based authorization header injections.
