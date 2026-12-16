# 终端版微信 · 启动性能优化与回归报告

2026 年 12 月 16 日　|　0.2.0-fast.1（22）　|　Android ARM64 Release

**结论**　离线实测定位到约 5 秒的终端探测等待。Android ARM64 模拟器经真实 PRoot 启动离线会话列表，每组 6 次，中位数从 6421.5 ms 降到 1408.0 ms。现有登录的常规冷启路径保留一次 `read --json`。**尚无真机端到端结果。冷启动 2–5 秒和后台恢复 1 秒以内均待验收。**

## 1　选择安装包

| 版本 | 安装标识 | 建议 |
| --- | --- | --- |
| 并装版（side） | `com.pocketlinux.terminal.faststart` | 推荐先测。稳定版安装及本地数据保留。实验版独立扫码，无法直接读取原应用历史 |
| 原包升级版（upgrade） | `com.pocketlinux.terminal` | 与原版包名和签名相同，安装会覆盖原应用。保留原有目录布局，尚未在真机完成覆盖升级验收 |

两包均显示“终端版微信 · 实验版”。选择一种安装即可。若希望稳定版继续留在手机上，请选择并装版。微信服务端可能调整同时在线的设备。升级版构建号 22 高于原来的 21，Android 可能阻止直接降级。卸载应用会清除其私有数据，遇到签名冲突时请保留旧版。

## 2　实测结果与边界

### 2.1　启动终端到会话可操作

| 测试和终点 | 每组样本 | 原路径 P50 | 新路径 P50 | 原路径 P95 | 新路径 P95 |
| --- | ---: | ---: | ---: | ---: | ---: |
| Android ARM64 组件，启动 TUI 到含测试消息的会话列表出现、可写 | 6 | 6421.5 | 1408.0 | 7029 | 1669 |
| Linux ARM64 CLI，创建 PTY 子进程到列表和第 100 条测试消息到达 | 15 | 5292.246 | 272.135 | 5349.953 | 324.829 |

单位为毫秒。P50 取中位数，P95 用最近秩，小样本的 P95 等于本组最大值。两种环境分别比较，结果不能相加或外推到手机。

