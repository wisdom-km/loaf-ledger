# ARCHITECTURE

## 设计目标

1. 日期不能在店主确认前写入账本。
2. 业务规则不放在界面里，界面改了规则还在。
3. 火山引擎、SQLite、照片文件都可以换，规则不用改。
4. 拿一个 request_id，能在日志里找到是拍照、网络还是模型返回。

## 部署

一个 Android 进程。没有服务器。数据在这台手机的 SQLite、`files/photos`、`files/chats/sessions.json`、`files/pull-reasons.json` 和 `files/product-kinds.json`。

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

文件硬上限：一个源文件 400 行。超过就拆。豁免要写 ADR。`ArchitectureTest` 数仓库里每个 `.kt` 的物理行数，超过 400 即失败。这一版已经拆开，没有豁免。

## 端口

- `BatchStore`：内存实现用于测试，SQLite 实现在手机上。
- `AppLogger`：core 只认这个接口。手机上同时写 Logcat 和文件。
- 读包装：`ArkLabelReader` 在适配器里。core 只解析已经返回的文本 `LabelReply`。换服务商时换这个适配器。条码先用 `BarcodeImage` 在本机解，解不出再问模型。
- 闹铃：`ShopAlarms` 在适配器里。core 的 `ReminderPlan` 只决定哪一批到点、通知写什么。
- 设置：`SettingsStore`。以后若要换存储，仍从这里读地址、模型和密钥。默认钟点也在这里。
- 在架大类：`ShelfKinds` 固定七类。`kind(name, overrides)` 先看 `ProductKindFile` 的手动覆盖，值必须在七类里才采用。然后剥除括号内口味后缀再匹配关键词；这一步仍是「其他」时，用原名再匹配一次。`autoKind` 只走关键词，不看覆盖。同样长的词靠前的大类优先，更长的词优先，所以面包酸奶仍是烘焙，花生油仍是粮油。品牌前缀按细类词截断。界面只展示和筛选。

系统日历和云同步没有适配器代码。账本备份由 `LedgerFiles` 接上设置页。`FileBackup` 仍只做文件拷贝和原子换上。界面只拿到 `LedgerPreview`（能不能读、在架批次数、总批次数），不打开数据库。是不是压缩包只看前 4 字节（`BackupFormat`），不看文件名。坏包返回读不出，不抛到界面。导出是 `.loaf`，内容仍是 zip：`loaf-ledger.db`、仍被批次引用的照片，以及已有的 `pull-reasons.json` 和 `product-kinds.json`。不含 `files/thumbs/`、`sessions.json` 和 DataStore 密钥。单张超过 512 KB 的照片只在包内按长边 1600、JPEG 82 流式重压，本机原图不动。压缩级别是 `Deflater.BEST_SPEED`。恢复时用 `applySidecarJson` 把这两个旁路 JSON 一并写回；zip 里没有的那一项不删本机文件。自动快照在 `files/backups/auto-YYYYMMDD-HHmmss.db`，每天最多一份，留下最近 5 天。恢复前先写成 `before-restore-*.db`，这类安全副本也只留最近 5 份。店主可以任选一份快照，先看在架数再换上。换上的全过程在 `SqliteBatchStore.withExclusiveLock` 里：关连接、删 wal/shm、原子覆盖、拷照片、把三条照片路径重写到本机 `files/photos/`（`PhotoPathRebase`）、再 checkpoint。失败则换回恢复前那份。zip 里有的照片会覆盖同名文件，zip 里没有的照片不删。导出分享的在架数和总数直接问账本，不再把刚打好的包解压一遍。

## 数据

SQLite 文件名 `loaf-ledger.db`。表 `product` 和 `batch` 的语句在 `SqliteSchema`。版本保持 5，不升到 6，这样覆盖装回旧包时不会出现从 6 降到 5 的崩溃。升级只加列，不删行：2 加 `name_photo_path`，3 加 `reminder_at` 和 `reminder_sent`，4 加 `reminder_sound` 和 `reminder_vibrate`，5 加 `barcode` 和 `barcode_photo_path`。高于 5 又没有迁移脚本时会抛错，不会删表。`onConfigure` 打开 WAL。`onOpen` 用 `CREATE INDEX IF NOT EXISTS` 补四条索引：`idx_batch_product_id`、`idx_batch_status_expiry`、`idx_batch_barcode`、`idx_batch_reminder`。合并改名在同一个事务里改完，再执行 `DELETE FROM product WHERE id NOT IN (SELECT DISTINCT product_id FROM batch)`。不在别的地方删商品行。手机上从 1 升到 5 的真实库，以及覆盖回退旧包，都还没有单独验过。

