# Pocket Linux CLI

[简体中文](README.md) · [GitHub](https://github.com/0ljc0/pocket-linux-cli) · [Authors](AUTHORS.md) · [Build guide](BUILD.md) · [Third-party notices](THIRD_PARTY_NOTICES.md) · [Permission record](docs/PERMISSIONS.md) · [Device test report](docs/TEST_REPORT.md)

An experimental local ARM64 Linux terminal for Android, built with Flutter, native Android code, PRoot and Ubuntu Base 24.04 LTS. It aims to run an integrated third-party command-line client without rooting Android, using a remote server or installing a desktop environment.

## Features

- Automated environment preparation, verification, recovery and diagnostics.
- Native PTY terminal, mobile input, UTF-8 drafts and resizable terminal geometry.
- Experimental integration with [wechat-cli](https://github.com/kevmo314/wechat-cli) for Linux ARM64, including QR authorization and attempted local session restoration.
- Single-session management and app-private storage. The legacy desktop experiment is retained separately.

## Status

Version `0.2.0-rc.1+21` is experimental. The private December 14, 2026 build passed release packaging, offline component tests and Flutter tests. An ARM64 Android emulator installed the APK and reached image preparation, but the full app startup was not validated. On December 15, 2026, maintainer 0ljc0 reported that the application works on their physical Android phone. Detailed results for QR authorization, bidirectional messaging, cold-start session restoration and error recovery have not been supplied. This documentation update did not rebuild the APK. See the [device test report](docs/TEST_REPORT.md) and [acceptance history](ACCEPTANCE.md).

## Development

Requirements: ARM64 Android device (API 24+; full compatibility unverified), Flutter 3.44.4 / Dart 3.12.2, JDK 17, Android SDK 36 and NDK 28.2.13676358 for full Android builds.

```sh
flutter pub get
flutter analyze --no-pub
flutter test --no-pub
python3 scripts/check_public_tree.py
```

This is a source-only repository. No third-party CLI executable, Ubuntu image, PRoot binary, CA bundle, prebuilt PTY, APK or signing secret is distributed here. Full local builds require the pinned runtime files described in [BUILD.md](BUILD.md) and [COMPONENTS.md](COMPONENTS.md). On December 15, 2026, Kevin Wang (kevmo314) agreed by email to the request to redistribute the Linux ARM64 binary within this project’s APK and publish that APK on GitHub Releases. This is not a general upstream source license. See the [permission record](docs/PERMISSIONS.md). Other component obligations must still be cleared. Publish a signed APK as a separate Release asset only after the [release checklist](docs/RELEASE_CHECKLIST.md) is satisfied; keep binaries and signing material out of Git.

Developed and maintained independently by [0ljc0](https://github.com/0ljc0). Contributions are welcome via [issues](https://github.com/0ljc0/pocket-linux-cli/issues) and [pull requests](https://github.com/0ljc0/pocket-linux-cli/pulls). No public personal email is provided. See [maintainers](MAINTAINERS.md) and [citation metadata](CITATION.cff).

Contributions are welcome: [contributing](CONTRIBUTING.md), [security](SECURITY.md), [privacy](PRIVACY.md).

## License

Project-owned code is offered under the [MIT License](LICENSE), Copyright © 2026 0ljc0; this grant covers only material the author has the right to license. Third-party software retains its own licensing terms; see [notices](THIRD_PARTY_NOTICES.md). Special thanks to [Kevin Wang (kevmo314)](https://github.com/kevmo314) and the [wechat-cli contributors](https://github.com/kevmo314/wechat-cli), including Kevin for granting the requested APK redistribution permission. This is an independent experimental project, not an official Tencent or WeChat client. Use only authorized accounts and data; service compatibility is not guaranteed.
