# 终端版微信 · 启动性能实验

分支 `experimental/fast-start` 基于 `5569274`。提交 `abdb92d` 只加入计时与成帧确认，`34635e6` 包含实际优化。实验版为 0.2.0-fast.1，构建号 22。当前证据覆盖离线组件。普通冷启动 2–5 秒、后台恢复 1 秒以内是待验证的真机目标。

## 安装选择

- 推荐并装版 `com.pocketlinux.terminal.faststart`。应用数据独立，需要主手机重新扫码。微信服务端可能调整其他设备的登录状态。
- 升级版 `com.pocketlinux.terminal` 沿用旧包名，与相同证书的旧包共用原数据目录。安装后会替换旧版，直接降回构建号 21 可能受限。请勿卸载仍有本地记录的旧包来解决签名冲突。
- 两个版本都显示“终端版微信 · 实验版”。一次选择其中一种即可。登录凭据和批次日志仍由上游在原目录维护。升级既不导入并装版资料，也不复制主手机的历史。

## 在手机上读数

进入聊天界面后，用右上角菜单的“查看诊断”，再选“复制诊断”或导出。顶部是本进程最新记录，最多保留五条，进程退出会清空统计。计时基于单调时钟，以毫秒显示。诊断不输出终端内容、账号密钥、消息正文或二维码。

| 场景 | 观察点 |
| --- | --- |
| `first` | 空环境解包，验证架构与版本。另记 `to_qr` 与 `login.qr_wait`，人工等待单列 |
| `cold` | 保留数据的进程重启。普通的有效登录且缓存命中路径预期为 `hit=1 proot=2 read=1 qr=0` |
| `resume` | 原进程仍在，已可写的会话返回前台。预期 `proot=0 read=0`，保留同一终端与草稿 |
| `upgrade` | 原系统目录存在但没有新版验证记录，或安装标识改变。重新自检后可复用 |
| `repair` | 手动恢复系统，或正常冷启时发现关键资源需替换。修复后重检，保留原 HOME |

只有 `result=frame` 且存在 `to_chat_frame` 才是可用界面样本。首次进程使用 Android 进程启动请求时刻（API 33+，可用时），其余回退到进程启动。恢复从 Activity 重启入口或重建开始。Flutter 在前台会话可见、终端达到 64×18、首次识别到 WeChat 和 CONVERSATIONS 后，等待帧回调并由原生层复核会话编号和输入通道。只看到启动页或 ANSI 切屏符仍算未完成。此量值不能覆盖手指按下到系统发起请求的全部延迟。精确点击时长需用外部录像核对。

| 指标 | 解释 |
| --- | --- |
| `environment` | 系统准备，含文件校验、可能的解包与修复 |
| `sha256`、`ubuntu.files`、`cli.file`、`unpack` | 摘要计算、Ubuntu 关键文件检查、CLI 准备、镜像展开 |
| `ubuntu.arch`、`cli.version` | 架构和版本命令耗时。命中验证记录时省略 |
| `proot.spawn`、`first_byte.*` | JNI 创建子进程的总用时，以及各模式从调用到首段可读输出。同步的标准输出丢弃，成功时可能无首字节 |
| `login.local`、`sync.read` | 本地查找原有状态文件。已有登录的校验、联网、批次同步与落盘在同一个上游 read 内，无法逐项拆分 |
| `login.qr_wait`、`login.confirm` | 申请码至扫码授权结束，包括用户等待，以及扫码后的 status 检查 |
| `tui.tty`、`tui.frame`、`to_chat_frame` | TUI 进程至切屏、进入启动 TUI 阶段至首个可操作帧、整个启动直到该帧。后台恢复只需要最后一项 |

子项有嵌套，Flutter 与原生启动存在并行，避免把各项相加。异常、登录过期、扫码、手动重新启动和系统杀进程后的初始化应分组记录。

## 真机验收方法