照片在 `files/photos`。入库落盘 1600px 主图后，同名再写一张长边不超过 256px 的 `files/thumbs/<uuid>.jpg`。列表优先读小图，没有小图就读主图。不删除历史原图。正面拍完后品名在后台认，界面先去拍日期，两路都回来再进核对页。设置在 DataStore `ark_settings`。二级页返回按钮也在这份 DataStore，键 `show_secondary_back`，缺省是开。下架原因在 `files/pull-reasons.json`，值是 `expired` 或 `sold` 再加一个时间。手动分类在 `files/product-kinds.json`，键是归一化品名。两份都不进 SQLite，数据库保持第 5 版。两份都随 `.loaf` 导出和恢复。写入都先落到同目录的 `.tmp`，再原子换上；读失败时把原文件隔离成 `.bad`。改名时同步迁移 `product-kinds.json` 里的键。小期对话在 `files/chats/sessions.json`，不进 `loaf-ledger.db`，不进 `.loaf`，也不删 `files/photos/`。写入先落到 `sessions.json.tmp`，再换上正式文件。读失败时把原文件留到旁边，避免用空列表覆盖。读写失败记 `chat_store_failed`。`android:allowBackup` 是 false，避免系统备份把密钥带走。整点提醒先用放宽两秒的字符串查出候选，再由 `ReminderWindow.partition` 用 `Instant` 分成已到和下一响。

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
| batch_restored | INFO | 把已下架的一批放回架上。只记 `batch_id` |
| removed_cleared | INFO | 清空已下架记录。只记 `count`，不删照片，不动在架批次 |
| batch_restore_failed | ERROR | 放回失败。只记 `batch_id` |
| settings_saved | INFO | 只记三个值是否非空、拍照是否关闭深度思考，以及助手思考档位 |
| chat_palette_saved | INFO | 保存对话气泡配色。只记 `user` 和 `reply` 预设名 |
| clock_saved | INFO | 保存提醒钟点，只记小时和分钟 |
| reminder_scheduled | INFO | 排下一次提醒。`at` 是钟点，`exact` 是能否准时，`mode` 是 clock、exact 或 idle。稍后重响多一个 `wave`。5 秒测试闹钟多一个 `test=true` |
| reminder_fired | INFO | 到点。只记条数和第几次响，不记品名 |
| alarm_ring_started | INFO | 闹钟服务开始循环响。只记 `count`、`wave`、`test`、`vibrate` |
| alarm_stopped | INFO | 闹钟停了。`reason` 是 known、back 或 timeout |
| alarm_snoozed | INFO | 店主或 60 秒到点后排了下一波。`wave` 是即将响的那一次，`minutes` 是间隔 |
| alarm_service_fallback | ERROR | 前台服务没拉起来。`reason` 是异常类名。同时发一条带全屏 Intent 的通知 |
| pull_notice | INFO | 完全退出后再打开，或正在用时到点，弹出还要下架的批次。从别的应用切回来不记。只记条数，不记品名 |
| reminder_blocked | ERROR | 到点了但通知被系统挡住。`reason` 是 permission、disabled 或 manager |
| reminder_failed | ERROR | 到点处理抛错。只记异常类名 |
| reminder_set | INFO / ERROR | 改或取消某一批的提醒。只记 batch_id |
| name_renamed | INFO | 改品名。只记改了几条，不记新名字和条码 |
| name_rename_failed | ERROR | 改品名页面或助手改名抛错。只记异常类名 |
| photo_replaced | INFO / ERROR | 换正面、日期或条码照片。只记 batch_id 和 slot。正面换到同一商品的每一批 |
| soon_window_saved | INFO | 保存几天内算快要过期。只记天数 |
| same_date_added / same_date_merged / batch_revised | INFO | 再记一批，或改到期日和个数。只记 batch_id 和个数 |
| revise_rejected / revise_missing | ERROR | 再记一批或修改被拒绝 |
| agent_retry | WARN | 助手请求 HTTP 400，或还没拿到状态码就断开后，先去掉思考强度，仍不行关掉深度思考，仍 400 彻底省略 `thinking` 字段（`drop=thinking_field`）并可回退非流式（`drop=stream`）。思考开着但 2xx 正文是空的，再记一条：`drop=thinking_empty`，并带 `finish_reason`、`reasoning_chars`、`duration_ms`。不因此永久关掉思考。不记正文和思维链 |
| uncaught | ERROR | 主线程或后台线程未捕获异常。`LoafApp` 写 Logcat 并同步追加一行到当日日志文件。只记 `thread` 与 `error`（异常类名），不记正文、品名与密钥 |
| agent_failed | ERROR | 助手这一问没回来。只记 HTTP 码、异常类名和耗时 |
| agent_empty | ERROR | 助手请求到了，正文仍是空的。只记 `finish_reason`、`reasoning_chars`、`gear`、`duration_ms`。不记正文、思维链、品名和密钥 |
| agent_done | INFO | 助手回合结束。记动作条数、`thought`、耗时，以及 `finish_reason`、`content_chars`、`reasoning_chars`、`truncated`、`gear`。不记思维链、原话和品名 |
| chat_store_failed | ERROR | 读写 `files/chats/sessions.json` 失败。只记 `cause`（异常类名），不记聊天正文、品名和密钥 |
| secondary_back_saved | INFO | 保存「二级页显示返回按钮」。只记 `show` 是 true 还是 false |
| pull_reason_failed | ERROR | 读写 `files/pull-reasons.json` 失败，或从备份写回该文件失败。只记 `cause`（异常类名）。写回失败不回滚已经换上的账本。不记商品名、条码和批次内容 |
| product_kind_failed | ERROR | 读写 `files/product-kinds.json` 失败，或从备份写回该文件失败。只记 `cause`（异常类名）。写回失败不回滚已经换上的账本。不记品名、条码和批次内容 |
| ledger_backup_exported | INFO | 自动快照或导出分享。`kind` 是 auto 或 share。分享包是 `.loaf`（仍按 zip 文件头识别），含数据库、仍被批次引用的照片和已有的 `pull-reasons.json`、`product-kinds.json`，不含聊天记录和密钥。超过 512 KB 的照片只在包内按长边 1600、JPEG 82 重写，本机原图不改。压缩级别是 BEST_SPEED。分享再记 `on_shelf` 和 `total`。不记品名和条码 |
| ledger_photo_fallback | WARN | 某张超过 512 KB 的照片打进 `.loaf` 时解码或压缩失败，改写磁盘原字节。只记 `cause`（异常类名）。不记路径、品名和条码 |
| ledger_backup_restored | INFO | 店主确认后换上备份。只记 `on_shelf` 和 `total` |
| ledger_backup_failed | ERROR | 备份读不出或换上失败。只记 `cause`（unreadable 或异常类名） |

