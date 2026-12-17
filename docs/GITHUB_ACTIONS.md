# GitHub Actions 自动编译与手动发布

本仓库采用方案 A：

- 向 `main` 推送代码：自动运行源码检查，并触发 ARM64 APK 构建。
- Pull Request：运行源码检查，不下载私有运行资源、不签名、不发布 APK。
- 手动运行 **Android ARM64 APK**：重新构建 APK；只有勾选 `Publish a GitHub Release` 并填写版本标签，才会创建正式 GitHub Release。
- APK 使用固定 Release Keystore 签名。工作流不会退回到临时 Debug 签名，也不会在资源缺失或校验失败时输出可发布 APK。

## 1. 准备私有运行资源仓库

公开源码仓库不保存 PRoot、Ubuntu、wechat-cli 和 CA 等运行资源。不要把这些文件提交到公开仓库或写入 Git 历史。

1. 在自己的 GitHub 账号下新建一个 **Private** 仓库，例如 `terminal-wechat-private-assets`。
2. 按当前公开仓库 `third_party/runtime-lock.json` 所列的五个路径准备资源文件。必须使用与清单中 SHA-256 和文件大小完全一致的版本。
3. 将五个文件按仓库相对路径放进一个 ZIP。ZIP 内可以直接以 `android/app/src/main/...` 为根，也可以以 `app/android/app/src/main/...` 为根；不要包含登录数据、二维码、配置密钥、聊天记录或签名私钥。
4. 在私有资源仓库创建一个 GitHub Release，例如标签 `runtime-0.2.0-fast.2`，上传 ZIP 资产，例如 `terminal-wechat-runtime.zip`。不要将私有资源仓库设为 Public。

ZIP 仅用于 CI 传输。导入脚本会逐个核对资源大小和 SHA-256，所有文件通过验证后才写入构建目录。

## 2. 配置公开源码仓库的 Actions Variables

打开 `0ljc0/pocket-linux-cli` → **Settings → Secrets and variables → Actions → Variables**，添加：

| Variable | 示例值 |
| --- | --- |
| `RUNTIME_REPOSITORY` | `0ljc0/terminal-wechat-private-assets` |
| `RUNTIME_RELEASE_TAG` | `runtime-0.2.0-fast.2` |
| `RUNTIME_ASSET_NAME` | `terminal-wechat-runtime.zip` |

## 3. 配置 Actions Secrets

在同一页面的 **Secrets** 中添加：

| Secret | 内容 |
| --- | --- |
| `RUNTIME_REPO_TOKEN` | 对私有资源仓库有 Contents: Read 权限的 Fine-grained PAT |
| `ANDROID_KEYSTORE_BASE64` | 稳定发布 Keystore 文件的 Base64 内容 |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore 密码 |
| `ANDROID_KEY_ALIAS` | Keystore 中的 alias |
| `ANDROID_KEY_PASSWORD` | alias 对应的密码 |

Keystore 必须由项目维护者安全保管，并且应与已发布 APK 使用同一签名证书，才能覆盖安装升级。不要把 Keystore、密码或 PAT 放进源码、README、Issue 或聊天截图。若尚无旧版本签名证书，先确认是否需要兼容旧 APK 的覆盖升级；换证书会导致 Android 无法直接覆盖安装。

Base64 示例仅在本地终端执行，不要把输出贴到聊天或提交到仓库：

```bash
base64 -w 0 release-key.jks
```

Windows PowerShell 可使用：

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("release-key.jks"))
```

Fine-grained PAT 只授予私有资源仓库的读取权限。

## 4. 首次运行

1. 先完成以上 Variables 和 Secrets。
2. 打开公开仓库 **Actions → Android ARM64 APK → Run workflow**。
3. 第一次只保持 `Publish a GitHub Release` 未勾选，运行构建。
4. 构建成功后下载 Actions Artifact，检查 APK、SHA256SUMS、构建验证报告，并在目标 Android ARM64 手机上完成安装、覆盖升级和核心功能验收。
5. 确认稳定后，再次手动运行工作流，勾选发布选项并填写递增版本标签，例如 `v0.2.1`。成功后工作流会将 APK 和校验文件上传到 GitHub Release。

每次向 `main` 推送都会尝试完整 APK 构建；因此，私有资源仓库和签名 Secrets 未配置时，构建会明确失败，不会生成一个缺少运行时的伪成品。源码检查工作流仍会独立运行。

## 5. 工具链与安全边界

工作流固定使用 Ubuntu 24.04、JDK 17、Flutter 3.44.4、Gradle 9.1.0、Android SDK 36、Build Tools 36.0.0、NDK 28.2.13676358，并执行 Flutter analyze/test、运行资源 SHA-256 校验、PTY 原生编译、APK 签名/ABI/对齐/内容检查和 SHA-256 输出。

PR 工作流不读取私有运行资源或签名密钥。APK 发布步骤仅在手动运行并明确勾选发布时执行。GitHub Release 是独立发布资产，不会把 APK 或运行资源写进源码 Git 历史。

如果工具链上游发布了不兼容变更，应先在分支上验证并更新固定版本，不要为了让 CI 变绿而跳过校验、关闭测试或改用临时签名。
