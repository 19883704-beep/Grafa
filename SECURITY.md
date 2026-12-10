# Security Policy

## Threat Model & Built-in Protections

Grafeno is built as an offline-first local video player with strict isolation for optional network features:

- **Zero Telemetry / Zero Third-Party Tracking**: No analytics SDKs, ad networks, or crash-reporting beacons are bundled.
- **Credential Encryption at Rest**: Optional user-supplied Gemini API keys are encrypted locally using **AES-256-GCM** backed by **AndroidKeyStore** (`ApiKeyCipher`). Keys are never written in plaintext to DataStore or logs.
- **SSRF & Transport Hardening**:
  - Network traffic uses `network_security_config.xml` disabling cleartext HTTP.
  - Optional HTTPS video streams (`sanitizeOptionalHttpsStreamUrl`) and remote poster URLs (`sanitizeRemotePosterUrl`) reject `http://`, embedded userinfo credentials, `localhost`, `.local`, `.internal`, link-local, loopback, and private RFC1918/ULA IP ranges, enforced at DNS resolution time via `SafePublicNetworkDns`.
- **File & XML Hardening**:
  - Incoming `VIEW` intents validate scheme/authority and block access to Grafeno's private app storage (`isSafeIncomingVideoUri`).
  - Sidecar `.nfo` XML parsing disables external entities (`DOCTYPE` / XXE / Billion Laughs) and enforces strict size & nesting limits (`NfoMetadataCodec`).
  - SAF file writes sanitize filenames, strip Unicode Bidi override characters, and keep paths confined.
- **Private Vault Isolation**:
  - Protected behind `BiometricPrompt` (`BIOMETRIC_STRONG | DEVICE_CREDENTIAL` via `PrivateVaultAuthenticator`).
  - Enforces `WindowManager.LayoutParams.FLAG_SECURE` when active in the Vault or playing Vault media (unless disabled by user).
  - Auto-locks immediately when navigating away from the Vault screen.

## Reporting a Vulnerability

If you discover a security vulnerability in Grafeno:

1. **Do not** open a public issue with exploit details before a fix is available.
2. Open a private security advisory on GitHub (**Security → Advisories → Report a vulnerability**) with steps to reproduce, affected version, and potential impact.
3. We will acknowledge reports promptly and coordinate a patch and release note.
