# APK 发布指南

本项目源码仓库与 GitHub Release 资产分开管理。CLI 授权已取得（[记录](PERMISSIONS.md)），不是其他组件的许可替代。不要将 APK、运行资源或私钥提交到 Git 历史，也不要关闭 `check_public_tree.py`。

## 发布前

1. 按 [BUILD.md](../BUILD.md) 导入固定资源、构建及签名，并运行 [发布清单](RELEASE_CHECKLIST.md)。已有 APK 也必须核实实际组件、证书、校验及适用许可。
2. 核对所有实际打包组件的版权声明及分发义务。准备含实际版本、来源、原许可文本及必要对应源码/构建脚本的合规材料；PRoot、talloc、Ubuntu 软件包等按其具体许可处理。现有 `third_party/notices/` 不是完整 APK 许可归档。保留必要商标及非官方声明。
3. 对最终 APK 执行 `python3 scripts/verify-apk.py /path/to/app-release.apk`（需本地资源及 Android 工具），按 [真机测试报告](TEST_REPORT.md) 记录测试；用原签名证书确认升级路径。仅在实际完成后发布。

## 独立资产准备

在仓库之外创建本地发布目录，仅复制经核实可分发的最终产物。例如（Linux / Git Bash）：

```sh
mkdir -p ../pocket-release-assets
cp /path/to/verified/app-release.apk ../pocket-release-assets/Pocket-Linux-CLI-v0.2.0-rc.1-arm64.apk
cd ../pocket-release-assets
sha256sum Pocket-Linux-CLI-v0.2.0-rc.1-arm64.apk > SHA256SUMS
sha256sum -c SHA256SUMS
```

另行准备实际组件许可材料及必要对应源码的归档或符合许可证要求的提供方式。绝不复制私钥、完整私人源码备份、真实账号数据或私人授权邮件。上传前检查资产内容，而不是仅检查文件名。

## GitHub 操作

在 `0ljc0/pocket-linux-cli` 的 Releases 页面创建 pre-release（建议标签 `v0.2.0-rc.1`，如已使用则按实际发布版本选择新标签），填写 [CHANGELOG](../CHANGELOG.md)，先保存草稿。只有检查全部满足时才添加 APK、SHA256SUMS 和实际所需的许可/对应源码资产并发布。源码归档由 GitHub 自动生成。不要把 Release 资产误提交进源码仓库。

发布后下载公开 APK 校验 SHA-256，确认签名和安装体验；如发现重大错误或许可缺失，及时暂停该资产分发并更正。本文未实际生成 APK 或许可资产，也未执行发布操作。
