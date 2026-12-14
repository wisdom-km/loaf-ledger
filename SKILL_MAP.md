# Skill map

| Skill | 状态 | 证据 | 下一步 |
| --- | --- | --- | --- |
| architecture-from-idea | 用过 | 档位写在 ADR 0001。规格是一台手机、按批次入库 | 文档已落到仓库 |
| agent-constraint-docs | 用过 | `AGENTS.md`、`PRD.md`、`ARCHITECTURE.md`、`RULES.md` | 门禁表看实跑结果 |
| vibe-coding-loop | 用过 | 0.2.20 本地包 versionCode 22。到点改系统闹钟，进程还在时本进程也发。`:core:test` 48 项 0 失败。真机通知未看过 | 账本导出仍未做。覆盖安装后再看 `reminder_fired` 或 `reminder_blocked` |
| debug-with-logs | 用过 | 2026-12-15 导出日志无 `reminder_fired`。最后一行 03:47:51 `reminder_scheduled`，`at=1797278400000`（+08 04:00），`exact=true`，`request_id=3eaa4bd6-e0fb-482b-80a2-a712d40346cf` | 手机覆盖安装 0.2.20 后把提醒设到两分钟后，再导出日志 |
| architecture-guardrails | 用过一部分 | `ArchitectureTest` 拦依赖方向。main 规则集 29479407 要求 PR 和 `core`。密钥扫描和推送保护已开 | `LedgerModel.kt` 超过 400 行，还没拆 |
