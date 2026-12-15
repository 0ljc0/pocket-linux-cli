> 历史文档：仅记录旧版功能；当前源码仓库的构建方式以 BUILD.md 为准。

# Pocket Linux 0.1.0-dev.6

## 微信真机验收

1. 覆盖安装 dev.6，进入 Ubuntu 页面，点击「打开微信」。如上次安装中断，新版会用本地下载的 DEB 重新安装微信。
2. App 会准备 Ubuntu、启动图形会话并打开内置画面。首次运行会联网安装依赖和 Linux ARM64 微信。返回 Ubuntu 页面可查看运行日志，也可点「显示图形界面」重新进入画面。
3. 分别记录微信窗口是否打开、能否按官方流程登录、能否向测试联系人发送和接收文字。
4. 停止并重启 Ubuntu，重新启动图形界面和微信，再检查测试文件是否保留。
5. 失败时可在图形终端运行 `tail -n 60 ~/.local/state/pocket-linux/wechat.log`，反馈报错时遮盖账号与聊天信息。

这是 Ubuntu ARM64 运行环境预览版。设备检查沿用 Flutter 和 Kotlin 的 MethodChannel。真机基线为 vivo V2352A、Android 16（API 36）、arm64-v8a。

## 构建

在此目录使用 Flutter 3.44.4、JDK 17、Android SDK API 36、NDK 28.2.13676358 和 CMake 3.22.1。

```sh
flutter pub get
flutter analyze
flutter test
flutter build apk --debug --target-platform android-arm64
```

## 真机验收

1. 安装 APK，打开应用并点击「检查设备」→「管理 Ubuntu」。
2. 点击「安装 Ubuntu」，等待安装日志显示成功。APK 内含基础镜像，解压无需联网。
3. 点击「启动 Ubuntu」，确认状态为「运行中」，日志包含 Ubuntu 24.04 和 `arm64`。
4. 点击「写入测试文件」，确认日志显示已写入 `/root/pocket-linux-test.txt`。
5. 点击「停止 Ubuntu」，确认状态为「已停止」。关闭并重开 App，再启动 Ubuntu。
6. 点击「读取测试文件」，确认日志输出 `pocket-linux-ok`。
7. 如果安装或启动失败，保留页面日志并记录发生在哪一步。

Ubuntu 文件位于 Android 应用私有目录。卸载或清除应用数据会删除 Ubuntu 文件。

## 图形测试窗口验收

1. 从 dev.2 直接安装更新，保留原来的 Ubuntu 文件。打开 Ubuntu 并等待「运行中」。
2. 点「启动图形界面」。首次需要从 Ubuntu 软件源联网安装 TigerVNC、xterm、Xauthority 和 X11 字体。安装期间可在页面查看日志。
3. 等页面显示连接密码后，在同一台手机上的 [AVNC](https://f-droid.org/en/packages/com.gaurav.avnc/) 添加服务器，主机填 `127.0.0.1`，端口填 `5901`，连接密码以 Pocket Linux 页面为准。
4. 看到名为 Pocket Linux - Ubuntu 的窗口后，在终端运行 `echo pocket-gui-ok`，确认可输入并看到回显。
5. 切回 Pocket Linux，点「关闭图形界面」，确认客户端断开。重新启动图形界面时使用新密码。

VNC 服务只绑定本机回环地址，并为每次会话生成独立密码。图形测试使用轻量的 xterm，后续验收官方 Linux 微信。

## 第三方组件

- Ubuntu Base 24.04.5 ARM64：[Canonical 镜像及校验清单](https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/)。原始镜像 SHA-256 为 `a91d5a93010193712d346d761372b7c9db6dfcf093893161c64ca107f05914f2`。打包时使用 `third_party/prepare_rootfs.py` 将镜像中的两个硬链接改为普通文件，适配 Android 应用权限。镜像内含各包的版权声明，Ubuntu 软件包源码可从镜像所配置的 Ubuntu 软件仓库取得。
- PRoot：[v26.08.25-7266fb3 构建](https://github.com/ahmed-alnassif/proot/releases/tag/v26.08.25-7266fb3)，来自 [Termux PRoot 源码](https://github.com/termux/proot/tree/7266fb3)。原始 ARM64 ZIP 的 SHA-256 为 `045ced0a516d0ec419e11ff8cafdb641fb490ea49fc747704fedecc88cab1155`。APK 中的两个文件是该 ZIP 中未改动的 `proot` 和 `loader`，使用 Android 原生库命名以便打包。PRoot、talloc 2.4.3 和对应的构建流程归档位于 `third_party/`，许可证见各归档。
