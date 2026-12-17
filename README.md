# 终端版微信（Terminal WeChat）

**工程仓库名：pocket-linux-cli**

![Version](https://img.shields.io/badge/version-0.2.0--fast.2-orange)
![Platform](https://img.shields.io/badge/platform-Android%20ARM64-3DDC84)
![License](https://img.shields.io/badge/license-MIT-blue)
![Status](https://img.shields.io/badge/status-experimental-lightgrey)

> **让手机终端也能使用微信。**
>
> 在 Android 手机上运行本地 ARM64 Linux
> 用户空间，并集成第三方微信命令行客户端 `wechat-cli`。无需 Android
> Root，也不依赖远程 Linux 服务器。

[English](README.en.md) · [GitHub
仓库](https://github.com/0ljc0/pocket-linux-cli) · [构建指南](BUILD.md)
· [使用指南](docs/USAGE.zh-CN.md) · [真机验证报告](docs/TEST_REPORT.md)
· [第三方许可](THIRD_PARTY_NOTICES.md) · [授权记录](docs/PERMISSIONS.md)

```{=html}
<!--
真实运行截图待补充：
1. 将脱敏后的 Android 真机截图保存为 docs/images/terminal-wechat.png
2. 确认二维码、账号、联系人、聊天内容、会话令牌等隐私信息已遮挡
3. 再启用下面这一行：
![终端版微信运行截图](docs/images/terminal-wechat.png)
-->
```
## 项目是什么？

**终端版微信**是一款面向 Android ARM64
手机的实验性应用。它在手机本地建立 Linux 运行环境，并将第三方项目
[wechat-cli](https://github.com/kevmo314/wechat-cli)
集成到终端中，让用户能够通过命令行方式进行微信相关交互。

它不是腾讯官方微信客户端，也不是把 Android
微信界面搬进终端；它采用的是独立的第三方 CLI 项目。终端版微信负责
Android 应用界面、本地 Linux 环境管理和终端运行，实际微信 CLI 能力由上游
`wechat-cli` 提供。

**项目定位：一个在 Android 手机上运行、以微信命令行交互为核心用途的本地
Linux 终端应用。**

## 使用流程

当前版本的集成流程为实验性实现，具体表现取决于设备环境及上游
`wechat-cli` 版本：

1.  安装并打开终端版微信。
2.  应用检查并准备本地 Linux 运行环境。
3.  进入终端并启动集成的 `wechat-cli`。
4.  按上游客户端提示使用主手机微信扫码授权。
5.  在终端中使用上游 CLI 提供的会话和消息交互能力。
6.  再次启动时，应用会尝试使用本地保存的登录状态；能否恢复取决于上游客户端及运行环境。

> 注意：这里描述的是项目设计和当前集成流程，不代表所有步骤已在所有设备上完成逐项验收。请以当前版本的实际表现和上游项目文档为准。

## 核心特点

-   **面向微信终端使用场景：** 项目的主要用途是把 `wechat-cli` 集成到
    Android 本地终端，而不是提供通用桌面 Linux。
-   **无需 Android Root：** 使用 PRoot 在普通 Android 应用权限下运行
    Linux 用户空间。PRoot 环境中的 root 身份不等于取得 Android 系统 Root
    权限。
-   **手机本地运行：** Linux 用户空间和终端进程运行在 Android
    设备本机，不要求连接远程 Linux 服务器。
-   **真实 PTY 终端：** 通过 PTY
    提供终端会话，支持中文输入草稿、粘贴、按键、字体调整及终端尺寸同步。
-   **运行环境管理：** 提供 Ubuntu
    环境校验、展开、检查、失败重试和诊断能力。
-   **会话与数据隔离：**
    提供单会话进程管理、停止/退出操作及应用私有目录存储。

## 技术架构

``` mermaid
flowchart TD
    A[Android 手机] --> B[终端版微信 App]
    B --> C[Flutter UI]
    C --> D[Android MethodChannel]
    D --> E[Kotlin 运行时管理]
    E --> F[C / JNI PTY]
    F --> G[PRoot ARM64]
    G --> H[Ubuntu Base 24.04 ARM64]
    H --> I[wechat-cli ARM64]
    I --> J[微信相关服务]
    E --> K[应用私有数据目录]
```

  技术                      在项目中的作用
  ------------------------- ------------------------------------
  Flutter / Dart            Android 应用界面与交互
  Kotlin                    Android 原生运行时和进程管理
  C / JNI / PTY             提供终端伪终端能力
  PRoot ARM64               在 Android 用户空间运行 Linux 程序
  Ubuntu Base 24.04 ARM64   本地 Linux 用户空间
  wechat-cli                上游微信命令行客户端

## 当前版本与验证状态

当前版本：**0.2.0-fast.2（build 23，交互与时间同步优化版）**

本版本改进：终端点击不再直接调出软键盘，统一通过底部键盘按钮输入；登录二维码页面启用截屏保护，聊天页面允许截屏；Android 手机系统时钟由宿主 Linux 内核提供；手机当前时区通过 `TZ` 传递给 CLI 与 Ubuntu 图形运行环境。运行中的终端进程不会动态改变环境变量，修改手机时区后重新启动终端会应用新时区。

本版本增加启动阶段计时、环境验证结果复用、PRoot 子进程精简和前后台会话复用。Android ARM64 模拟器离线分段测试中，TUI 到会话列表可操作的 P50 从 6421.5 ms 降至 1408.0 ms。该数据不代表真机端到端启动时间；扫码、线上消息同步、覆盖升级和不同设备的启动表现仍需真机验收。

- [启动性能优化与回归报告](docs/FAST_START.md)
- [变更记录](CHANGELOG.md)

2026 年 12 月 15 日，开发者 0ljc0 确认已在 Android 手机上实机验证软件可用。0.2.0-fast.1 的启动性能专项测试已完成模拟器离线分段验证，但尚未形成真机端到端性能数据。扫码授权、双向消息、线上授权失效、断网恢复、覆盖升级及冷启动/后台恢复耗时仍需按报告中的步骤验收。

此前的开发测试还包括 ARM64 APK 构建、镜像解包、离线 PTY 测试和 Flutter
测试；模拟器曾安装 APK
并进入镜像准备阶段，但当时未完成完整应用启动验证。因此，目前不能据此宣称已覆盖所有
Android 设备或全部功能场景。

-   [真机验证报告](docs/TEST_REPORT.md)
-   [测试报告](docs/TEST_REPORT.md)
-   [版本更新日志](CHANGELOG.md)
-   [后续开发计划](docs/ROADMAP.md)

### 运行要求

  项目          要求或说明
  ------------- ---------------------------------------------
  设备          Android 手机
  CPU 架构      ARM64 / `arm64-v8a`
  Android API   API 24+（其他机型兼容性仍待验证）
  Root          不需要 Android 系统 Root
  Linux 环境    Ubuntu Base 24.04 ARM64
  运行方式      PRoot
  存储空间      建议至少预留 512 MB；实际需求随运行资源变化
  网络          登录授权、服务访问及部分依赖准备需要网络

## 源码、构建与运行资源

本仓库是**源码仓库**，不等同于可直接安装的
APK。公开仓库不附带以下运行资源或敏感文件：

-   `wechat-cli` 第三方二进制
-   Ubuntu Base 镜像
-   PRoot 运行二进制
-   CA 证书包
-   预编译 PTY 文件
-   APK 安装包
-   Android 签名私钥、密码及账号登录数据

基础源码检查：

``` bash
flutter pub get
flutter analyze --no-pub
flutter test --no-pub
python3 scripts/check_public_tree.py
```

完整 APK
构建需要按项目锁定版本准备运行资源，并完成资源校验、构建、签名和验证。请先阅读：

-   [BUILD.md：构建指南](BUILD.md)
-   [COMPONENTS.md：组件与版本说明](COMPONENTS.md)
-   [docs/APK_RELEASE.md：APK 发布指南](docs/APK_RELEASE.md)
-   [docs/RELEASE_CHECKLIST.md：发布检查清单](docs/RELEASE_CHECKLIST.md)

私人开发归档持有者可按构建指南从自己的本地归档导入资源。不要将第三方二进制、运行镜像、APK、签名密钥或个人登录数据提交到
Git 源码历史。

## 第三方项目与授权说明

本项目集成的微信命令行客户端来自：

**[kevmo314/wechat-cli](https://github.com/kevmo314/wechat-cli)**

感谢上游作者 Kevin
Wang（[kevmo314](https://github.com/kevmo314)）及项目贡献者。

2026 年 12 月 15
日，项目维护者通过电子邮件获得上游作者对特定请求的同意：允许在 Pocket
Linux CLI 的 APK 中再分发其 Linux ARM64 二进制，并通过 GitHub Releases
发布该 APK。项目已记录该许可的日期、范围和边界。

该邮件许可不等于 `wechat-cli` 获得 MIT
许可证，也不自动授予上游源码修改、重新许可、独立分发二进制、转授权或所有未来版本的权利。其他第三方组件仍须遵循各自许可证，并完成相应的源码、版权声明和再分发义务核查。

详细信息：

-   [第三方许可与归属](THIRD_PARTY_NOTICES.md)
-   [wechat-cli 授权记录](docs/PERMISSIONS.md)
-   [依赖组件说明](COMPONENTS.md)

## 项目结构

``` text
pocket-linux-cli/
├── android/              Android 原生工程（Kotlin / Java / C）
├── lib/                  Flutter 界面与终端代码
├── test/                 Flutter 自动化测试
├── checks/               运行环境及组件检查
├── scripts/              构建、资源导入与校验脚本
├── third_party/          第三方依赖记录及许可文件
├── docs/                 使用、构建、测试和发布文档
├── .github/              GitHub Actions、Issue 和 PR 模板
├── README.md             中文项目说明
├── README.en.md          英文项目说明
├── LICENSE               MIT 许可证
├── BUILD.md              构建指南
└── THIRD_PARTY_NOTICES.md 第三方声明
```

## 开发者与参与贡献

-   **项目展示名称：** 终端版微信（Terminal WeChat）
-   **工程 / 仓库名称：** Pocket Linux CLI
-   **开发者与维护者：** [0ljc0](https://github.com/0ljc0)
-   **GitHub 仓库：**
    [0ljc0/pocket-linux-cli](https://github.com/0ljc0/pocket-linux-cli)

欢迎通过以下方式参与项目：

-   [提交 Bug 或问题](https://github.com/0ljc0/pocket-linux-cli/issues)
-   [提出功能建议](https://github.com/0ljc0/pocket-linux-cli/issues)
-   [提交 Pull Request](https://github.com/0ljc0/pocket-linux-cli/pulls)

请先阅读 [CONTRIBUTING.md](CONTRIBUTING.md)。安全问题请参阅
[SECURITY.md](SECURITY.md)。提交日志或截图前，请删除二维码、账号、联系人、聊天内容、会话数据、访问令牌及其他隐私信息。

## 许可证

本项目中由 0ljc0 创作且有权授权的代码和文件采用 [MIT License](LICENSE)。

Copyright © 2026 0ljc0

MIT
许可不覆盖第三方组件，也不会改变上游项目或其他依赖的原始许可证。具体范围请阅读
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

## 免责声明

1.  本项目是独立开发的实验性项目，与腾讯、微信及其关联公司不存在官方隶属、背书或合作关系。
2.  本项目不是微信官方 Android 客户端，也不保证第三方 `wechat-cli`
    始终兼容微信服务。
3.  项目不重新实现或声称拥有微信官方通信协议；实际功能由上游 CLI
    和相关服务决定。
4.  使用者应自行遵守微信及相关服务条款，并仅操作自己有权使用的账号和数据。
5.  请自行保护登录凭据、会话文件和个人数据。项目反馈中不要公开敏感日志或聊天内容。

------------------------------------------------------------------------

**终端版微信（Terminal WeChat）------让手机终端也能使用微信。**

工程名称：Pocket Linux CLI · 开发者：[0ljc0](https://github.com/0ljc0)
