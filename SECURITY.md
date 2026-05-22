# Security Practices & OWASP Protocols — PinchPad©™ Mobile

Security is a primary pillar of PinchPad Mobile. The companion application enforces strict mobile protocols.

## 🛡️ Applied Protections

### 1. Secure Credential Storage
- User passwords or raw `ClawKeys` are never stored in plain text.
- Session tokens are cleared immediately on **Claw Out** (logout) in `PreferencesManager.kt`.
- Advanced credentials (`hu-` keys) are hashed with a secure **SHA-256 digest** locally using standard java platform cryptography primitives in `ClawCrypto.kt`.

### 2. Networking Security (OWASP M3)
- Safe HTTPS connections are prioritized.
- Host domains and ports must map to standard valid sovereign targets.
- Bearer cookies are injected at runtime via an interceptor, reducing exposure of keys in logcat.

### 3. Attack Surface Reduction (OWASP M10)
- Log reports are configured to omit printing secrets, access tokens, and private host information.
- Proguard compilation rule flags are loaded inside `proguard-rules.pro` to obfuscate assets and classes.
