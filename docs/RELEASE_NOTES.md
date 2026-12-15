# Pocket Linux CLI v0.2.0-rc.1 — 公开源码与发布候选

维护者：[@0ljc0](https://github.com/0ljc0) · 自有源码 MIT · 实验性预发行版

## 主要内容

- 未 Root Android ARM64 本地 Linux 终端，基于 Flutter、PRoot、Ubuntu Base 24.04 LTS，接入 wechat-cli Linux ARM64。
- 自动准备环境、PTY 终端、移动端输入、扫码流程与登录状态复用尝试。
- 中英文 README、源码构建、贡献规范、CI、第三方声明与授权记录。
- 2026-12-15：维护者报告手机实机软件可用；上游作者 Kevin Wang 同意 CLI 内嵌 APK 并在 GitHub Releases 发布的请求。

## 发行范围

本 ZIP 是源码候选包，不含 APK、运行二进制、签名私钥或登录数据。建议创建 `v0.2.0-rc.1` pre-release；源码与 APK 可分开发布。只有完成 [发布清单](RELEASE_CHECKLIST.md) 后才附上实际签名 APK、SHA-256 及第三方许可材料。没有完成的测试不得标记为通过。

## 已知限制

维护者报告总体真机可用，逐项扫码、收发、复用、异常恢复及实际设备信息尚未记录；本次未重新编译 APK。上游许可仅限所申请的 APK 内嵌和 GitHub Releases，其他组件许可及对应源码义务仍须确认。参见 [真机验证](TEST_REPORT.md)、[授权记录](PERMISSIONS.md)、[第三方声明](../THIRD_PARTY_NOTICES.md)。

## Credits / 致谢

Thanks to Kevin Wang ([kevmo314](https://github.com/kevmo314)) and [wechat-cli](https://github.com/kevmo314/wechat-cli) contributors for the upstream client and Kevin's permission for APK redistribution. Pocket Linux CLI is independently maintained by 0ljc0 and is not an official WeChat or Tencent product.

反馈：[Issues](https://github.com/0ljc0/pocket-linux-cli/issues) · [贡献指南](../CONTRIBUTING.md)。
