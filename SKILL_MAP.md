# Skill map

| Skill | 状态 | 证据 | 下一步 |
| --- | --- | --- | --- |
| architecture-from-idea | 用过 | 档位写在 ADR 0001。规格是一台手机、按批次入库 | 文档已落到仓库 |
| agent-constraint-docs | 用过 | `AGENTS.md`、`PRD.md`、`ARCHITECTURE.md`、`RULES.md` | 门禁表看实跑结果 |
| vibe-coding-loop | 用过 | 0.2.26。问句交给模型思考后回答。等待显示「正在思考中」。`:core:test` 见 AGENTS | 账本导出仍未做。覆盖安装 0.2.26 后再问一句带日期的话 |
| debug-with-logs | 用过 | 2026-12-15 13:05 `pull_notice` `count=1`，`request_id=f372765f-c017-468f-a1f3-10f04d1c5bc6`。同一天稍晚的提醒没进弹窗。`agent_done` `request_id=4ab8ea1f-6872-46e8-bbb8-4e6c15034963` `actions=0` | 覆盖安装 0.2.26 后导出日志，看 `agent_done` 的 `thought`。不记思维链正文 |
| architecture-guardrails | 用过一部分 | `ArchitectureTest` 拦依赖方向。main 规则集 29479407 要求 PR 和 `core`。密钥扫描和推送保护已开 | `LedgerModel.kt` 超过 400 行，还没拆 |
