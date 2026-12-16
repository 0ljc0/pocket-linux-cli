# 仓库更新包说明

本包是 **0.2.0-fast.1（build 22）文档更新包**，包含更新后的中英文 README、启动性能专项报告和 CHANGELOG。

## 文件
- `README.md`：更新版本号、性能优化摘要和验收边界。
- `README.en.md`：英文同步版本。
- `CHANGELOG.md`：本版本变更记录。
- `docs/FAST_START.md`：完整启动性能优化与回归报告。

## 如何合并到本地仓库

将本包解压到仓库根目录，按相同路径覆盖对应文档，然后执行：

```bash
git status --short
git diff -- README.md README.en.md CHANGELOG.md docs/FAST_START.md
```

确认文档差异后，再运行项目原有检查：

```bash
flutter pub get
flutter analyze --no-pub
flutter test --no-pub
python3 scripts/check_public_tree.py
```

建议提交：

```bash
git add README.md README.en.md CHANGELOG.md docs/FAST_START.md
git commit -m "docs: document fast startup 0.2.0-fast.1"
```

## 重要边界

此压缩包**不包含应用源码补丁、Git bundle、APK、运行时二进制或签名材料**。性能报告提到的 `experimental/fast-start` 分支、3 个提交及 25 个代码文件，当前尚未从原始 Git bundle/补丁归档取得并复核。因此不要仅凭本包将仓库标记为已合入性能优化代码，也不要用文档中的模拟器数据宣称真机启动时间。

在取得代码交付包后，应先核对基线提交 `55692746b6ab2f9cba2048269f7611478464cb45`，再应用分支或补丁，完成测试、审阅差异和真机验收。
