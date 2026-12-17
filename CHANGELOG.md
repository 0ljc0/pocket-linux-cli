# Changelog

## 0.2.0-fast.2 (build 23) — 2026-12-17

### Changed
- Terminal taps no longer open the Android soft keyboard. The terminal accepts hardware-keyboard input only; the bottom toolbar opens the dedicated text composer and its keyboard on explicit user action.
- Screenshot protection is enabled only while a live login QR code is visible. Chat and non-QR screens allow screenshots and screen sharing.
- The Linux processes share the Android host system clock (Unix time). The Android default time-zone cache is refreshed before environment launch, and the current device time zone is passed to both the CLI PRoot environment and the separate Ubuntu graphical runtime. A time-zone change is applied to an already-running TUI after restarting that session.
- Bumped the Android app version to build 23.

### Validation
- Source-level regression checks completed for keyboard behavior, QR-only screenshot protection, and time-zone propagation.
- Flutter/Android compilation and physical-device tests remain to be run with the project's Flutter and Android SDK toolchain.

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
