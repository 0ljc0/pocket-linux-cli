# 真机验证报告 / Physical-device validation

项目：Pocket Linux CLI · 基线版本 `0.2.0-rc.1+21`  
报告更新：2026-12-15 · 维护者：0ljc0

## 已确认结果

**维护者报告：已在自己的手机上实机验证，软件可用。** 此为维护者直接反馈，不是本次整理环境独立执行的真机测试。本次未收到逐项测试日志、截图、设备系统版本或实际安装包哈希。不能据此宣称所有功能通过或所有 Android 设备兼容。

| 项目 | 当前状态 |
| --- | --- |
| 手机真机总体可用 | 维护者确认 |
| 实际测试设备型号 / Android 版本 | 未提供；历史目标为 iQOO Z9 Turbo，不等于已核实的实测型号 |
| 实际 APK 版本与 SHA-256 | 未提供；本仓库基线为 RC1 |
| 环境与上游组件 | 工程设计为 ARM64 / PRoot / Ubuntu Base 24.04.5 / wechat-cli 0.3.0；实际设备日志待补 |
| T01–T11 逐项测试 | 未提供逐项结果；见 [ACCEPTANCE.md](../ACCEPTANCE.md) |
| 本次文档版重新编译与复测 | 未执行 |

## 后续复测记录

| 项目 | 结果（待记录） |
| --- | --- |
| 完整启动与环境自检 | — |
| 主手机扫码并进入会话 | — |
| 双向文字、中文输入与消息顺序 | — |
| 停止后恢复、冷启动授权复用 | — |
| 断网、后台、锁屏及横竖屏 | — |
| 本机退出、隐私与异常处理 | — |

复测请记录日期、设备、APK 哈希、操作和脱敏结果，不上传账号信息、聊天内容、二维码或凭据。历史构建与离线测试记录保存在 [ACCEPTANCE.md](../ACCEPTANCE.md)。

## English summary

On December 15, 2026, the maintainer reported that the application works on a physical Android phone. The exact device, OS, installed APK digest and per-test outcomes have not been supplied. This update did not independently build or test an APK. The report is not a claim of full feature coverage or broad device compatibility.
