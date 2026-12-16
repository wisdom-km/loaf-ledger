# 留期的 Vibe Coding

This note is the Vibe Coding technical route for 留期 (loaf-ledger). One shop, one phone. Business rules live in `core` and do not know Android. SQLite, photos, alarms, and the Volcengine client live in adapters. Compose lives in `ui`. `composition` is the only place that wires them together. The five skills that were actually used are in `docs/skills.md`. A change is one slice: read the agent docs, stay inside that split, then run `:core:test`. The debug APK is a GitHub Release asset named `loaf-ledger.apk`. It is not committed. The rest of this file is Chinese.

首页的超链接指到这里，技能全文在 [Skills](skills.md)，店主怎么操作在 [使用手册](manual.md)。产品句子仍看 [`README.md`](../README.md) 和 [`README.en.md`](../README.en.md)。给改代码的人，顺序仍是 `AGENTS.md`、`RULES.md`、`ARCHITECTURE.md`、`PRD.md`。冲突时以那四份为准，不以这篇回顾为准。

图用 Mermaid 写在 Markdown 里。GitHub 从 2022 年起会在仓库页面里把这种代码块画成白底圆角的流程图，连线上可以写字。不另存一张图片，改句子时图一起改。

## 开发过程

```mermaid
flowchart TD
  idea[一台手机按批次入库]
  idea --> adr[ADR 0001 长期小项目]
  adr --> docs[AGENTS PRD ARCHITECTURE RULES]
  docs --> gate[ArchitectureTest 和 main 规则集]
  gate --> slice[一版只做一刀]
  slice --> test[core 测试]
  test --> pack[要装包时再打调试包]
  pack --> pr[单独分支开 PR]
  pr --> ci[两路 core 都通过]
  ci --> merge[合并到 main]
  merge --> rel[Release 挂上 loaf-ledger.apk]
```

2026-12-14 选定档位是「长期小项目」，写在 `docs/adr/0001-long-term-small.md`。规格从一开始就是一台手机、按批次入库。真实进货数据会进 SQLite，所以不把项目当成用完即扔的原型，也不把文档留成一张草图。范围保持小：没有账号、云同步、收银、多店。

文档先落到仓库，再按切片改代码。决定记在 `docs/adr/`。产品句子在 `PRD.md`，依赖方向和日志表在 `ARCHITECTURE.md`，禁止清单在 `RULES.md`。代理开工先读 `AGENTS.md`。每一版改了什么写在 `CHANGELOG.md`。用过的技能写在 [Skills](skills.md)，证据表在 `SKILL_MAP.md`。

版本按小步往前走。0.2.38 在 2026-12-15 做过覆盖安装，旧账本还在，在架搜索、分类和卡片有过简单手测。0.2.39 到 0.2.43 先留在本地，后来跟 0.2.44 一起进了 GitHub。2026-12-16 店主在真机用过 0.2.44，觉得没有问题。0.2.45 给小期加上排版、卡片折叠和本机历史对话。同一天店主拍下了在架、分类抽屉、小期改名、月历和测试闹钟，图在两份首页里。那几张图没有打开卡片折叠，也没有打开历史抽屉。

下面三件事到这篇写下时仍待专项核实，不把它们写成已经通过：

- 多日后台锁屏响铃压测
- 完整的跨机恢复演练
- 火山引擎实呼

覆盖安装后旧账还在，不等于做过一次完整的换机恢复。

## 用过的技能

