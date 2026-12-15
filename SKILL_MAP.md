# Skill map

| Skill | 状态 | 证据 | 下一步 |
| --- | --- | --- | --- |
| architecture-from-idea | 用过 | 档位写在 ADR 0001。规格是一台手机、按批次入库 | 文档已落到仓库 |
| agent-constraint-docs | 用过 | `AGENTS.md`、`PRD.md`、`ARCHITECTURE.md`、`RULES.md` | 门禁表看实跑结果 |
| vibe-coding-loop | 用过 | 0.2.27。问句交给模型。从别的应用切回来不再弹下架列表。`:core:test` 见 AGENTS | 账本导出仍未做。覆盖安装 0.2.27 后再问一句带日期的话 |
| debug-with-logs | 用过 | 2026-12-15 13:54 `probe_done` `http=200` `duration_ms=789`，`request_id=36e07c24-4372-44c8-879d-6cab04587a13`。同一分钟两问 `agent_failed` `http=0`，`request_id=fafe073b-825b-488d-a0d1-1f1a62e4d489` 与 `df18516a-d612-4e97-9efe-3b002a0a1803` | 覆盖安装 0.2.27 后再问一句。成功看 `agent_done`，失败看 `cause`，不记思维链 |
| architecture-guardrails | 用过一部分 | `ArchitectureTest` 拦依赖方向。main 规则集 29479407 要求 PR 和 `core`。密钥扫描和推送保护已开 | `LedgerModel.kt` 超过 400 行，还没拆 |
