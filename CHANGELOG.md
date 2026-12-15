# Changelog

## Unreleased — public source preparation (2026-12-15)

- 确认开发者 0ljc0、个人版权与 MIT 许可；补充作者、维护者、引用元数据及发布说明，开放外部贡献。
- 整理中文/英文 README、构建、贡献、安全、隐私、第三方声明与发布检查文档。
- 将私人 RC1 中的运行二进制、镜像、CA、预编译库和旧 Gradle Wrapper JAR 从公开包移除；保留原来源记录与固定校验值，新增本地导入脚本。
- 添加 GitHub 源码检查工作流、Issue/PR 模板及 Git 忽略规则。
- 2026-12-15：维护者报告 Android 真机软件可用；详细测试项目仍待记录。
- 2026-12-15：收到 Kevin Wang 对 Linux ARM64 CLI 内嵌 APK 并在 GitHub Releases 发布的邮件许可；更新双语文档、致谢、发布清单及授权范围。
- 不改变核心客户端协议或版本号；本次仅更新发布文档，未重新构建 APK。

## 0.2.0-rc.1+21 — 2026-12-14 (private test candidate)

- 自动环境准备、微信 CLI 配对流程、PTY 终端、中文草稿及输入。
- 单会话管理、状态恢复尝试、明确退出与脱敏诊断。
- ARM64 APK 构建、签名、离线组件测试及 Flutter 测试曾通过；真机账号流程未验证。

## 0.1.0-dev.6 — legacy

- Ubuntu 本地环境、设备检查、图形实验入口；见 [README-dev6.md](README-dev6.md)。
