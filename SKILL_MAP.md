# Skill map

| Skill | 状态 | 证据 | 下一步 |
| --- | --- | --- | --- |
| architecture-from-idea | 用过 | 档位写在 ADR 0001。规格是一台手机、按批次入库 | 文档已落到仓库 |
| agent-constraint-docs | 用过 | `AGENTS.md`、`PRD.md`、`ARCHITECTURE.md`、`RULES.md` | 门禁表看实跑结果 |
| vibe-coding-loop | 用过 | 0.2.38。在架悬浮提示、步进器在左、已下架按钮、到期卡片不再串批。2026-12-15 真机简单手测这些项。`:core:test` 见 AGENTS | 多日后台锁屏响铃压测和完整跨机恢复仍待专项核实 |
| debug-with-logs | 用过 | 2026-12-15 15:13:15 打开后没有 `name_renamed`，15:14:46 又出现 `pull_notice`（进程重新起来）。`setName` 去改 `batch.name`，品名实际在 `product` 表 | 覆盖安装 0.2.34 后再改一次品名，页面和助手都走这一条。成功看 `name_renamed`，失败看 `name_rename_failed` 的 `cause` |
| architecture-guardrails | 用过一部分 | `ArchitectureTest` 拦依赖方向，并要求每个 `.kt` 不超过 400 行。main 规则集 29479407 要求 PR 和 `core`。密钥扫描和推送保护已开 | 400 行守卫已接上。2026-12-15 在架手测已记。响铃压测和跨机恢复仍待专项核实 |