绝不记：apiKey、api_key、authorization、token、password、secret、key、整张照片、请求正文、响应正文、品名、条码数字。字段值里的换行会换成空格。

日志去哪：Logcat 标签 `LoafLedger` 仍在调用线程写。文件写到 `files/logs/loaf-ledger-YYYY-MM-DD.log`，由单线程队列异步落盘。只留今天和昨天（`LogRetention`，`keepDays = 2`）。启动或跨日写第一条时，删掉更早的日期文件，并删掉旧版留下的 `loaf-ledger.log` 和 `loaf-ledger.log.1`。单日超过 512KB 时截断，留下尾部最近 256KB 的完整行。谁看：开发和店主导出的那份文件。导出把昨天和今天按时间接成一份。保留多久：2 天。

这一版的拆分：入库流程在 `CaptureFlow`（正面品名与日期并行），提醒弹窗在 `ReminderFlow`，改个数、下架、放回架上、换照片在 `ShelfWrites`。助手提示词和短编号在 `ShelfPrompt` / `ShelfCodes`，动作落地在 `ShelfActionApplier`。回答下的卡片由 `ShelfCards` 挑选：问到期、过期、临期或下架时去掉更晚的批次；只有模型没给出 show、回答里写了具体日期时，才再按那个日期收窄。回答写了具体日期但架上没有那一天时返回空列表，不再退回其他日期的同品名。只含下架动作的回合不挂卡片。其他写操作只展示 show 里仍在架上的批次。0.2.40 的界面用暖白圆角卡、1dp 暖灰描边和统一字号，色板在 `Theme.kt`。0.2.41 底栏是暖驼 Dock，店主看到的助手改叫小期。对话气泡颜色存在 DataStore `ark_settings`，不进数据库。会话和问答在 `ChatFlow`，落盘在 `ChatStore`。只是提问不再重排闹钟，改过货才 `armNext`。2026-12-16 店主在真机用过 0.2.44，觉得没有问题。流式解析在 `ArkStream`，降级缓存在 `ArkCapability`（HTTP 400 才记住关思考；单次断网不写入永久缓存。拍照路径若关思考被拒，记 `skipThinkingOff`）。设置页账本卡片在 `LedgerBackupCard`。启动备份失败记 `ledger_backup_failed`，`request_id` 新生成，`cause` 只记异常类名。0.2.46 的画面按本机 Stitch 稿译成 Compose，权威色板在 `Theme.kt` 的 `LoafInk`。运行时不加载网页稿和外网字体。下架原因由 `PullReasonFile` 写入 `files/pull-reasons.json`。0.2.47 补上第 17 到 19 屏：今天要下架、默认新货提醒时间、从本机快照回退。三张都走 `LedgerSheet`。到期徽章的倒计时文案在 `ExpiryMarks`，颜色仍按在架分组。0.2.48 去掉在架顶部的「需下架」「临期」胶囊，左上角只留「在架共 N 件」。日历圆点用 `CalOverdue`、`CalExpiry`、`CalRemind`，不改徽章文字色。小期气泡圆角在 `ChatBubbles`。提示词在今天之后写上当前钟点。0.2.49 把思考档输出上限改为 4096 / 6144 / 8192，关思考兜底为 3072。`ArkStream` 在空 delta 之前读取 `finish_reason`。思考烧光正文时只对这一问关掉思考再请求一次。截断的 `say` 由 `AgentReply` 解包，`ShelfTalk` 不执行半截动作。`ShelfDigest` 把种数、批数和按品名合计写进提示词，并丢掉历史里的失败句和未闭合 JSON。0.2.50 把思考折叠和思考正文放进 `ChatBubbles` 的同一张回答气泡，底色仍走 `ChatPalette`。发送、快捷问句、顶栏、手指拖拽和轻点列表会清掉焦点并收起软键盘。程序滚底不收键盘。思考结束后再展开从第一行看。0.2.51 把小期气泡改成四角相同的 16dp 圆角。导出文件名是 `BackupFormat.exportName`，后缀 `.loaf`，内容仍是 zip：数据库、`photos/` 和可选的 `pull-reasons.json`。不写入 `sessions.json` 和 DataStore。另一台手机用 `ACTION_VIEW` 或 `ACTION_SEND` 打开后，先 `preview`，确认才 `restore`。旧 `.zip` 和 `.db` 仍只看文件头。数据库仍是第 5 版。已随 GitHub Release v0.2.53 一并提交并发布。0.2.52 的 `exportZip` 用 `BackupFormat.referencedPhotoNames` 只打包批次仍引用的文件名。`ZipOutputStream` 设为 `BEST_SPEED`。超过 512 KB 的条目在包内用 `PhotoBitmap.decode`（长边 1600）和 `PhotoBitmap.turn` 写成 JPEG 82，失败则回写原字节并记 `ledger_photo_fallback`。本机 `files/photos/` 不删不改。外部打开时 `IncomingBackupHost` 用不可关闭的进度对话框；读不出时用「无法导入」。设置页保存、读取和两处恢复先写进度句。拷贝缓冲是 64 KB。数据库仍是第 5 版。已随 GitHub Release v0.2.53 一并提交并发布。0.2.53 的小期自动滚底改看 `WindowInsets.ime` 的像素高度和 `LazyListState.layoutInfo.viewportSize.height`。消息变长、会话切换、贴着底部，或键盘与底栏改变可视高度时，只要 `collectIsDraggedAsState` 不是手指拖拽，就 `scrollToItem` 到末尾锚点。`WaitingLine` 与 `ThoughtBlock` 顶部胶囊共用 14dp 外间距、10dp 圆角和 12sp 字。数据库仍是第 5 版。已随 GitHub Release v0.2.53 提交并发布。2026-12-20 店主已在 OPPO 真机覆盖安装并手测 0.2.49～0.2.53，小期回答速度与稳定性、发送后自动收起键盘与瞬时滚底、统一 16dp 气泡与内嵌思考区、`.loaf` 瘦身分享均确认满意。多日后台锁屏响铃压测仍未单独专项压测。0.2.54 的月历格按已过期、到期、提醒使用 `CalOverdue` / `CalExpiry` / `CalRemind` 和对应的 Wash 浅底，数字用同色加粗，圆点仍是主色。图例是浅底胶囊。今天没有到期货时的跳转提示用 `CalExpiryWash`。`Overdue`、`PullToday`、`Soon` 仍只给徽章文字。数据库仍是第 5 版。0.2.55 的未发送文字在 `ChatFlow.draft`。整句确认和致谢由 `ChatQuickReply` 本地回复。`ShelfDigest.summary` 用 `ShelfKinds` 和 `ShelfBands` 的口径预先算好大类、今天到期、明天要下架和分类明细。`ShelfPrompt.messages` 把静态系统说明和动态货架拆开，请求体在 `ArkTalkBody`。全店盘点且 `show` 为空、命中超过 6 批时 `ShelfCards` 不挂卡片。0.2.56 的 `ReplyFormat` 增加有序列表、提示条、分隔线和井号标题。整行加粗标题要求开头和结尾是同一对 `**`。`ShelfKinds.kind` 先去掉括号里的口味再归类。`ShelfDigest` 的分类明细按品名逐行写。`ShelfPrompt` 的系统说明保持静态。0.2.57 的手动分类在 `ProductKindFile`，键是归一化品名。`ShelfKinds.kind` 先看这份覆盖，再走关键词。详情页和核对页共用 `ProductKindSheet`。`.loaf` 带上 `product-kinds.json`。小期改名后 `LedgerModel.refresh` 会 `reloadKinds`。数据库仍是第 5 版。0.2.54～0.2.57 随 GitHub Release v0.2.57 发布。2026-12-20 店主在 OPPO 上看过浅底月历、草稿跨页、确认词秒回、结构化排版，以及杏仁露归类和手动改分类。0.2.58 补齐小期静默原生选区复制（`ChatBubbles` `SelectionContainer` + `ReplyText` `DisableSelection`，无外露「复制」按钮）、`QuantityStepper` 去溢出矩形水波纹图层改纯字形按压微动效、`ChatFlow` 独立 `busy` 与协程取消停止生成、`ChatQuickReply` 上下文发问守卫、`ShelfCards` 跨年日期顺延、`ArkTalkBody` 彻底省略 `thinking` 字段降级、`FileBackup.replaceAtomic`（`.tmp` + `fsync` + `.old` 回滚）与时间戳 `.bad.<ts>` 隔离、`LedgerFiles` 导出排他锁/版本校验/解压上限/清缩略图与内存图缓存、`AndroidLog` 写盘容错与 `LoafApp` 崩溃落盘，以及 `BootReceiver` 覆盖升级与改时区重排闹钟。数据库仍是第 5 版。2027-01-01 店主已在 OPPO 真机手测确认 v0.2.58 无问题；多日锁屏响铃、完整双机换机、数据库 1→5 回退仍未单独演练。

