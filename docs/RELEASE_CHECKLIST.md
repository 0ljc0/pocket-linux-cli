# GitHub 发布清单

## 首次公开源码

- [x] 开发者确认个人版权归属、署名 0ljc0、MIT 许可（仅限有权授权的内容）、接受外部贡献。
- [ ] 核实旧项目来源、复制内容及其他权利人的归属；作者声明不替代第三方权利核查。
- [ ] 确认无任何未经授权的复制源码或素材。保留第三方原始声明。
- [ ] 新建空仓库 [`0ljc0/pocket-linux-cli`](https://github.com/0ljc0/pocket-linux-cli)，不要直接公开私人工作目录或已有未审计 Git 历史。
- [ ] 解压本公开源码包，从仓库根目录 `git init -b main`、`git add .`、`python3 scripts/check_public_tree.py --staged`、`git diff --cached --stat`，人工审查全部暂存文件。
- [ ] 运行 Flutter 分析和测试，核对 GitHub Actions 结果。检查 GitHub 仓库 About、Topics、Issue 及私密漏洞报告设置；如需保护提交邮箱，使用 GitHub Settings → Emails 提供的 noreply 地址配置 Git，不公开个人邮箱。
- [ ] 首次提交后添加远程仓库并推送。不要使用 `git add -f` 提交运行资源。

## APK Release（CLI 授权已取得，其余检查尚未完成）

- [x] 取得上游作者邮件许可：本项目 Linux ARM64 CLI 内嵌 APK，并通过 GitHub Releases 发布（2026-12-15；[授权记录](PERMISSIONS.md)）。
- [ ] 核对实际发布二进制与固定版本、授权范围、商标及服务条款。
- [x] 维护者报告手机真机软件可用（[真机报告](TEST_REPORT.md)）；逐项验收另见下项。
- [ ] 完成 Ubuntu、PRoot、talloc、Go、Flutter、CA 等所有实发组件许可及对应源码义务，更新 SPDX/SBOM 与第三方声明。
- [ ] 在干净环境重新构建，运行资源检查、Flutter 分析/测试、JNI 构建和 APK 验证。
 - [ ] 按 [测试报告](TEST_REPORT.md) 完成真机完整启动、扫码、收发、授权恢复、退出与异常测试，记录实际证据。
- [ ] 确认签名及升级路径，私有密钥不外泄；为公开 APK 生成 SHA-256、发行说明及实际兼容性说明。
- [ ] 使用独立 Release 资产发布有权分发的 APK，而非提交到 Git 源码历史。按 [APK 发布指南](APK_RELEASE.md) 准备许可归档、实际产物校验文件及 Release 说明。