全文在 [Skills](skills.md)。五份都在总库 [agent-skills](https://github.com/wisdom-km/agent-skills)。证据表在 `SKILL_MAP.md`。顺序是：先定架构，再写约束文档，再把门禁接上，然后每一刀走 vibe-coding-loop。日志对不上时才进 debug-with-logs。

## 项目架构

```mermaid
flowchart TD
  owner[店主]
  ui[界面]
  owner --> ui
  ui --> core[core 用例]
  core --> port[端口]
  wire[composition 装配]
  wire --> ui
  wire --> ada[适配器]
  ada --> port
  ada --> sql[SQLite 版本 5]
  ada --> photos[files/photos]
  ada --> chats[sessions.json]
  ada --> ark[火山方舟]
  ada --> bell[闹铃和日志]
```

从店主往下是使用和调用。适配器指向端口，表示它实现端口。`core` 不引用 Android、OkHttp 和界面。`composition` 是唯一把这些具体东西装到一起的地方。

小期听到一句话之后，只有「几天内算快要过期」会在进模型之前被截住。其余的话交给模型。程序再执行其中的改动。问句不再按关键词分成改货、查全部或切一片。

```mermaid
flowchart TD
  owner[店主]
  talk[小期]
  owner --> talk
  talk --> soon{这句话是在改几天内算快要过期}
  soon -->|天数在 1 到 30| saved[写入设置]
  soon -->|天数不在这个范围| bad[告诉店主改用 1 到 30]
  soon -->|不是这句| ready{设置里的火山引擎填了吗}
  ready -->|没有| fill[请先去设置填写]
  ready -->|填了| model[交给模型]
  saved --> seen[店主看见的话]
  fill --> seen
  bad --> seen
  model --> back{模型把话送回来了吗}
  back -->|没有| again[可以说再一遍]
  back -->|送回来了| apply[程序执行其中的改动]
  apply --> seen
  apply --> changed{这句改了货或改了天数}
  changed -->|改了| arm[重新排闹钟并刷新在架]
  changed -->|只是提问| hold[不重排闹钟]
  seen --> layout[加粗列表分组和商品卡片]
```

用的是功能核心和命令外壳。核心只处理店主确认过的日期、品名、条码、个数和提醒计划。界面、数据库、网络和文件是外壳。核心不引用 Android、OkHttp 和界面，所以 `:core:test` 不需要手机。

依赖只能向内。

| 模块 | 放什么 | 不碰什么 |
| --- | --- | --- |
| `core` | 日期、品名、条码、分组、回复解析、用例 | Android、OkHttp、`app` |
| `adapters` | SQLite、火山引擎、条码解码、闹铃、日志文件、设置、聊天文件 | `ui` |
| `ui` | Compose | `android.database`、OkHttp、`org.json` |
| `assistant` | 文字助手。只调用已经有的用例 | 凭空入库 |
| `composition` | `AppGraph`。唯一的装配处 | 业务分支 |

端口是缝。`BatchStore` 在测试里是内存账本，在手机上是 SQLite。`AppLogger` 在手机上同时写 Logcat 和 `files/logs/`。读包装、闹铃和设置都在适配器里。core 只看见已经返回的文本和普通数据，不看见 HTTP。系统日历和云同步留着端口，这一版没有适配器。

目录和禁止表的全文在 `ARCHITECTURE.md`。机器检查在 `core` 的 `ArchitectureTest`。一个 `.kt` 超过 400 行就失败。没有 `utils` 和 `helpers`。界面不写 SQL，也不发请求。

数据分开放。账本是 `loaf-ledger.db`，SQLite 版本保持 5，升级只加列，不删行。照片在 `files/photos/`，缩略图在 `files/thumbs/`。小期对话在 `files/chats/sessions.json`，不进数据库，也不进备份 zip。聊天文件先写到临时文件再换上。读坏了把原文件留到旁边，不用空列表盖掉。失败记 `chat_store_failed`，只记异常类名。

日志一行里有时间、级别、事件、`request_id`、模块。不写密钥、品名、条码数字、照片和接口正文。新的写入边界要先在 `ARCHITECTURE.md` 的日志表里有一行。

## 技术路线

一个 Android 进程，没有自己的服务器。

| 项 | 取值 |
| --- | --- |
| 应用 | Kotlin，Jetpack Compose，Material 3 |
| Android Gradle Plugin | 9.5.0 |
| Kotlin | 2.2.10 |
| Gradle | 9.6.0 |
| compileSdk / targetSdk | 37 |
| minSdk | 24 |
| Java | 11 |
| `java.time` | desugar_jdk_libs 2.1.5 |
| Compose BOM | 2026.02.01 |
| 网络 | OkHttp 4.12.0，只有这一条 HTTP 客户端 |
| 本机条码 | ZXing 3.5.3。解不出再问模型 |
| 设置 | DataStore |
| 对话 JSON | `org.json`，只允许适配器使用 |
| 包名 | `io.github.wisdomkm.loafledger`。桌面名「留期」 |

识别走火山方舟。按量地址 `https://ark.cn-beijing.volces.com/api/v3` 和套餐地址 `https://ark.cn-beijing.volces.com/api/plan/v3` 不能混用，密钥也不能混用。应用不替店主选其中一个。地址、模型 ID 和密钥只在设置页填写，不进 Git，不进 APK，不进备份 zip。

界面是暖米纸底、暖白卡片、暖杏容器、烘焙棕主色。底栏是暖驼 Dock。新的底部抽屉跟分类抽屉同一套：24dp 顶圆角，遮罩盖住整屏。分类、历史对话都走这一套，不再各画一个遮罩。

小期的模型可以在回答里使用 `**加粗**`、列表和短的分组标题。解析在 `core` 的 `ReplyFormat`，界面只负责画。超过四张商品卡片先收着。问句不再用关键词短路，唯一的例外是「几天内算快要过期」那一次设置写入。只是提问不重新排闹钟。真正改了货才 `armNext`。

持续集成在 `.github/workflows/check.yml`。`ubuntu-latest`，Temurin 17，跑 `./gradlew :core:test --no-daemon`。检查名是 `core`。`main` 不能直接推。规则集 29479407 要求 pull request，也要求这个状态检查。合入用合并提交。调试包装到 Release，文件名 `loaf-ledger.apk`。已经装过的手机覆盖安装，不要卸载。

一次切片在这仓库里的走法：

1. 读 `AGENTS.md`，再按任务去读 `RULES.md`、`ARCHITECTURE.md`、`PRD.md`。
2. 只做这一刀。不顺手改旁边的行为，不升 SQLite 版本，不换 `applicationId`。
3. 规则放进 `core` 并补测试。Android 只留在适配器和界面。
4. 新的写入或设置边界先记一条结构化日志，再写进架构文档的日志表。
5. 在 `D:\loaf-ledger` 跑 `:core:test`，要装包时再跑 `:app:assembleDebug`。退出码写进 `AGENTS.md` 的命令表。
6. 用单独的分支开 PR。两路 `core` 都绿了再合并。标签打在合并提交上，APK 挂到对应的 Release。
7. 没在手机上点过的路径继续写待复测。上面那三件专项核实没有做完时，不把这一版说成全部通过。
