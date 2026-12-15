# ARCHITECTURE

## 设计目标

1. 日期不能在店主确认前写入账本。
2. 业务规则不放在界面里，界面改了规则还在。
3. 火山引擎、SQLite、照片文件都可以换，规则不用改。
4. 拿一个 request_id，能在日志里找到是拍照、网络还是模型返回。

## 部署

一个 Android 进程。没有服务器。数据在这台手机的 SQLite 和 `files/photos`。

## 依赖规则

依赖只能向内。

- `ui` 调用 core 的用例，不打开 SQLite，不调用 OkHttp。
- `composition` 是唯一装配处。它创建 SQLite、日志、照片目录、火山引擎读取器和用例。
- `adapters` 实现端口。
- `core` 不知道 Android、OkHttp 和界面。

机器检查在 `core` 的 `ArchitectureTest`。`:core:test` 会跑它。

## 依据

- 依赖方向：Robert C. Martin，2012-08-13，The Clean Architecture。落到本项目：`ui` 不能 import `android.database`、`okhttp3`、`org.json`。
- 端口要有替身：core 测试用 `MemoryBatchStore`，不连数据库。
- 日志字段按项目技能里的日志清单写进下面这一节。指标和链路这一版未落地。

## 过边界的数据

用例收发普通数据：`StockInInput`、`PrepareResult`、`CommitResult`、`StoredBatch`。错误是 `RejectReason`，不是抛给界面的业务异常。一次入库是 `prepare` 再 `commit`。照片只传路径，不把整张图放进领域对象。

## 目录

```
core/src/main/kotlin/.../core/domain        日期、品名、条码、分组、模型回复解析
core/src/main/kotlin/.../core/application   端口和用例：入库、改个数、再记一批、改品名
core/src/test/kotlin                        规则测试和内存账本
app/src/main/kotlin/.../adapters            SQLite、火山引擎、条码解码、闹铃、日志文件、设置
app/src/main/kotlin/.../assistant           文字助手。只调用已有用例。可改提醒、个数、到期日、品名，或给已有品名再记一天。不能凭空入库
app/src/main/kotlin/.../ui                  Compose 界面
app/src/main/kotlin/.../composition         AppGraph
```

没有 `utils` 和 `helpers`。

## 模块

| 模块 | 可以依赖 | 不可以依赖 |
| --- | --- | --- |
| core | JDK | Android、OkHttp、app |
| adapters | core、Android、OkHttp | ui |
| ui | core、Android 界面 | android.database、OkHttp、org.json |
| composition | 以上具体类 | 业务分支 |

## 禁止

| 编号 | 禁止 | 为什么 | 怎么拦 |
| --- | --- | --- | --- |
| F-01 | core 引用 Android 或 HTTP | 规则要在没有手机时测试 | ArchitectureTest |
| F-02 | ui 写 SQL 或发请求 | 界面一改就把规则缠进去 | ArchitectureTest |
| F-03 | 空的 onUpgrade 删表 | 真实进货数据不能没有迁移就清掉 | review。`SqliteBatchStore` 的升级直接抛错 |
| F-04 | 日志写密钥、整张照片、接口正文 | 密钥和照片会随日志离开手机 | LogLine 去掉密钥字段名；review |
| F-05 | 建 utils / helpers | 没人知道该放哪 | ArchitectureTest |

文件硬上限：一个源文件 400 行。超过就拆。豁免要写 ADR。`LedgerModel.kt` 已经超过，还没拆，也没有豁免。

## 端口

- `BatchStore`：内存实现用于测试，SQLite 实现在手机上。
- `AppLogger`：core 只认这个接口。手机上同时写 Logcat 和文件。
- 读包装：`ArkLabelReader` 在适配器里。core 只解析已经返回的文本 `LabelReply`。换服务商时换这个适配器。条码先用 `BarcodeImage` 在本机解，解不出再问模型。
- 闹铃：`ShopAlarms` 在适配器里。core 的 `ReminderPlan` 只决定哪一批到点、通知写什么。
- 设置：`SettingsStore`。以后若要换存储，仍从这里读地址、模型和密钥。默认钟点也在这里，设置页不再提供修改。

系统日历、云同步、账本文件导入没有适配器代码。`FileBackup` 只提供拷贝和恢复，给以后的导出用，界面还没接。

## 数据

SQLite 文件名 `loaf-ledger.db`。表 `product` 和 `batch` 的语句在 `SqliteBatchStore`。版本是 5。升级只加列，不删行：2 加 `name_photo_path`，3 加 `reminder_at` 和 `reminder_sent`，4 加 `reminder_sound` 和 `reminder_vibrate`，5 加 `barcode` 和 `barcode_photo_path`。高于 5 又没有迁移脚本时会抛错，不会删表。手机上从 1 升到 5 的真实库还没有单独验过。

照片在 `files/photos`。设置在 DataStore `ark_settings`。`android:allowBackup` 是 false，避免系统备份把密钥带走。

## 日志

目的：一次失败带一个 request_id，能看出停在哪一层。

