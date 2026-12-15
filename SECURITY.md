# 安全政策 / Security policy

## 支持范围

当前只有实验性源码版本 `0.2.0-rc.1`，没有稳定维护周期或安全修复时限承诺。

## 报告漏洞

维护者：[0ljc0](https://github.com/0ljc0)；个人邮箱不公开。

若发现凭据泄漏、路径穿越、命令注入、进程隔离、依赖篡改等问题，请优先使用 [GitHub 仓库的 Security → Report a vulnerability](https://github.com/0ljc0/pocket-linux-cli/security) 私密报告（维护者需先启用 Private vulnerability reporting）。若尚未启用，请先通过不含漏洞细节的 [Issue](https://github.com/0ljc0/pocket-linux-cli/issues/new/choose) 请求私密联系渠道。

提供影响版本、环境、最小复现、预期与实际行为。不要公开可利用的细节、真实登录文件、二维码、聊天、设备标识、私钥或访问令牌。请用虚构测试数据。维护者不承诺固定回复时间。

## 安全边界

PRoot 不等于虚拟机或安全沙箱；不要运行来源不明的 Linux 程序。仅使用受信资源和固定校验值。APK 签名材料独立保管，不进入仓库或公共 CI。发现私钥或令牌泄漏时立即撤销或轮换（APK 签名密钥按 Android 签名迁移机制处理），并检查 Git 历史，不能只删除当前文件。
