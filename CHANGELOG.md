# Changelog

## 0.2.0-fast.1 (build 22) — 2026-12-16

### Added
- Millisecond-level startup tracing across environment checks, SHA-256 verification, PRoot process creation, local login lookup, synchronization, TUI initialization and frame readiness.
- Startup scene classification for first install, cold start, foreground resume, upgrade and environment repair.
- Local reuse of successful architecture and CLI-version verification results, bound to package/build/device/runtime fingerprints.
- Startup benchmark aggregation and regression tests.
- Physical-device validation instructions and diagnostic field documentation.

### Changed
- Avoided the approximately five-second terminal capability probe wait by selecting a terminal type supported by the Flutter PTY integration.
- Reduced the normal valid-session cold-start path from five PRoot invocations to two (`read --json` and TUI), when the verification record is valid.
- Reused the existing terminal/session on foreground resume instead of repeating environment preparation and synchronization.
- Kept SHA-256 checks for critical runtime files and retained one pre-TUI `read --json` synchronization for login validity and message completeness.

### Validation
- Flutter analysis and component tests: 10/10.
- Runtime policy assertions: 35.
- Python tests: 8/8.
- Ubuntu image consistency: 3413 entries.
- Android ARM64 emulator offline TUI P50: 6421.5 ms → 1408.0 ms.
- Physical-device end-to-end startup and online account regression: pending.

### Known limitations
- Emulator component timings are not physical-device end-to-end timings.
- The upgrade APK has not completed physical-device overwrite-upgrade validation.
- QR login, online message synchronization, authorization revocation, multi-batch deduplication and network recovery require real-account testing.
