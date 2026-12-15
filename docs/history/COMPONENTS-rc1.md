> 历史文档（2026-12-14 私人测试包）：不适用于公开源码包的直接构建或公开分发。当前步骤以根目录 BUILD.md 为准。

# 组件来源与复现记录

| 组件 | 来源与版本 |
| --- | --- |
| Pocket Linux | 用户既有 0.1.0-dev.6 源码归档。原始 ZIP 的 SHA-256 为 603dc5c551e87211fc240cca19a3574ce515aeda3c129b5a7b565d0cc5b59d7f。归档未带 Git 历史，本版用版本号、构建号和归档哈希标识。 |
| Ubuntu Base | [Canonical Ubuntu Base 24.04 ARM64](https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/)，24.04.5 LTS。原镜像的 SHA-256 由原工程记录为 a91d5a93010193712d346d761372b7c9db6dfcf093893161c64ca107f05914f2。本次沿用原工程用 third_party/prepare_rootfs.py 处理硬链接后的归档，核验打包文件与解压内容。 |
| PRoot | 复用旧工程的 [v26.08.25-7266fb3](https://github.com/ahmed-alnassif/proot/releases/tag/v26.08.25-7266fb3) ARM64 proot 和 loader。[Termux PRoot](https://github.com/termux/proot/tree/7266fb3)、talloc 2.4.3 源码及原构建归档在 third_party 下。 |
| 微信 CLI | [kevmo314/wechat-cli](https://github.com/kevmo314/wechat-cli/tree/9579d94e039702515e4bd5d488b7b4e68d63f906)，固定提交 9579d94e039702515e4bd5d488b7b4e68d63f906，程序报告 wechat-cli 0.3.0。使用 Go 1.27.5 从该提交独立编译原版 Linux ARM64 程序。参数见 scripts/verify-cli.sh。交付包内程序 SHA-256 为 2b5fb10b352e6c38a6272896cd87c48480a179365e346041fb0412a52a77ffb4。 |
| Go 依赖 | third_party/go.mod、go.sum 记录固定提交的依赖。third_party/notices 收录 ARM64 可执行程序涉及的 Go 软件包许可与声明。 |
| Flutter 终端 | [xterm.dart 4.0.0](https://pub.dev/packages/xterm/versions/4.0.0)，使用 pubspec.lock 固定依赖摘要。可在应用的「使用说明」中查看 Flutter 和 Dart 包的许可。 |
| CA 证书 | [curl CA Extract](https://curl.se/docs/caextract.html) 的 [cacert.pem](https://curl.se/ca/cacert.pem)。包头日期为 2026-12-03，来源为 Mozilla 公开 CA 数据。已使用下载时的 SHA-256 文件核对。 |
| 原生终端 | 本次新增 JNI 与 C 源码，见 android/app/src/main/cpp/pocket_pty.c。使用 NDK r28c，ARM64 API 24，16 KiB 段对齐。 |
| dsh-Go | 本次直接复用用户已有的运行环境。没有引入 dsh-Go 的源码或 APK，故没有 dsh-Go 构建提交。 |

## 使用范围

本次仅为用户指定方案制作个人本机测试包。所选 wechat-cli 提交的根目录未见独立 LICENSE 文件。项目包提供 Pocket Linux 集成源码、上游固定提交地址、构建脚本与未改动的 CLI 编译产物。未取得公开再分发授权。若需要公开发布或商用，请先核对许可、依赖条款及第三方组件的授权。

此版本使用第三方客户端。未改动上游的微信协议、设备认证、登录挑战处理或账号规则。请勿将本次运行测试当成腾讯官方 Linux 客户端的兼容性结论。Ubuntu 软件包的版权说明保留在镜像中，相应源码可以根据版本从 [Ubuntu 源码仓库](https://launchpad.net/ubuntu) 获取。

## 完整性

实际签名证书、公钥信息、ZIP 对齐检查及运行组件逐项 SHA-256 见 [checks/results/package.txt](../../checks/results/package.txt)。
