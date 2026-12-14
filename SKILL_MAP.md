# Skill map

| Skill | 状态 | 证据 | 下一步 |
| --- | --- | --- | --- |
| architecture-from-idea | 用过 | 档位写在 ADR 0001。规格是一台手机、按批次入库 | 文档已落到仓库 |
| agent-constraint-docs | 用过 | `AGENTS.md`、`PRD.md`、`ARCHITECTURE.md`、`RULES.md` | 门禁表看实跑结果 |
| vibe-coding-loop | 用过 | 0.2.18 助手可改已有批次的提醒、个数、到期日、品名，并再记一天。`:core:test` 48 项 0 失败 | 账本导出仍未做。真机流程未记成通过 |
| architecture-guardrails | 用过一部分 | `ArchitectureTest` 拦依赖方向。main 规则集 29479407 要求 PR 和 `core`。密钥扫描和推送保护已开 | `LedgerModel.kt` 超过 400 行，还没拆 |
