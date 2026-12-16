# 测试报告 / Test report

本报告集中保存历史构建、离线组件、启动性能和真机验证结果。不同版本分开记录；未提供证据的项目保持“待测”，不因维护者的总体反馈自动标记为通过。

## 0.2.0-rc.1（build 21）

记录日期：2026-12-14　｜　应用 ID：`com.pocketlinux.terminal`　｜　目标：Android ARM64

**结论：**签名 APK 大小为 41,986,501 字节，已在 Android 10 ARM64 模拟器安装并进入前台；应用确认到 Ubuntu 镜像准备阶段，但完整启动链未通过。未连接历史目标设备 iQOO Z9 Turbo，真实授权、双向收发和重启复用均未完成。

### 已完成的验证

| 范围 | 结果 |
| --- | --- |
| Release 构建 | Gradle `assembleRelease` 成功；APK v2 签名、3072 位 RSA 证书、16 KiB ZIP 对齐、非调试、ARM64、API 36 检查通过。 |
| 源码复建 | 100 个源文件和资源校验通过；JNI 与 Release 构建成功；64 个 ZIP 条目中 63 个字节一致，仅 `libapp.so` 不同。 |
| Ubuntu 镜像 | 3,413 个条目一致，包括 2,564 个普通文件、655 个目录和 194 个符号链接；内容、执行位和链接目标检查通过。 |
| 上游 CLI | Go 1.27.5；模块校验、`go test`、`go vet`、`go test -race` 通过；包内程序通过 AArch64 ELF 检查。 |
| ARM64 Linux 离线 | QEMU 用户态下版本、空配置 `logged_out`、真实 PTY、备用屏幕、80×26→40×26→68×22、中文多行粘贴、Ctrl+Q 退出和注销清理通过；未发送网络消息。 |
| Flutter | 静态分析无问题；7 项组件和输入测试通过。 |
| Android 组件 | Android 10 ARM64（API 29）普通 shell 用户下离线测试通过；Ubuntu 24.04、`dpkg arm64`、CLI 0.3.0、资源校验和 3 次未登录识别通过。 |

### 未完成或受环境影响的验证

- Android 7.1/9 模拟器发生系统进程故障；Android 10 模拟器的 zygote 重启导致 Activity 服务中断，之后返回 Error type 3，未验证应用内解压完成、终端启动或联网登录。
- Linux 主机上的登录探测因域名解析阶段网络不可达而结束，没有取得登录码，也没有扫码、授权或发送操作。
- 目标真机型号、Android 版本、实际 APK 哈希及 T01–T11 逐项结果未提供。扫码、双向文字、中文输入、停止/恢复、断网、后台、锁屏、横竖屏、退出登录和覆盖升级均保持待测。

### 包与签名校验数据

签名证书 SHA-256：`051b7d039b8de1d50e477d6eae79f573d1529d0489151788004743542b5a6db2`；公钥 SHA-256：`264b75b12652ad4eb89c5bcd470b8714228c49b91933857bdb14b26b30048ce2`。

| 项目 | 值 |
| --- | --- |
| 包名 / 版本 | `com.pocketlinux.terminal` / `0.2.0-rc.1` / build 21 |
| ABI / SDK | `arm64-v8a` / min 24 / target 36 |
| `cacert.pem` | `e356a5219f234da64b8589947e3a6f1ed9fc0906358c8d354d804bf3c0ff2f12` |
| `start-desktop.sh` | `05f2b72a90fe8e96fef6a3d0af535e8b629f3e849d8e68cade3afbdb8ec27c0` |
| `ubuntu-arm64.tgz` | `cb94a51a350318b7bf3cf270ad601a4e10635e182e6047eb0e42d47e9e20cc60` |
| `wechat-arm64` | `2b5fb10b352e6c38a6272896cd87c48480a179365e346041fb0412a52a77ffb4` |
| `libpocket_loader.so` | `2ce60d6548f5abdd0656b3042f26ba250779b38b47a8c0968ef4832a6b55df95` |
| `libpocket_proot.so` | `e4f3cf307474fdd64d4609f72f2eca379924edbf7dfd1592b33f78296cfaad0b` |
| `libpocket_pty.so` | `bab60268c8b22d0c503f16ef5a1fdff1a1f538f7e5eb1239b7fbb94f3ad5ef81` |
| APK SHA-256 | `2a65593042280b8ee69cf919f6328831291d9b8d4f39ef49c63c9fae08c7cb61` |

## 0.2.0-fast.1（build 22）启动性能回归

记录日期：2026-12-16　｜　Android ARM64 Release　｜　证据为离线模拟器、QEMU 和自动化检查，不代表真机端到端性能。

### 性能数据

| 测试终点 | 样本 | 原路径 P50 | 新路径 P50 | 原路径 P95 | 新路径 P95 |
| --- | ---: | ---: | ---: | ---: | ---: |
| Android ARM64 组件：启动 TUI 至会话列表可写 | 6 | 6421.5 ms | 1408.0 ms | 7029 ms | 1669 ms |
| Linux ARM64 CLI：创建 PTY 至列表和第 100 条消息 | 15 | 5292.246 ms | 272.135 ms | 5349.953 ms | 324.829 ms |

环境准备到断网返回的中位数为 14193.599 ms → 1461.040 ms；登录本地检查为 5954.790 ms → 1.519 ms；进程创建累计为 91.679 ms → 无调用。以上只覆盖离线测试路径，不能外推到手机点击、服务器认证或消息同步。

### 回归与完整性结果

- Gradle 9.1.0 Release 构建成功；Java 解包比较 3,413 项通过。
- Go 1.27.5 模块校验、测试、静态检查和竞态测试通过。
- Flutter 分析无问题；组件与输入测试 7/7 通过；运行策略断言 35 项通过；Python 测试 8/8 通过。
- Linux PTY、Android ARM64 离线组件、镜像一致性和两个 Release APK 的签名、资源及 ZIP 对齐检查通过。
- 启动场景 `first`、`cold`、`resume`、`upgrade`、`repair` 已有离线证据；真机首帧、登录服务、消息同步、覆盖升级和后台恢复仍待测。

### 真机复测清单

记录设备型号、Android 版本、APK 版本与 SHA-256、网络和省电设置。至少覆盖：完整启动和环境自检、扫码进入会话、双向文字与中文输入、停止/冷启动/后台恢复、断网重连、锁屏、横竖屏、异常修复、退出登录及覆盖升级。仅使用本人控制的测试账号，不提交二维码、聊天内容、凭据或签名备份。

诊断字段和构建/离线复查命令见同目录的 [FAST_START.md](FAST_START.md)。

## 真机总体状态

2026-12-15 维护者报告已在自己的 Android 手机上验证软件可用；未提供逐项日志、设备系统版本或实际安装包哈希，因此不能据此宣称所有功能通过或所有 Android 设备兼容。本次文档整理未重新编译 APK，也未独立完成真机测试。

授权和上游致谢见 [PERMISSIONS.md](PERMISSIONS.md) 与 [AUTHORS.md](../AUTHORS.md)；第三方许可见 [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md)。
