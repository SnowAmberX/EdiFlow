# CI 发布说明

核验于 2026-12-25，基于 10bc134 的 0.3.1 工作区修改。

- `.github/workflows/release.yml` 在签名前调用 `.github/scripts/Get-ReleaseNotes.ps1`。发布说明源为 `CHANGELOG.md` 中与发版标签完全匹配的唯一二级标题，如 `## v0.3.1`。正文到下一个 ATX 二级标题或文件末尾。缺失、重复、空节会终止发布。
- 本地运行 `pwsh -NoProfile -File ./.github/scripts/Get-ReleaseNotes.Test.ps1`。已验证临近版本、末段、LF 与 CRLF、中文及空行、三级和四级标题、错误输入和正文按字面值保留。此测试不需要签名凭据或 GitHub 连接。
