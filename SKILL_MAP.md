# Skill map

说明在 [docs/skills.md](docs/skills.md)。这五行都在总库 [agent-skills](https://github.com/wisdom-km/agent-skills)。技术路线在 [docs/vibe-coding.md](docs/vibe-coding.md)。

| Skill | 状态 | 证据 | 下一步 |
| --- | --- | --- | --- |
| architecture-from-idea | 用过 | 档位写在 ADR 0001。规格是一台手机、按批次入库 | 文档已落到仓库 |
| agent-constraint-docs | 用过 | `AGENTS.md`、`PRD.md`、`ARCHITECTURE.md`、`RULES.md` | 门禁表看实跑结果 |
| vibe-coding-loop | 用过 | 0.2.48 本地精修。2026-12-19 `:core:test --rerun-tasks` 退出码 0，29 组 115 项，0 失败，0 错误，0 跳过。`:app:assembleDebug` 退出码 0。`apk/loaf-ledger.apk` 14,882,056 字节，versionCode 50，versionName 0.2.48，sha256 `a2f7f6c702d9cbdde183dbb63c9f5251072ea1f36fece4b7f1dda914d3065059`。已发布 GitHub Release v0.2.48。2026-12-16 的真机照片仍是 0.2.45 | 0.2.48 的真机点击、大字号、软键盘、锁屏响铃、跨机恢复和火山引擎实呼仍待核实 |
| debug-with-logs | 用过 | 2026-12-15 15:13:15 打开后没有 `name_renamed`，15:14:46 又出现 `pull_notice`（进程重新起来）。`setName` 去改 `batch.name`，品名实际在 `product` 表 | 覆盖安装 0.2.34 后再改一次品名，页面和助手都走这一条。成功看 `name_renamed`，失败看 `name_rename_failed` 的 `cause` |
| architecture-guardrails | 用过一部分 | `ArchitectureTest` 拦依赖方向，并要求每个 `.kt` 不超过 400 行。main 规则集 29479407 要求 PR 和 `core`。密钥扫描和推送保护已开 | 400 行守卫已接上。2026-12-15 在架手测已记。响铃压测和跨机恢复仍待专项核实 |
