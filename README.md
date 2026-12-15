# Pocket Linux CLI

![Version](https://img.shields.io/badge/version-0.2.0--rc.1-orange) ![Platform](https://img.shields.io/badge/Android-ARM64-3DDC84) ![License](https://img.shields.io/badge/license-MIT-blue) ![Status](https://img.shields.io/badge/status-experimental-lightgrey)

**在未 Root 的 Android 手机上运行本地 Linux 用户空间及第三方命令行客户端。**

[English](README.en.md) · [作者](AUTHORS.md) · [GitHub 仓库](https://github.com/0ljc0/pocket-linux-cli) · [构建指南](BUILD.md) · [使用指南](docs/USAGE.zh-CN.md) · [真机验证](docs/TEST_REPORT.md) · [验收记录](ACCEPTANCE.md) · [第三方许可](THIRD_PARTY_NOTICES.md) · [授权记录](docs/PERMISSIONS.md)

Pocket Linux CLI 是 Pocket Linux 的实验性终端分支，基于 Flutter 和 Android 原生运行时，利用 PRoot 在 ARM64 Android 设备上启动 Ubuntu Base 24.04 LTS。项目目标是让用户无需手动安装 Termux、配置完整桌面或使用远程服务器，即可在手机本机运行第三方 CLI。

## 功能

- 自动校验、展开和检查 Ubuntu 环境，提供失败重试和修复。
- 通过真实 PTY 运行终端，支持中文草稿、粘贴、按键、字体调整与终端尺寸同步。
- 接入独立的 `wechat-cli` 实验流程：二维码授权、终端会话、尝试复用本地登录状态。
- 单会话进程管理、明确停止/退出、脱敏诊断和本地数据隔离。
- 保留旧版设备检查及图形实验入口，后者不属于 CLI 验收范围。

## 架构

```mermaid
flowchart TD
    UI[Flutter UI] --> MC[Android MethodChannel]
    MC --> RT[Kotlin CLI runtime]
    RT --> PTY[C / JNI PTY]
    PTY --> P[PRoot ARM64]
    P --> U[Ubuntu Base 24.04 ARM64]
    U --> CLI[wechat-cli ARM64]
    CLI --> S[External service]
    RT --> D[App-private data]
```

## 当前状态

**0.2.0-rc.1（构建号 21）为实验候选版，不是稳定版。** 2026-12-14 的私人测试包完成了 ARM64 APK 构建、签名、镜像解包、离线 PTY 测试及 Flutter 测试；模拟器中已安装并进入镜像准备阶段，但完整应用启动未通过验证。2026-12-15，开发者 0ljc0 确认已在自己的 Android 手机上实机验证软件可用；各项扫码、双向消息、冷启动复用与异常恢复的详细记录尚未提供。本次文档更新未重新编译 APK。详见 [真机验证报告](docs/TEST_REPORT.md) 和 [历史验收](ACCEPTANCE.md)。

| 条件 | 说明 |
| --- | --- |
| Android | API 24+；已有开发者真机可用反馈，其他机型兼容性待测 |
| CPU | arm64-v8a / AArch64 |
| Root | 不需要系统 Root；PRoot 内的 root 不等于 Android Root |
| 存储 | 建议至少 512 MB 可用空间 |
| 网络 | 账号授权、服务访问及部分依赖安装需要联网 |

## 开发与构建

本仓库只公开有权发布的项目源码、配置、测试和声明。为保持源码仓库精简、明确许可边界及保障供应链安全，**不附带微信 CLI 二进制、Ubuntu 镜像、PRoot 二进制、CA 文件、预编译 PTY、APK 或签名私钥**。本地构建完整 APK 需要准备固定版本运行资源。

```bash
flutter pub get
flutter analyze --no-pub
flutter test --no-pub
python3 scripts/check_public_tree.py
```

完整 APK 的资源准备、完整性校验、构建、签名和验证步骤见 [BUILD.md](BUILD.md)。私人 RC1 源码包持有者可从自己的本地归档导入原运行资源（不会下载或公开任何组件）：

```bash
python3 scripts/import_runtime.py /path/to/Pocket-Linux-CLI-0.2.0-rc1-source.zip
```

2026-12-15，Kevin Wang（kevmo314）通过邮件同意在本项目 APK 中再分发其 Linux ARM64 二进制，并在 GitHub Releases 发布该 APK；见 [授权记录](docs/PERMISSIONS.md)。其他组件的许可与对应源码义务仍须核实。满足 [发布清单](docs/RELEASE_CHECKLIST.md) 后，可将签名 APK 作为独立 Release 资产发布，不提交至 Git 源码历史。没有旧归档的开发者可参照 [组件说明](COMPONENTS.md) 自行取得合法副本；运行时检查固定哈希，其他版本需要单独适配和验证。此仓库不保证第三方账号服务持续可用。

## 目录

```text
lib/                 Flutter 页面与终端
android/             Android Kotlin / Java / C 运行时与工程配置
scripts/             本地资源导入、校验与发布检查
checks/              离线运行、镜像和 Android 组件测试
test/                Flutter 自动化测试
third_party/         依赖版本、声明和镜像处理脚本
docs/                用户、开发与历史文档
.github/             CI、Issue 与 PR 模板
```

## 开发者与维护

本项目由 [0ljc0](https://github.com/0ljc0) 个人开发和维护。项目欢迎外部贡献；公开交流通过 [GitHub Issues](https://github.com/0ljc0/pocket-linux-cli/issues) 和 [Pull Requests](https://github.com/0ljc0/pocket-linux-cli/pulls) 进行。个人邮箱不公开。详见 [维护者说明](MAINTAINERS.md) 和 [引用信息](CITATION.cff)。

## 贡献和安全

欢迎提交可复现的运行时问题、UI 改进及文档 PR。参见 [CONTRIBUTING.md](CONTRIBUTING.md) 和 [SECURITY.md](SECURITY.md)。反馈时请勿上传二维码、登录目录、聊天内容、联系人、密钥或个人日志。

## 许可证与致谢

项目自有代码采用 [MIT License](LICENSE)。版权所有 © 2026 0ljc0；仅授权其有权许可的项目内容。第三方组件保留其原始许可和归属，详见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。特别感谢 [Kevin Wang（kevmo314）](https://github.com/kevmo314) 及 [wechat-cli](https://github.com/kevmo314/wechat-cli) 贡献者提供上游 CLI，并感谢 Kevin 同意上述 APK 再分发请求。上游组件不属于本项目 MIT 授权范围。感谢 Flutter、xterm.dart、PRoot、Ubuntu 和 Go 的开发者。Pocket Linux CLI 不是腾讯官方产品，也不代表或保证微信服务兼容性。请遵守服务条款，仅使用自己有权操作的账号和数据。
