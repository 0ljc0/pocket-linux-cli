# Terminal WeChat

**Project name: Pocket Linux CLI**

![Version](https://img.shields.io/badge/version-0.2.0--fast.1-orange)
![Platform](https://img.shields.io/badge/platform-Android%20ARM64-3DDC84)
![License](https://img.shields.io/badge/license-MIT-blue)
![Status](https://img.shields.io/badge/status-experimental-lightgrey)

> **Use WeChat from a terminal on your Android phone.**
>
> Run a local ARM64 Linux userspace on Android and integrate the
> third-party `wechat-cli` command-line client. No Android root access
> or remote Linux server is required.

[简体中文](README.md) · [GitHub
repository](https://github.com/0ljc0/pocket-linux-cli) · [Build
guide](BUILD.md) · [Usage guide](docs/USAGE.zh-CN.md) · [Device test
report](docs/TEST_REPORT.md) · [Third-party
notices](THIRD_PARTY_NOTICES.md) · [Permission
record](docs/PERMISSIONS.md)

```{=html}
<!--
Add a real, privacy-scrubbed screenshot from an Android device:
1. Save it as docs/images/terminal-wechat.png
2. Hide QR codes, account identifiers, contacts, chat content, session tokens and other private data
3. Then enable the image below:
![Terminal WeChat running on Android](docs/images/terminal-wechat.png)
-->
```
## What is Terminal WeChat?

**Terminal WeChat** is an experimental application for Android ARM64
phones. It prepares a local Linux userspace on the device and integrates
the third-party project
[wechat-cli](https://github.com/kevmo314/wechat-cli) into a terminal
workflow.

The Android application manages the UI, local Linux environment and
terminal runtime. The actual WeChat command-line capabilities are
provided by the upstream `wechat-cli` project.

This is **not** Tencent's official WeChat Android app, nor a
terminal-themed port of its official UI. It is an independent Android
application that runs a third-party CLI in a local Linux environment.

**Project goal: make a local Linux terminal on an Android phone a
practical way to use a WeChat command-line client.**

## Intended workflow

The integration is experimental. Actual behavior depends on the device
environment and the upstream `wechat-cli` version.

1.  Install and open Terminal WeChat.
2.  Let the app check and prepare its local Linux environment.
3.  Enter the terminal and start the integrated `wechat-cli`.
4.  Follow the upstream client's instructions to authorize with the
    primary WeChat phone.
5.  Use the session and messaging capabilities exposed by the upstream
    CLI.
6.  On a later launch, the app attempts to reuse locally stored login
    state. Whether restoration succeeds depends on the upstream client
    and runtime environment.

> This describes the intended integration flow, not a claim that every
> step has been independently verified on every device. Refer to the
> current build and upstream documentation for actual behavior.

## Highlights

-   **Designed around WeChat CLI usage:** The primary purpose is to
    integrate `wechat-cli` into a local Android terminal, rather than
    provide a general-purpose Linux desktop.
-   **No Android root required:** PRoot runs a Linux userspace under
    ordinary Android app permissions. Root inside PRoot does not grant
    Android system root access.
-   **Runs locally on the phone:** Linux userspace processes and the
    terminal run on the Android device; no remote Linux server is
    required.
-   **Native PTY terminal:** Provides terminal sessions with UTF-8 input
    drafts, paste, key handling, font adjustment and terminal-size
    synchronization.
-   **Environment management:** Includes Ubuntu environment
    verification, extraction, checks, retry handling and diagnostics.
-   **Session and data isolation:** Provides single-session process
    management, explicit stop/exit handling and app-private storage.

## Architecture

``` mermaid
flowchart TD
    A[Android phone] --> B[Terminal WeChat app]
    B --> C[Flutter UI]
    C --> D[Android MethodChannel]
    D --> E[Kotlin runtime manager]
    E --> F[C / JNI PTY]
    F --> G[PRoot ARM64]
    G --> H[Ubuntu Base 24.04 ARM64]
    H --> I[wechat-cli ARM64]
    I --> J[WeChat-related services]
    E --> K[App-private data]
```

  Technology                Role
  ------------------------- -----------------------------------------
  Flutter / Dart            Android UI and interaction
  Kotlin                    Native runtime and process management
  C / JNI / PTY             Pseudo-terminal support
  PRoot ARM64               Run Linux programs in Android userspace
  Ubuntu Base 24.04 ARM64   Local Linux userspace
  wechat-cli                Upstream WeChat command-line client

## Version and validation status

Current version: **0.2.0-fast.1 (build 22, experimental performance build)**

This build adds startup tracing, reuse of successful environment verification results, fewer PRoot process launches, and foreground session reuse. In an offline Android ARM64 emulator component test, median time from TUI launch to an interactive conversation list decreased from 6421.5 ms to 1408.0 ms. This is not an end-to-end physical-device result. QR authorization, online synchronization, upgrade behavior, and device-specific startup performance still require physical-device validation.

- [Startup performance and regression report](docs/FAST_START.md)
- [Changelog](CHANGELOG.md)

On December 15, 2026, maintainer 0ljc0 confirmed that the application had been tested and was usable on a physical Android phone. The 0.2.0-fast.1 startup work has passed offline component-level tests in an Android ARM64 emulator, but no end-to-end physical-device performance results are available yet. QR authorization, bidirectional messaging, online authorization expiry, offline recovery, in-place upgrade, and cold-start/background-resume timings still require the physical-device checks described in the report.

Earlier development checks included ARM64 APK packaging, image
extraction, offline PTY tests and Flutter tests. An emulator previously
installed the APK and reached the image-preparation stage, but a
complete app startup was not validated in that test. The project
therefore does not claim compatibility with all Android devices or
complete coverage of every feature.

-   [Physical-device test report](docs/TEST_REPORT.md)
-   [Historical acceptance record](ACCEPTANCE.md)
-   [Changelog](CHANGELOG.md)
-   [Roadmap](docs/ROADMAP.md)

### Requirements

  -----------------------------------------------------------------------
  Item                                Requirement or note
  ----------------------------------- -----------------------------------
  Device                              Android phone

  CPU architecture                    ARM64 / `arm64-v8a`

  Android API                         API 24+; compatibility with other
                                      devices remains to be tested

  Root                                No Android system root required

  Linux userspace                     Ubuntu Base 24.04 ARM64

  Runtime                             PRoot

  Storage                             At least 512 MB recommended; actual
                                      needs depend on runtime assets

  Network                             Required for authorization, service
                                      access and some dependency setup
  -----------------------------------------------------------------------

## Source code, build and runtime assets

This is a **source-code repository**, not a ready-to-install APK. The
public repository does not include these runtime assets or sensitive
files:

-   Third-party `wechat-cli` executable
-   Ubuntu Base image
-   PRoot executable
-   CA certificate bundle
-   Prebuilt PTY files
-   APK packages
-   Android signing keys, passwords or account session data

Basic source checks:

``` bash
flutter pub get
flutter analyze --no-pub
flutter test --no-pub
python3 scripts/check_public_tree.py
```

A complete APK build requires the pinned runtime assets and the
corresponding integrity checks, build, signing and verification steps.
Read:

-   [BUILD.md --- Build guide](BUILD.md)
-   [COMPONENTS.md --- Components and versions](COMPONENTS.md)
-   [docs/APK_RELEASE.md --- APK release guide](docs/APK_RELEASE.md)
-   [docs/RELEASE_CHECKLIST.md --- Release
    checklist](docs/RELEASE_CHECKLIST.md)

Developers who hold the private development archive may import runtime
assets from their own local archive as described in the build guide. Do
not commit third-party executables, runtime images, APKs, signing keys
or personal login data to Git history.

## Upstream project and permission

The integrated WeChat command-line client comes from:

**[kevmo314/wechat-cli](https://github.com/kevmo314/wechat-cli)**

Special thanks to upstream author Kevin Wang
([kevmo314](https://github.com/kevmo314)) and the project contributors.

On December 15, 2026, the maintainer received email permission for the
specific request to redistribute the Linux ARM64 binary inside the
Pocket Linux CLI APK and publish that APK through GitHub Releases. The
project records the date, scope and limitations of this permission.

This email permission does not place `wechat-cli` under the MIT License.
It does not automatically grant rights to modify or relicense upstream
source code, distribute the binary independently, sublicense it, or
cover every future version. Other third-party components remain subject
to their own licenses and corresponding source, attribution and
redistribution obligations.

Details:

-   [Third-party notices](THIRD_PARTY_NOTICES.md)
-   [wechat-cli permission record](docs/PERMISSIONS.md)
-   [Component inventory](COMPONENTS.md)

## Repository structure

``` text
pocket-linux-cli/
├── android/               Android native project (Kotlin / Java / C)
├── lib/                   Flutter UI and terminal code
├── test/                  Flutter automated tests
├── checks/                Runtime and component checks
├── scripts/               Build, asset import and validation scripts
├── third_party/           Third-party dependency records and notices
├── docs/                  Usage, build, test and release documentation
├── .github/               GitHub Actions, Issue and PR templates
├── README.md              Chinese project overview
├── README.en.md           English project overview
├── LICENSE                MIT License
├── BUILD.md               Build guide
└── THIRD_PARTY_NOTICES.md Third-party notices
```

## Maintainer and contributions

-   **Product name:** Terminal WeChat（终端版微信）
-   **Project / repository name:** Pocket Linux CLI
-   **Developer and maintainer:** [0ljc0](https://github.com/0ljc0)
-   **GitHub repository:**
    [0ljc0/pocket-linux-cli](https://github.com/0ljc0/pocket-linux-cli)

Contributions are welcome:

-   [Report a bug or
    issue](https://github.com/0ljc0/pocket-linux-cli/issues)
-   [Suggest a
    feature](https://github.com/0ljc0/pocket-linux-cli/issues)
-   [Submit a pull
    request](https://github.com/0ljc0/pocket-linux-cli/pulls)

Please read [CONTRIBUTING.md](CONTRIBUTING.md) first. For security
matters, see [SECURITY.md](SECURITY.md). Before submitting logs or
screenshots, remove QR codes, account identifiers, contacts, chat
content, session data, access tokens and other private information.

## License

Code and files created by 0ljc0 and legally available for licensing
under this project are offered under the [MIT License](LICENSE).

Copyright © 2026 0ljc0

The MIT grant does not cover third-party components or change the
original licenses of upstream projects and dependencies. See
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for details.

## Disclaimer

1.  This is an independent experimental project. It is not affiliated
    with, endorsed by or officially partnered with Tencent, WeChat or
    their affiliates.
2.  This is not the official WeChat Android client. Compatibility of the
    third-party `wechat-cli` with WeChat services is not guaranteed.
3.  The project does not claim to reimplement or own WeChat's official
    communication protocol. Actual capabilities depend on the upstream
    CLI and related services.
4.  Users are responsible for complying with WeChat and relevant service
    terms, and must only access accounts and data they are authorized to
    use.
5.  Protect login credentials, session files and personal data. Do not
    publish sensitive logs or chat content in project reports.

------------------------------------------------------------------------

**Terminal WeChat --- use a WeChat command-line client from a terminal
on your Android phone.**

Project name: Pocket Linux CLI · Developer:
[0ljc0](https://github.com/0ljc0)
