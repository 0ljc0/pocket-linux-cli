# 第三方许可与归属 / Third-party notices

MIT 仅适用于 Pocket Linux CLI 自有代码与原创文档，不改变任何第三方权利。本公开包不包含下列需另行取得的运行资源，也不包含第三方客户端的源码。依赖的版本和来源见 [COMPONENTS.md](COMPONENTS.md)。

| 组件 | 来源及许可处理 |
| --- | --- |
| Flutter / Dart | [Flutter](https://github.com/flutter/flutter/blob/master/LICENSE)、[Dart](https://github.com/dart-lang/sdk/blob/main/LICENSE)，BSD 类许可；通过官方 SDK 获得，保留原声明。 |
| xterm.dart 4.0.0 | [pub.dev](https://pub.dev/packages/xterm/versions/4.0.0)；按固定包实际 LICENSE 保留；其他 Dart 依赖通过 pubspec.lock 解析并保留声明。 |
| Android Gradle Plugin / Gradle | 官方构建工具；Gradle 项目为 Apache-2.0，按实际分发包许可处理。Wrapper JAR 不随本仓库分发。Flutter 生成模板的原有许可不变。 |
| Ubuntu Base 24.04.5 | [Canonical](https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/)；包含多种软件包许可，不能用单一许可证概括。镜像内版权、对应源码及商标义务需逐项核对。 |
| PRoot / loader | [Termux PRoot](https://github.com/termux/proot/tree/7266fb3)、[构建发布](https://github.com/ahmed-alnassif/proot/releases/tag/v26.08.25-7266fb3)；源码归档含 COPYING，PRoot 采用 GPL 系列许可；二进制再分发前核对对应源码、构建脚本与完整义务。 |
| talloc 2.4.3 | [Samba](https://www.samba.org/ftp/talloc/)；涉及 LGPL/GPL 等许可，以具体源码文件及归档 LICENSE 为准。 |
| wechat-cli 0.3.0 | [固定提交](https://github.com/kevmo314/wechat-cli/tree/9579d94e039702515e4bd5d488b7b4e68d63f906)。2026-12-15 Kevin Wang（kevmo314）邮件同意在 Pocket Linux CLI APK 中再分发 Linux ARM64 二进制并在 GitHub Releases 发布该 APK。保留上游署名；不视为通用开源许可、不重新授权上游源码。详见 [授权记录](docs/PERMISSIONS.md)。公开源码仓库不含该二进制。 |
| Go 与 CLI 依赖 | `third_party/go.mod`、`go.sum` 和 `notices/` 为历史依赖记录和原始许可文本；不能替代 CLI 主项目授权。 |
| CA bundle | [curl CA Extract](https://curl.se/docs/caextract.html)，Mozilla CA 数据；使用时保留实际证书包头声明及许可。 |
| dsh-Go | [参考项目](https://github.com/ccch1mneyyy/dsh-Go)，旧开发记录表明未直接引入其源码。若未来复用，先核对 AGPL-3.0 等实际授权条件。 |
| 腾讯微信 | 独立第三方服务及商标；本项目不含官方客户端安装包，不宣称官方合作或授权。 |

## 分发边界

- 私人源码归档与签名备份仅作本地保存，不作为 Release 资产。历史 APK 不因取得单项授权而自动满足全部组件发布要求。
- 开发者必须自行核实合法取得、使用及再分发的权利。能下载或能构建不代表能再分发。
- CLI 的上述 APK 再分发许可已取得；发布包含运行资源的 APK 前仍应完成全部其他依赖许可、版权声明、对应源码、商标与服务条款检查。CLI 许可不扩展至其他项目、独立二进制分发、源码修改或再许可。
- 0ljc0 已选择 MIT 作为其有权授权的项目自有代码许可证；旧项目及贡献者的原始归属仍须保留。未经确认的第三方复制内容不得以 MIT 重新许可。

## 上游致谢 / Upstream acknowledgment

Kevin Wang ([kevmo314](https://github.com/kevmo314)) and the [wechat-cli contributors](https://github.com/kevmo314/wechat-cli) retain their respective rights. The maintainer received email permission on 2026-12-15 to redistribute the Linux ARM64 executable inside Pocket Linux CLI's APK and publish that APK on GitHub Releases. This permission does not place upstream source code under the MIT License. See [PERMISSIONS.md](docs/PERMISSIONS.md).
