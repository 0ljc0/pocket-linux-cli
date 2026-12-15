# 贡献指南 / Contributing

欢迎改进 Android 运行时、终端 UI、测试、构建文档和无障碍体验。请先查看 [现有 Issue](https://github.com/0ljc0/pocket-linux-cli/issues)，再为单一问题创建分支。维护者为 [0ljc0](https://github.com/0ljc0)，欢迎外部贡献；通过 [Pull Requests](https://github.com/0ljc0/pocket-linux-cli/pulls) 审核合并，不要求公开个人邮箱。

1. Fork 仓库，在独立分支修改。不要提交本地运行资源、签名材料、账号数据或 APK。
2. 保留原有版权和许可。只提交你有权贡献的代码；除明确标注的第三方内容外，提交者同意以本项目的 MIT 许可证提供贡献，新增依赖应说明版本、来源和许可。
3. 运行 `flutter pub get`、`flutter analyze --no-pub`、`flutter test --no-pub`，并增加或更新相应测试。
4. 使用 `git add` 暂存后运行 `python3 scripts/check_public_tree.py --staged`。检查差异和测试记录；必要时说明未验证的环境。
5. 提交 PR，描述问题、改动、验证方法、已知限制。真实账号问题只提供脱敏诊断和设备环境。

不接受绕过服务账号验证、收集凭据、关闭安全检查或未授权分发第三方组件的改动。请遵守 [行为准则](CODE_OF_CONDUCT.md)。