1. 先用并装版完成扫码，在测试会话中核对上行、下行各一条。使用新消息核对收发，校准首屏后键盘确实可操作。
2. 冷启每轮在系统设置里强行停止实验版，保留数据，然后点图标。用外部相机记录从点按到会话可操作的时间，导出当前诊断。保持相同设备、网络及相近的消息积压，至少 10 轮，推荐 20 轮。若启动时需要重扫，记录原因并另计。勿清除应用存储。
3. 恢复每轮在聊天中保留未发送草稿，按 Home，等待 10 秒再点图标。另测后台 60 秒、5 分钟。确认草稿与会话连续，尝试输入后撤回文字。进程被系统回收的样本单列为冷启动。
4. 在测试账号上验证主手机撤销授权、断网及恢复、长时间离线后多批次消息的顺序与去重。比较两端编号消息，检查重新启动后有无遗漏或重复。手动修复后再次核对历史。最后验证退出登录及重新扫码。
5. 覆盖升级只在准备好测试数据、可接受替换旧版的设备上进行，先记录旧版消息尾部和登录状态，验证首次显示 `upgrade`，随后命中 `cold`。禁止将并装测试当作升级测试。

如需统计，每轮单独导出一次到同一目录的不同 UTF-8 文本文件。一次分析同一设备、版本和网络的同一批次。下方命令仅在本地读取每份最新记录，按场景输出中位数和最近秩 P95，并列出未计入的样本数。多次导出同一轮会重复计数。不要在退出进程前遗漏导出。

```sh
python3 checks/startup_stats.py /path/to/diagnostics
```

## 构建及离线复查

先按 [BUILD.md](../BUILD.md) 准备固定运行资源、JDK 17、Flutter 3.44.4、Android SDK 36、NDK 28.2、Gradle 9.1.0 和本地签名。签名材料不入库。下方为并装构建；改为原包名仅适用于覆盖验证。执行前检查已配置私有签名，未配置时项目默认使用调试证书。

```sh
flutter pub get
flutter analyze --no-pub
flutter test --no-pub
python3 -m unittest discover -s checks -p 'test_*.py'
python3 scripts/import_runtime.py --check
sh scripts/build-pty.sh
(cd android && ./gradlew :app:assembleRelease -Ptarget-platform=android-arm64 -Ptarget=lib/main.dart -Ptree-shake-icons=true -Pshrink=true -PpocketApplicationId=com.pocketlinux.terminal.faststart)
python3 scripts/verify-apk.py build/app/outputs/apk/release/app-release.apk
bash checks/boot-policy.sh
bash checks/check-image.sh
python3 checks/offline_pty.py
python3 checks/bench_cli.py
```

最后两项需 Linux ARM64 或 `qemu-aarch64`。基准使用 Python 3.12+、离线虚构账号与 100 条合成消息，交替比对终端环境，单独预热一轮。终点是底层终端会话列表和指定消息到达，未计 Android 或真实网络。

可选 Android 组件测试只使用全新的 ARM64 模拟器，建议使用 API 29。要求普通 shell 用户、有独立空目录、可运行 `app_process`、`d8` 和测试用的 AssetManager 入口。下方命令会向模拟器的专用目录传入本地运行资源及已验证的 APK，执行预混淆 Release 类、JNI 和 PRoot。初始化状态由模拟器测试程序提供，完整 Activity、Flutter 引擎和真实服务端均未参与。每次重跑请换用空的临时模拟器。

```sh
ANDROID_SERIAL=emulator-5554 CHECK_APK="$PWD/build/app/outputs/apk/release/app-release.apk" bash checks/android-runtime.sh
```

## 同步和文件完整性

验证记录只缓存上次成功的架构与版本检查。包名、构建号、安装更新时间、系统指纹、SDK、ABI、固定摘要和策略版本须一致。每次进程启动仍计算关键文件的实际 SHA-256，校验链接目标和 ELF 头。证据失效时重新检查，不写入上游账号目录。

已有登录只在前台启动前执行一次 `read --json`，消息标准输出丢弃，先完成授权验证与同步再启动 TUI。TUI 后续异步同步保留。明确授权无效才引导扫码，读锁冲突、网络失败和未分类的拒绝均保留现有凭据。后台会话仍活跃时不重新发起读命令。上游版本变化时，必须复查状态文件选择、同步游标提交顺序、终端能力和首帧标记。