- Android 10（API 29）ARM64 软件模拟器。每轮新启 `app_process`，加载 Release 编译后、R8 优化前的 Kotlin 类，使用实际 JNI、PRoot、Ubuntu 24.04 与原 CLI。测试使用 shell 身份、合成账号与离线消息，并关闭模拟器 JIT 以避免软件模拟时的崩溃。终点要求出现 WeChat、CONVERSATIONS 和指定消息，且输入通道可写。每次均通过 Ctrl+Q 正常退出并核对归档字节。12 轮按 ABBA 顺序交错运行。
- Linux x86-64 通过 QEMU 用户态执行原始 ARM64 CLI，在 80×26 伪终端中使用相同的 100 条合成文本。先预热一对，然后每轮交换新旧先后。每轮均检查真彩色、切屏、会话和退出。此项没有 Android、PRoot、Flutter 或网络。
- 原终端的一次跟踪在 115.9 ms 请求背景色、116.4 ms 查询光标位置，约 5223.2 ms 才进入备用屏幕，5272.7 ms 取得列表。上游依赖 [termenv 0.16.0](https://github.com/muesli/termenv/blob/v0.16.0/termenv_unix.go) 的 OSC 等待上限为 5 秒。Flutter 终端在切屏后才接入，之前的查询无人响应。改用 `TERM=tmux-256color` 和原有真彩色深色参数，避开该探测。无需安装 tmux，未修改 CLI 二进制。新旧离线样本分别验证了两条探测序列的消失与存在。
- 以上是离线 TUI 分段，覆盖终端层首次可写。尚未标定 Flutter 真机首帧、登录服务和不同积压量的同步延迟。

### 2.2　冷启动的环境与登录前检查

Android ARM64 同一测试目录，10 个独立测试进程，原逻辑和优化逻辑各 5 次。原逻辑是只加计时的提交 `abdb92d`。两组都没有可用账号，并故意在网络检查返回 `NET`，用来分离本地开销。该实验未进入聊天。下表为毫秒中位数。

| 阶段 | 原逻辑 | 实验逻辑 | 解读 |
| --- | ---: | ---: | --- |
| 测试环境创建到断网返回 | 14193.599 | 1461.040 | 只覆盖该测试路径，区间分别为 13910.858–14722.704、1371.754–1747.808 |
| 环境准备 | 1159.635 | 1243.817 | 新增更多关键文件校验 |
| 其中 SHA-256 计算 | 334.932 | 375.526 | 保留真实内容校验，统计包括摘要创建、更新及收尾，文件读取时间在外层 |
| Ubuntu 架构命令 | 904.806 | 跳过 | 缓存命中，仍检查 ABI、关键文件和链接 |
| CLI 版本命令 | 5974.264 | 跳过 | 缓存命中且 CLI 内容匹配 |
| 登录本地检查 | 5954.790 | 1.519 | 旧版执行 status，新版先查两个原有路径。联网验权仍交给 read |
| 进程创建调用累计 | 91.679 | 无调用 | 仅计 JNI spawn，子进程初始化和退出包含在各自命令阶段 |
| 断网返回前 PRoot 数 | 3 | 0 | 此测试没有凭据，未触发前置同步和聊天 |

环境准备成本略有增加，主要节省来自消除终端探测等待和三次子进程调用。计时项嵌套、阶段有并行，各列中位数也不来自同一轮，不能逐项相加。对**有效登录、命中验证记录、没有扫码**的正常联网冷启动，代码路径由 dpkg、version、status、read、tui 五次 PRoot 缩为 read、tui 两次。这一数量来自代码路径分析，仍需真机核验。

### 2.3　五种场景

| 场景 | 当前证据 | 仍需真机确认 |
| --- | --- | --- |
| 首次安装 `first` | 直接载入并装 APK 资源，在空测试目录完整展开并自检，至断网检查 37062.200 ms，其中解包 29310.727 ms | 实际安装、首次二维码、主手机授权及聊天 |
| 普通冷启动 `cold` | 命中时 5 轮均保留摘要校验、跳过架构和版本命令。离线 TUI 另测 | 保留登录的点击到可操作、积压消息同步 |
| 后台恢复 `resume` | Flutter 测试验证同一终端和会话仍存在，计时策略验证恢复无需新增进程。未测时长 | Home 后 10 秒、60 秒、5 分钟返回，以及系统回收后的冷启 |
| 版本升级 `upgrade` | 已展开的旧环境缺少新记录，执行两项自检，至断网检查 4317.120 ms。策略测试覆盖构建标识变化 | 真机覆盖安装与旧历史连贯性 |
| 环境修复 `repair` | 改动 CLI 单个字节并保持长度和修改时间，自动修复 3316.958 ms。显式重建 41451.899 ms。均到断网检查，合成状态和归档字节一致 | 真实登录后手动修复、再次联网及消息核对 |

表中首次、旧环境和两类修复的计时来自单次离线场景测试，作为排查参考。上表中的“安装”仅覆盖数据目录初始化。模拟器上的完整安装、Flutter Activity 启动和线上链路没有得到端到端验证。

## 3　同步与完整性判断

**保留一次前置同步。** 固定上游为 [wechat-cli 0.3.0，9579d94](https://github.com/kevmo314/wechat-cli/tree/9579d94e039702515e4bd5d488b7b4e68d63f906)。

1. [profile_selection.go](https://github.com/kevmo314/wechat-cli/blob/9579d94e039702515e4bd5d488b7b4e68d63f906/profile_selection.go#L14) 及 [native_cli.go](https://github.com/kevmo314/wechat-cli/blob/9579d94e039702515e4bd5d488b7b4e68d63f906/native_cli.go#L120) 显示 status 与 read 共用配置选择、状态加载和校验。实验版仅用文件存在性决定是否值得调用 read，保留上游校验。扫码成功后仍先对独立待登录目录执行 status，成功才能接纳新状态。
2. [nativeRead](https://github.com/kevmo314/wechat-cli/blob/9579d94e039702515e4bd5d488b7b4e68d63f906/native_cli.go#L407) 获取读锁、读历史并按 ID 去重，先持久化批次、再提交游标，按 Continue 继续。启动包装层只对已有候选登录最多发起一次 `read --json`，等待其退出再开 TUI。标准输出丢弃，错误按固定类别处理，诊断不存聊天文本。
3. [TUI 初始化](https://github.com/kevmo314/wechat-cli/blob/9579d94e039702515e4bd5d488b7b4e68d63f906/tui.go#L969) 先取本地快照，随后异步调用 [chatService.sync](https://github.com/kevmo314/wechat-cli/blob/9579d94e039702515e4bd5d488b7b4e68d63f906/chat_service.go#L98)。遇错可能[重试或暂停](https://github.com/kevmo314/wechat-cli/blob/9579d94e039702515e4bd5d488b7b4e68d63f906/tui.go#L589)。仅依赖 TUI 不能保证原有自动重新扫码和首轮积压消息处理行为，故保留以上前置同步。TUI 自身的持续同步保持原样。
4. 网络失败、占锁或未明确的同步异常保留原资料。检测到上游明确的授权失效才重新引导登录。服务端撤销授权、多批次去重与双向文字仍需真实账号验收。

**校验记录只复用两项成功的命令结果。** 新记录位于应用私有的 `files/cli/.verified`，与 HOME 分离。包名、构建号、安装更新时间、系统指纹、SDK、ABI、验证策略与固定摘要必须一致。两项命令确认成功后再同步写盘、原子替换，权限 0600。升级、修复、资源变化、验证失败或相关执行异常会重检。

冷启仍逐次读取 PRoot、加载器、CLI、CA 以及 9 个关键 Ubuntu 文件并校验 SHA-256，同时核对 4 个链接和 CLI 的 ELF 架构。首次或重建时校验 Ubuntu 归档。冷启未遍历全部 3413 项。用户的 `/root/.config/pocket-wechat`、`profiles/tablet`、`native/state.json` 和 `native/batches` 结构不变。未引入凭据副本、迁移程序或额外网络上传。

## 4　回归结果

| 检查 | 结果 | 覆盖范围 |
| --- | --- | --- |
| Flutter 静态分析和组件测试 | 无分析问题，10/10 通过 | 自动连接、二维码刷新、丢弃过时事件、终端输入、草稿、确认退出与修复、前后台复用和旧帧拒绝 |
| 运行策略 | 35 项断言通过 | 缓存命中和失效、错误分类、时间累计、恢复计数 |
| Python 测试 | 8/8 通过 | 固定资源导入、诊断筛选、排除旧记录与失败样本 |
| 镜像一致性 | 3413 项通过 | 内容、可执行位、链接目标逐项比对 |
| Linux PTY | 通过 | 真彩色、缩放、中文多行粘贴、避免误发送、正常退出、注销保留合成归档 |
| Android ARM64 组件 | 通过 | 缺失与损坏的凭据、两种既有状态路径、临时授权保存、离线会话、退出登录、归档不变、镜像重建与篡改识别 |
| 两个 Release APK | 通过 | v2 签名、签名指纹、非调试标志、16 KiB ZIP 对齐检查、ARM64、资源字节和 APK 完整性 |
| Git 交付 | 通过 | 新目录独立克隆、fsck、分支提交核对、134 个受控文件检查，未将签名材料或运行二进制放入分支 |
| 真机和在线回归 | 待测 | 扫码、会话持久化、线上授权失效、收发、断网重连、多批次完整性、覆盖升级、冷启与恢复时间 |

测试使用虚构资料，未登录真实账号、读取用户消息或发送消息。测试工具单独打包预混淆类时，D8 提示 Kotlin 元数据版本高于其解析上限。测试进程执行通过，正式 APK 使用 Gradle Release 任务构建，未打包这些测试类。测试中主动调用两次 read 是分别验证空状态和损坏状态的独立负例，不代表一次生产启动。

## 5　如何在手机上验收

1. 安装并装版，扫码登录并打开测试会话。用真实按键确认列表可滚动，中文输入和双向消息均正常。旧版数据留在原应用。
2. 右上角“更多操作” → “查看诊断” → “复制诊断”或导出。每轮结束立即保存一份文本。只保留本进程最近五条，强制停止会清空当前统计。
3. 冷启动每轮保留应用数据，强行停止实验版，再点击图标。后台恢复每轮保留未发送的草稿，按 Home 后再点图标。每组建议 20 轮，固定设备、网络和待同步消息量。网络错误、重扫、系统回收另分组并报告数量。
4. 用外部录像核对真实点击至可操作帧。应用内 `to_chat_frame` 是近似值，冷启起点为 Android 的进程启动请求或进程启动时刻，恢复从 Activity 重启或重建开始。首次确认需要可见的会话列表标记、至少 64×18 的终端、Flutter 帧已提交且原生输入通道可写。闪屏出现和备用屏幕切换不会单独判定为完成。
5. 普通缓存命中的成功样本检查 `scene=cold result=frame proot=2 read=1 hit=1 qr=0`。恢复样本检查 `scene=resume result=frame proot=0 read=0`。各条件在同一行中分布。用分支包附带的 `startup_stats.py` 汇总每个文件的最新一条记录，分别查看 P50、P95 和未计入的分组。
6. 在测试账号上依次核对主手机撤销授权、断网恢复、编号消息多批次到达、重启后去重、手动修复、注销再登录。升级验收采用可替换旧版的单独设备或测试环境。加入扫码时间的首次启动应单列。

**诊断读法**　`environment` 含文件检查，`sha256` 仅统计摘要计算。`proot.spawn` 是所有 JNI 创建调用累计，`first_byte.*` 到首段输出。`login.local` 统计本地查找，`login.qr_wait` 含人工等待，`login.confirm` 统计扫码后校验。现有账号的上游验证、联网与同步合并在 `sync.read`，当前不拆分服务器认证与首批消息耗时。`tui.tty` 到备用屏幕，`tui.frame` 到聊天帧，`to_chat_frame` 从本轮起点计时。APP 在 Activity 创建时提前启动唯一工作线程，同一会话返回前台时只请求新的帧确认，不重跑环境准备或前置同步。

## 6　修改文件清单与分支

[原仓库](https://github.com/0ljc0/pocket-linux-cli) 的本地 `main` 和获取时的 `origin/main` 均为 `55692746b6ab2f9cba2048269f7611478464cb45`。修改仅位于本地 `experimental/fast-start`。远程创建分支请求返回 HTTP 403，未向 GitHub 推送或发布。随附 Git bundle、3 个提交的补丁和原始分组计时数据。bundle 已在新目录独立克隆并核对提交。

| 提交 | 用途 |
| --- | --- |
| `abdb92d` | 先为原逻辑增加计时，用作对照 |
| `34635e6` | 启动逻辑、完整性检查、版本标识和两个 Release 构建所用的应用代码 |
| `8190d4d` | 补齐测试、诊断统计和文档。与 APK 构建时的生产代码一致 |

相对基线共 25 个文件，新增 1170 行，删除 81 行。以下路径相对于仓库根目录。

| 操作 | 文件 | 主要修改 |
| --- | --- | --- |
| 修改 | `README.en.md` | 英文入口与基线状态 |
| 修改 | `README.md` | 中文实验分支入口，区分新旧验收 |
| 修改 | `android/.gitignore` | 忽略 Kotlin 本机构建目录 |
| 修改 | `android/app/src/main/AndroidManifest.xml` | 实验版名称标识，保留原权限 |
| 新增 | `android/app/src/main/kotlin/com/pocketlinux/pocket_linux/BootPolicy.kt` | 场景判定、缓存复用与同步错误分类 |
| 修改 | `android/app/src/main/kotlin/com/pocketlinux/pocket_linux/CliEnvironment.kt` | 摘要、文件与链接检查，验证记录，终端能力和本地资料查找 |
| 修改 | `android/app/src/main/kotlin/com/pocketlinux/pocket_linux/CliRuntime.kt` | 提前准备、单会话复用、诊断、失效与帧确认 |
| 修改 | `android/app/src/main/kotlin/com/pocketlinux/pocket_linux/CliSession.kt` | 进程与同步计时、控制探测次数、登录和 TUI 流程 |
| 修改 | `android/app/src/main/kotlin/com/pocketlinux/pocket_linux/MainActivity.kt` | 启动与回前台入口，成帧上报与诊断输出 |
| 新增 | `android/app/src/main/kotlin/com/pocketlinux/pocket_linux/StartupTrace.kt` | 单调时钟、分段累积、场景及次数 |
| 新增 | `checks/ImageRegression.java` | 用 APK 资源验证首次、单字节损坏和修复 |
| 新增 | `checks/OfflineRegression.java` | 合成会话、离线 PRoot TUI 与退出回归 |
| 新增 | `checks/PolicyTest.java` | 缓存、错误分支和时钟断言 |
| 修改 | `checks/RuntimeProbe.java` | 预热与重复测量、旧环境和离线检查 |
| 修改 | `checks/android-runtime.sh` | 编译与运行隔离的 Android 组件测试 |
| 新增 | `checks/bench_cli.py` | 两种终端模式交替基准与异常状态检查 |
| 新增 | `checks/boot-policy.sh` | 运行 Release 字节码策略测试 |
| 修改 | `checks/offline_pty.py` | 真彩色、终端查询、输入与退出验证 |
| 新增 | `checks/startup_stats.py` | 本地统计有效真机样本，单列排除项 |
| 新增 | `checks/test_startup_stats.py` | 诊断选择、过期、失败和扫码样本测试 |
| 新增 | `docs/FAST_START.md` | 构建、诊断字段和手机验收流程 |
| 修改 | `lib/main.dart` | 前台会话帧确认、恢复与旧事件保护 |
| 修改 | `lib/pairing.dart` | 准确显示校验与同步阶段 |
| 修改 | `pubspec.yaml` | 更新应用版本和构建号 |
| 修改 | `test/cli_test.dart` | 恢复、旧帧与修复确认测试 |

## 7　构建和文件核验

Android ARM64，minSdk 24，targetSdk 36，Flutter 3.44.4，Dart 3.12.2，JDK 17，Android SDK 36，NDK 28.2.13676358，Gradle 9.1.0。两包均执行 assembleRelease 并以原版签名证书通过 apksigner 验证。与旧包对比，Ubuntu 归档、微信 CLI、CA、桌面脚本、PRoot、加载器和 PTY 共 7 项字节一致。APK 中未发现测试账号文件、私钥库或密码文件。

签名证书 SHA-256 为 `051b7d039b8de1d50e477d6eae79f573d1529d0489151788004743542b5a6db2`。

| 文件 | 字节 | SHA-256 |
| --- | ---: | --- |
| 原版 RC1（保留，仅列校验值） | 41986501 | `2a65593042280b8ee69cf919f6328831291d9b8d4f39ef49c63c9fae08c7cb61` |
| Terminal-WeChat-0.2.0-fast.1-side-arm64.apk | 41997205 | `3449eae7f334430a836230a61b235a29a9f56896ab9a5c55b95f45c85a3a565d` |
| Terminal-WeChat-0.2.0-fast.1-upgrade-arm64.apk | 41997201 | `7b30bbca432c33927b33009a209eaa7e6b03fb0caee1c8f9356de94d3b9cb9d7` |
| Terminal-WeChat-fast-start-branch.zip | 216161 | `76f6cf73558df20f9da4f4f8dc0ee42bb5fb60eb555b30df7ab7f915614d6340` |

附带的分支包中，README.md 介绍导入方法，FAST_START.md 提供诊断字段和复测步骤，evidence 目录保存逐轮 CSV、自动化检查摘要与两个 APK 的校验结果。应用运行资源仍按原仓库的独立导入规则管理。构建签名材料没有随分支交付。

[构建、真机计时及验收步骤](FAST_START_GUIDE.md)