字段按这个顺序写成一行：时间、level、event、request_id、module，然后是其余字段。实现是 `LogLine.format`。

级别：ERROR 是这次操作失败。WARN 是没失败但不正常，例如设置没填、HTTP 400 后重试。INFO 是入库、下架、改个数、设置已保存、识别完成。DEBUG 这一版没有默认事件。

request_id 在拍照后的确认流程开始时生成，识别和入库共用它。首页改个数或下架会新生成一个。

在这些边界记：

| 事件 | 级别 | 何时 |
| --- | --- | --- |
| label_read_skipped | WARN | 设置没填齐 |
| label_read_failed | ERROR | 照片、网络或 HTTP 失败 |
| label_read_retry | WARN | HTTP 400 后改用更短的请求，或去掉深度思考字段 |
| label_read_done | INFO | 解析完模型文本。`shot` 是 name、date 或 barcode。条码只记有没有认到，不记数字 |
| probe_retry | WARN | 连通测试遇到 HTTP 400 后改短请求 |
| probe_done | INFO | 连通测试返回 2xx |
| probe_failed | ERROR | 连通测试失败。只记 HTTP 码 |
| stock_in_rejected | ERROR | 规则拒绝入库 |
| stock_in_saved | INFO | 新开一批 |
| stock_in_merged | INFO | 个数加上去 |
| quantity_set / quantity_rejected | INFO / ERROR | 改个数 |
| batch_removed | INFO | 下架 |
| settings_saved | INFO | 只记三个值是否非空，以及是否关闭深度思考 |
| clock_saved | INFO | 保存提醒钟点，只记小时和分钟 |
| reminder_scheduled | INFO | 排下一次提醒。`at` 是钟点，`exact` 是能否准时，`mode` 是 clock、exact 或 idle |
| reminder_fired | INFO | 到点。只记条数和第几次响，不记品名 |
| pull_notice | INFO | 完全退出后再打开，或正在用时到点，弹出还要下架的批次。从别的应用切回来不记。只记条数，不记品名 |
| reminder_blocked | ERROR | 到点了但通知被系统挡住。`reason` 是 permission、disabled 或 manager |
| reminder_failed | ERROR | 到点处理抛错。只记异常类名 |
| reminder_set | INFO / ERROR | 改或取消某一批的提醒。只记 batch_id |
| name_renamed | INFO | 改品名。只记改了几条，不记新名字和条码 |
| soon_window_saved | INFO | 保存几天内算快要过期。只记天数 |
| same_date_added / same_date_merged / batch_revised | INFO | 再记一批，或改到期日和个数。只记 batch_id 和个数 |
| revise_rejected / revise_missing | ERROR | 再记一批或修改被拒绝 |
| agent_retry | WARN | 助手请求 HTTP 400，或还没拿到状态码就断开后，关掉深度思考再试一次。只记 `drop=thinking`、异常类名和耗时 |
| agent_failed | ERROR | 助手这一问没回来。只记 HTTP 码、异常类名和耗时 |
| agent_done | INFO | 助手回合结束。只记动作条数，以及 `thought` 是 true 还是 false。不记思维链、原话和品名 |

绝不记：apiKey、api_key、authorization、token、password、secret、key、整张照片、请求正文、响应正文、品名、条码数字。字段值里的换行会换成空格。

日志去哪：Logcat 标签 `LoafLedger`，以及 `files/logs/loaf-ledger.log`。超过约 1MB 时改名为 `loaf-ledger.log.1`，只留一份旧文件。谁看：开发和店主导出的那份文件。保留多久：未定标，目前只靠这一次轮转。

指标和链路：未落地。

## 测试

- core：规则、分组、日期、回复解析、日志脱敏、文件拷回、依赖方向。不渲染界面。
- 适配器契约：SQLite 和火山引擎这一版没有自动化契约测试。未核实。
- 界面和真机：未核实。

## CI

| 编号 | 工具 | 内容 | 状态 |
| --- | --- | --- | --- |
| C-01 | GitHub Actions `check` | `:core:test` | PR 1 的 `core` 已通过 |
| C-02 | 分支保护 | main 只经 PR，并要求 `core`。禁止强推和删除 | 规则集 29479407，已生效 |
| C-03 | 密钥推送保护 | GitHub secret scanning 与 push protection | 已开启 |

本地全绿仍然要等 C-01 在该 PR 上通过，才能合进 main。

## 开发命令

见 `AGENTS.md` 命令表。JDK 用 Android Studio 的 JBR。这台电脑是 `D:\Andiord\jbr`。SDK 是 `D:\DevAndroidSdk`，写在本机的 `local.properties`，不提交。

## 质量场景

- 日期：店主在确认前看到可编辑的日期。点入库之前账本不变。准确率待定标。
- 步骤：拍完只进入一个确认页。秒数待定标。
- 排查：失败带编号。日志能分出照片、网络、HTTP 状态。找到的时间待定标。

## 决定

`docs/adr/`。被取代的决定改状态并指向新页，不在旧页后面追加。
