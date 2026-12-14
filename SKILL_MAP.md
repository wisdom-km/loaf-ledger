# Skill map

| Skill | 状态 | 证据 | 下一步 |
| --- | --- | --- | --- |
| architecture-from-idea | 用过 | 档位写在 ADR 0001。规格是一台手机、按批次入库 | 文档已落到仓库 |
| agent-constraint-docs | 用过 | `AGENTS.md`、`PRD.md`、`ARCHITECTURE.md`、`RULES.md` | 门禁表看实跑结果 |
| vibe-coding-loop | 用过 | 0.2.21。问快要过期或某一个品有几个时只答问到的部分。通知在 04:25 有 `reminder_fired`，状态栏免打扰时不响 | 账本导出仍未做。覆盖安装后再问一遍个数 |
| debug-with-logs | 用过 | 2026-12-15 导出日志无 `reminder_fired`。最后一行 03:47:51 `reminder_scheduled`，`at=1797278400000`（+08 04:00），`exact=true`，`request_id=3eaa4bd6-e0fb-482b-80a2-a712d40346cf` | 手机覆盖安装 0.2.20 后把提醒设到两分钟后，再导出日志 |
| architecture-guardrails | 用过一部分 | `ArchitectureTest` 拦依赖方向。main 规则集 29479407 要求 PR 和 `core`。密钥扫描和推送保护已开 | `LedgerModel.kt` 超过 400 行，还没拆 |