到期闹钟在 `AlarmRingService`（前台服务，类型 mediaPlayback）。渠道 `due-ring-v2` 的声音和震动留空，循环播放由服务里的 `MediaPlayer`（`USAGE_ALARM`）和 `Vibrator`（`AlarmRing.VIBRATE_PULSE`）负责。锁屏页是 `AlarmActivity`，页面底色跟主题走，只通过 Intent 让服务停止或稍后响。应用在前台且正在响时，`MainActivity` 拉起闹钟页，并在顶上留一条可点的横幅。60 秒无人操作会停；非测试且还能稍后时，只排下一波，这一波走 `setAlarmClock`，并记 `reminder_scheduled`（含 `wave`）。真正排上才记 `alarm_snoozed`。错过提醒用通知 id 2，测试超时不发这一条。正在响的前台通知 id 是 3。服务拉不起来时改发高优先级通知，渠道 id 以 `due-ring-fallback-` 开头，这一条带系统铃声和全屏 Intent。测试闹钟不读写账本，令牌只领一次，避免 5 秒测试拉起两次。设置页 `AlarmCheckCard` 可以 5 秒后试响，并按 `AlarmGuide` 列出小米或 OPPO 的权限步骤。多日后台锁屏响铃压测和厂商页面仍待专项核实。

指标和链路：未落地。

## 测试

- core：规则、分组、日期、回复解析、日志脱敏、文件拷回、依赖方向。不渲染界面。
- 适配器契约：SQLite 和火山引擎这一版没有自动化契约测试。未核实。
- 界面和真机：2026-12-15 覆盖安装 0.2.38，旧账本还在。在架搜索、七类面板、步进器、悬浮提示、已下架入口、助手查到期卡片已简单手测。2026-12-16 的截图是 0.2.45。0.2.48 的真机点击、大字号、软键盘、小米/OPPO 锁屏响铃、完整跨机换机恢复、火山引擎实呼未核实。2026-12-20 店主已在 OPPO 真机覆盖安装并手测 0.2.49～0.2.53，小期回答速度与稳定性、发送后自动收起键盘与瞬时滚底、统一 16dp 气泡与内嵌思考区、`.loaf` 瘦身分享均确认满意。多日后台锁屏响铃压测仍未单独专项压测。0.2.54 的浅底月历、0.2.55 的草稿跨页和确认词秒回、0.2.56 的结构化排版、0.2.57 的杏仁露归类和手动改分类，店主已在同一天看过。多日锁屏响铃、完整双机换机、数据库 1→5 回退仍未单独演练。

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
