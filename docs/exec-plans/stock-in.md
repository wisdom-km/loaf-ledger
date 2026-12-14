# 执行计划：入库第一条路径

## 现状

新仓库。没有旧代码。

## 计划

| 步骤 | 实际 | 证据 |
| --- | --- | --- |
| core 规则和测试 | 写入 `core/` | `:core:test` |
| 手机上的 SQLite、拍照、确认页、首页 | 写入 `app/` | `:app:assembleDebug` |
| 文档 | README、PRD、ARCHITECTURE、RULES、ADR | 文件在仓库根和 `docs/` |

## 不做

月历、到点通知、账本导出导入、系统日历、收银、云同步。

## 验证

`gradlew.bat :core:test` 和 `gradlew.bat :app:assembleDebug`。真机未跑。
