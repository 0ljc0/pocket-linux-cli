# 组件版本与固定资源

本仓库沿用私人 RC1 的运行接口与 SHA-256 固定值，不附带运行资源。`third_party/runtime-lock.json` 是导入检查清单，Android `CliEnvironment.kt` 同样校验核心资源。请勿通过修改校验逻辑来绕过不匹配的文件。

| 组件 | RC1 来源 / 版本 |
| --- | --- |
| Pocket Linux | 原用户 0.1.0-dev.6 工程，继承其 Flutter 与 Android 源码。 |
| Ubuntu Base | [24.04.5 ARM64](https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/)，原始镜像 SHA-256 `a91d5a93010193712d346d761372b7c9db6dfcf093893161c64ca107f05914f2`。使用 `third_party/prepare_rootfs.py` 处理硬链接。 |
| PRoot / loader | [v26.08.25-7266fb3](https://github.com/ahmed-alnassif/proot/releases/tag/v26.08.25-7266fb3) ARM64；原 ZIP SHA-256 `045ced0a516d0ec419e11ff8cafdb641fb490ea49fc747704fedecc88cab1155`。对应源码 [Termux PRoot](https://github.com/termux/proot/tree/7266fb3)，talloc 2.4.3；从合法副本中取得 `proot`、`loader`，按清单目标名放置。 |
| CLI | [kevmo314/wechat-cli](https://github.com/kevmo314/wechat-cli/tree/9579d94e039702515e4bd5d488b7b4e68d63f906)，提交 `9579d94e039702515e4bd5d488b7b4e68d63f906`，版本 0.3.0，历史 Go 1.27.5。维护者已取得本项目 APK 内嵌并在 GitHub Releases 发布的许可（见 [授权记录](docs/PERMISSIONS.md)）；其他获取、修改及分发行为须另行核实权利；`scripts/verify-cli.sh` 用于本地比较。 |
| CA | [curl CA Extract](https://curl.se/docs/caextract.html)，原文件头日期 2026-12-03；滚动更新的当前版本不一定匹配旧哈希。 |
| PTY | `android/app/src/main/cpp/pocket_pty.c`，使用 Android NDK 28.2.13676358，API 24，16 KiB 对齐，本地重新构建。 |
| Flutter terminal | xterm.dart 4.0.0，`pubspec.lock` 固定依赖。 |

原始来源记录见 [COMPONENTS-rc1.md](docs/history/COMPONENTS-rc1.md)；旧包的校验记录见 [package.txt](checks/results/package.txt)。公共源码与本地资源的许可边界见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。历史上游链接可能失效；本项目不提供未经授权的镜像或替代下载地址。
