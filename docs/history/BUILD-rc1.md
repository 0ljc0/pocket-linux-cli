> 历史文档（2026-12-14 私人测试包）：不适用于公开源码包的直接构建或公开分发。当前步骤以根目录 BUILD.md 为准。

# 从源码构建

本工程基于 0.1.0-dev.6 的 Flutter 工程。已验证的主机为 Linux x86_64，使用 Flutter 3.44.4、Dart 3.12.2、Temurin JDK 17.0.21.1、Android SDK 36、Build Tools 36.0.0、NDK 28.2.13676358、CMake 3.22.1、Gradle 9.1.0、Android Gradle Plugin 9.0.1。最低 API 24，目标 API 36，仅包含 arm64-v8a。

## 构建步骤

解压后进入 app 目录。确保 Android SDK 和 NDK 已安装，设置 ANDROID_HOME、JAVA_HOME，将 Flutter、JDK、Android Build Tools 和平台工具加入 PATH。首次编译要能下载 Flutter 及 Gradle 依赖。Ubuntu、CA 包、PRoot、加载器、微信 CLI 和预编译 PTY 均在源码包内，通常无需再下载 Linux 或编译 Go。

```sh
flutter pub get
flutter analyze --no-pub
flutter test --no-pub
sh scripts/build-pty.sh
flutter build apk --release --target-platform android-arm64 --no-pub
python3 scripts/verify-apk.py build/app/outputs/flutter-apk/app-release.apk
```

如在 Windows 下解压后转移到 Linux，请先运行 `chmod +x android/gradlew`。PTY 构建脚本默认使用 Linux x86_64 工具链。上面的 Flutter 命令会自动生成本地 SDK 路径。交付包使用同一 Flutter 工程，通过 Gradle 直接构建，先把 SDK 路径和版本写入本地配置。

```sh
flutter pub get
FLUTTER_ROOT="$(dirname "$(dirname "$(readlink -f "$(command -v flutter)")")")"
cat > android/local.properties <<EOF
sdk.dir=$ANDROID_HOME
flutter.sdk=$FLUTTER_ROOT
flutter.versionName=0.2.0-rc.1
flutter.versionCode=21
flutter.buildMode=release
EOF
(cd android && ./gradlew --no-daemon --max-workers=4 :app:assembleRelease -Ptarget-platform=android-arm64 -Ptarget=lib/main.dart -Ptree-shake-icons=true -Pshrink=true)
python3 scripts/verify-apk.py build/app/outputs/apk/release/app-release.apk
```

本次实际使用本地 Gradle 9.1.0 可执行文件。源码包内 wrapper 固定相同版本和分发包哈希。verify-apk.py 校验 APK 签名、对齐、ABI、资源内容以及包内是否出现密钥或登录文件。构建路径、签名和时间可能导致 APK 重编后的哈希变化。不要使用 Python 的 -O 选项执行断言测试。

## 签名与原版升级

- 原 APK 的应用 ID 为 `com.pocketlinux.pocket_linux`，证书 SHA-256 为 `682e049a7cd0ea816d5e3fba9b64268b18d6c09b9bf4f75ffbd05b94f5f8f4a7`。原工程没有提供匹配的签名私钥。
- 本次交付使用 `com.pocketlinux.terminal`，版本号 21，证书 SHA-256 为 `051b7d039b8de1d50e477d6eae79f573d1529d0489151788004743542b5a6db2`。可与 dev.6 分开安装。新旧应用不跨目录导入登录信息。
- 后续覆盖本试用版需要保留此次签名、保持相同应用 ID，发布前在 pubspec.yaml 提高构建号。若直接用 Gradle 构建，同步更新 local.properties。同步更新诊断页和使用说明中的版本标识。
- 在执行构建命令前设置环境变量 POCKET_KEYSTORE（密钥库的绝对路径）、POCKET_ALIAS（默认 pocket）、POCKET_PASSWORD（密钥库密码）。私钥口令如与库口令不同，另设 POCKET_KEY_PASSWORD。从个人加密存储或受保护的本地文件注入。签名备份与源码分开，切勿提交到仓库。
- 未设置 POCKET_KEYSTORE 时会使用开发机 debug 证书，即使是 release 构建也不能直接覆盖交付包。独立试验可在 Gradle 命令加 `-PpocketApplicationId=com.pocketlinux.localtest`。
- 若持有 dev.6 原密钥，可核对上述旧证书指纹后改用原密钥，在 Gradle 命令添加 `-PpocketApplicationId=com.pocketlinux.pocket_linux`。此路径未做实机覆盖验证。新版 CLI 使用自己的 cli 目录，保留旧图形实验的 ubuntu 目录。

## 核心改动

| 目录和文件 | 本次实现 |
| --- | --- |
| lib/main.dart、pairing.dart | 自动附着运行时、启动进度、二维码、扫码确认、失败重试、明确退出和诊断导出。 |
| lib/chat_terminal.dart | xterm 终端、键盘与多行草稿、工具栏、测量等宽字体、窗口缩放和横向滚动。 |
| lib/device_page.dart、ubuntu_page.dart | 保留原设备与图形界面，通过停止页进入。 |
| android/app/src/main/kotlin 下的 MainActivity.kt、CliRuntime.kt | 应用级单会话、串行启动停止、过期事件过滤、64 条脱敏记录、系统文件导出、屏幕保护。 |
| CliEnvironment.kt、UbuntuImage.java | 安装、哈希和执行文件检查、可回滚的镜像替换、独立用户目录。原图形分支也改用相同的镜像解压器。 |
| CliSession.kt、Pty.kt、cpp/pocket_pty.c | PTY 主从端、进程组、参数数组、输入和输出、窗口尺寸、超时退出及子进程回收。 |

运行时先检查 dpkg 架构和版本。status 只判断本机凭据是否存在。恢复时进行一次限时 read，标准输出直接丢弃，由上游向本机归档。收到明确会话失效提示时进入扫码。TUI 与恢复读取不会并发运行。仅检测到真正的 TUI 备用屏幕序列后才进入聊天界面。重建页面时复用进程，并用最多 384 KiB 内存缓冲回放终端与请求重绘。点击停止时先请求正常退出，超时后只处理本次启动的进程组。

系统放在 files/cli/system，files/cli/home 映射为 /root。登录信息和存档在 /root/.config/pocket-wechat。一次性二维码与待确认的凭据放在 /root/.config/new-login。仅在授权成功并重新核对状态后移动 state.json。失败、取消或下次冷启动时清理临时目录。主界面设置 FLAG_SECURE，并关闭系统自动备份。诊断中只写入允许的运行阶段、版本摘要、返回码及错误类型。

## 独立复测

```sh
bash checks/check-image.sh
python3 checks/offline_pty.py
sh scripts/verify-cli.sh
```

第一项依赖 JDK 17 和 Python 3。第二项在 ARM64 Linux 使用原生执行，在 x86_64 Linux 需要 qemu-aarch64，测试只使用临时虚构账号和离线存档。第三项从指定提交重建并逐字节对比微信 CLI，需要 Git、Go 1.27.5 和网络。

checks/android-runtime.sh 专供开发者的全新 ARM64 Android 模拟器，要求 API 26 或更高。先完成 release 构建，再将 ANDROID_SERIAL 指向测试模拟器。执行 `bash checks/android-runtime.sh`。脚本在模拟器临时目录建立测试环境，调用同一套发布前的 Kotlin、JNI、镜像与 CLI，不会触发账号授权。每次测试使用新目录或全新模拟器，禁止放入真实数据。该测试不能代替实际 APK 安装、应用沙箱与真实账号验收。
