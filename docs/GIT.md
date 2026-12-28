# Git 与安全规范

涉及 `git commit`、`git push`、分支操作或提交前检查时参考本文档。

## 分支与提交纪律

- 主分支统一使用 **`main`**，不再保留 `master` / `study`。
- **未经用户明确确认，不得主动执行 `git commit` / `git push`**。
- 提交信息沿用 `<emoji> (<scope>): <中文简述>`，常见前缀：
  - `✨ (torrent):` / `✨ (player):` / `✨ (tracker):` 新特性
  - `🐛 (player):` / `🐛 (ci):` / `🐛 (storage):` 问题修复
  - `🔧 (libtorrent):` / `🔧 (ios):` 补丁、工具链或配置调整
  - `♻️ (ci):` / `♻️ (ui):` 重构
  - `⚡ (ci):` / `⚡ (player):` 性能优化
  - `🔐 (platform):` 权限与安全相关
  - `📝 (release):` 版本、README 与 CHANGELOG
- 用户要求拆分提交时，按功能模块拆成多个自包含提交，并通过 `GIT_AUTHOR_DATE` / `GIT_COMMITTER_DATE` 错开时间戳。

## 推送排障（Windows）

- 如遇 GitHub TLS 握手抖动（OpenSSL 报错），可临时加 `-c http.sslBackend=schannel` 重试推送，无需修改全局 git 配置。

## 安全红线与协议

- 严禁提交以下文件或任何凭据：
  - `signing.properties`
  - `*.keystore`、`*.jks`
  - `local.properties`
- 提交前用 `git status --short` 确认工作区没有意外产物或临时文件。
- 本项目协议为 **`MITNC-1.1`**（`LICENSE`，非 OSI 开源），对外说明、README 或分发时保持协议标识一致。
