# 构建指南

当前公开版是源码仓库，不附完整 APK。Flutter 代码检查和单元/组件测试不需要第三方运行资源；构建可运行的 Android APK 需要先合法取得固定资源。

## 1. 工具链

历史 RC1 使用 Linux x86_64、Flutter 3.44.4、Dart 3.12.2、JDK 17、Android SDK 36、Build Tools 36.0.0、NDK 28.2.13676358、Gradle 9.1.0、AGP 9.0.1。设置 `ANDROID_HOME`、`JAVA_HOME` 并将 Flutter、JDK、Android Build Tools、ADB 和 Python 3.10+ 加入 PATH。Linux 上执行 `chmod +x android/gradlew`。当前环境未重新验证该工具链的完整 Android 构建。

## 2. 恢复本地资源（仅供合法本地使用）

如果持有自己的私人 RC1 原始源码 ZIP，在仓库根目录运行：

```sh
python3 scripts/import_runtime.py /path/to/Pocket-Linux-CLI-0.2.0-rc1-source.zip
```

也支持已按仓库目录结构摆放资源的本地目录（包含 `android/app/src/main/...`），例如 `python3 scripts/import_runtime.py /path/to/app`。导入前逐个校验固定哈希，只复制清单中的五个资源，不提取任意文件、账号数据、私钥或历史日志。不持有原始包的开发者需按 [COMPONENTS.md](COMPONENTS.md) 合法取得对应文件；可以使用 `third_party/prepare_rootfs.py` 处理原始 Ubuntu 归档。无法获得完全匹配的资源时停止完整 APK 构建，不关闭校验。维护者已获得 CLI 内嵌 APK 及 GitHub Releases 发布许可；不自动授权其他开发者独立分发 CLI 或重新许可上游源码。详见 [授权记录](docs/PERMISSIONS.md)。

```sh
python3 scripts/import_runtime.py --check
sh scripts/build-pty.sh
```

PTY 从本仓库 C 源码编译，不从私人 ZIP 导入。以上二进制与资源路径均受 `.gitignore` 保护。

## 3. 准备 Gradle Wrapper

本包保留 wrapper 配置及脚本，去掉来源较旧的预编译 JAR。使用从 [Gradle 官方发布页](https://gradle.org/releases/) 获得并验证过的 Gradle 9.1.0，执行：

```sh
sh scripts/prepare-gradle-wrapper.sh
```

脚本在独立临时工程中生成 JAR，保留本项目原有固定分发哈希。不要把本地生成的 JAR 提交到仓库。

## 4. 测试与构建

```sh
flutter pub get
flutter analyze --no-pub
flutter test --no-pub
python3 scripts/import_runtime.py --check
sh scripts/build-pty.sh
flutter build apk --release --target-platform android-arm64 --no-pub
python3 scripts/verify-apk.py build/app/outputs/flutter-apk/app-release.apk
```

检查资源与 PTY 后再构建；资源缺失的 APK 不能正常启动。完整签名验证工具须在 PATH。Android Gradle release 在没有私有密钥时使用 debug 证书，仅适用于本地测试，不应发布。应用 ID `com.pocketlinux.terminal`；如使用不同证书，不能覆盖原试用包。卸载旧版会删除本地数据，请先考虑备份。

## 5. 本地签名（不要公开）

仅在私有环境中设置 `POCKET_KEYSTORE`、`POCKET_PASSWORD`、`POCKET_ALIAS`（默认 pocket）、可选 `POCKET_KEY_PASSWORD`。使用与旧 RC1 相同的证书才能覆盖升级；构建号需要递增。私钥、密码、真实账号数据不属于仓库。不要将任何签名材料写进命令历史或 CI 日志。

## 6. 离线测试

```sh
bash checks/check-image.sh
python3 checks/offline_pty.py
```

第二项需 ARM64 Linux 或 `qemu-aarch64`，只使用虚构离线账号。`scripts/verify-cli.sh` 用于已获授权的上游副本复建比较；`checks/android-runtime.sh` 仅用于干净的 ARM64 Android 模拟器。历史结果见 [ACCEPTANCE.md](ACCEPTANCE.md)，不代表本次重新验证。

发布 APK 需完成 [发布清单](docs/RELEASE_CHECKLIST.md)；CLI 的 APK 再分发许可已取得，但其他运行组件义务、签名和验收尚需核对。按 [APK 发布指南](docs/APK_RELEASE.md) 准备独立 Release 资产。
