# 使用手册

This is the owner handbook for 留期 v0.2.57 (versionCode 59). One phone, three dock tabs: shelf, calendar, and 小期. The pictures below are Mermaid diagrams plus phone photos. The five main photos are from the owner's OPPO on 2026-12-20. The two alarm photos are from the 2026-12-16 device test. The rest of this file is Chinese.

回到 [中文首页](../README.md) 或 [English](../README.en.md)。分层和开发流程在 [技术路线](vibe-coding.md)。现象和排障在 [避坑与排障手册](pitfalls.md)。新项目开工前先对 [起手与产品防漏清单](new-project-checklist.md)。

图和首页用的是同一种写法：Markdown 里的 Mermaid。GitHub 会画成白底圆角、连线上带字的流程图。不另存图片，改步骤时图一起改。

## 三个入口

底栏只有在架、日历、小期。二级页可以显示返回按钮，默认开。从屏幕左缘或右缘滑一次，或按系统返回，同样回到上一层。

```mermaid
flowchart TD
  owner[店主]
  app[留期]
  owner --> app
  app --> shelf[在架]
  app --> cal[日历]
  app --> qi[小期]
  qi --> settings[右上角设置]
  shelf --> book[这台手机的账]
  cal --> book
  qi --> book
```

设置分成闹钟与提醒、账本备份、AI 识别与小期、诊断日志。默认新货提醒钟点只影响新入库。闹钟权限可以自检，也可以 5 秒试响。账本可以一键分享 `.loaf`，另一台手机打开后导入，也可以从本机快照回退。思考档位和气泡颜色点一下就保存。诊断日志可以导出。火山方舟的地址、模型 ID 和密钥填在这里。按量地址和套餐地址不能混用。

## 入库

没有条码不能入库。对上了只再拍日期，并沿用原来的品名。没录过再拍正面和日期。拍完正面就可以去拍日期，品名在后台认。核对之后才写入账本。核对页可以给这一次还没入库的货改分类，或恢复自动。已经写进 `product-kinds.json` 的覆盖，要到商品详情点「恢复自动」才会清掉。

```mermaid
flowchart TD
  start[开始入库]
  start --> bar[先拍条码或从相册选]
  bar --> known{这台手机见过这个码}
  known -->|见过| dateonly[只拍日期并沿用品名]
  known -->|没见过| front[拍正面]
  front --> date[再拍日期]
  dateonly --> check[核对页]
  date --> check
  check --> kind[可改这一次的分类]
  kind --> miss{认全了吗}
  miss -->|没有| stay[停在核对页并写明缺哪一项]
  miss -->|认全了| clash{同一码同一天已经在架上}
  clash -->|加上去| merge[个数加到那一天]
  clash -->|另开一批| batch[新开一批]
  clash -->|没有撞上| batch
  merge --> book[写入这台手机的 SQLite]
  batch --> book
```

手填日期可以写 `20261217` 或 `2026-12-17`。核对页上的照片可以点开放大。

<img src="screenshots/shelf-home.jpg" width="240" alt="在架首页，居中留期，烘焙面包 13 种">

2026-12-20 实拍。居中「留期」，左上「在架共 33 件」，右上「已下架」，下面是紧凑搜索栏。烘焙面包 13 种。卡片上是瘦身步进器，右下是悬浮「拍照入库」胶囊。

## 在架

同一批只出现在一处。上面是搜索，右上角是「已下架」。点「分类」拉起底部抽屉，大类和品牌排成两列。卡片左边改个数，右边下架。减一个和下架都会先问一声。

七个大类先看手动覆盖。没有覆盖时，去掉括号里的口味再匹配关键词，饮品词库已补常见瓶装饮。商品详情和核对入库可以点一下改分类，或恢复自动。覆盖写在 `files/product-kinds.json`，不进数据库。改名时这个键跟着走，并随 `.loaf` 迁到另一台手机。

```mermaid
flowchart TD
  shelf[在架]
  shelf --> due[今天要下架]
  shelf --> tomorrow[明天要注意]
  shelf --> three[三天内]
  shelf --> later[更晚]
  due --> one[这一批只在其中一处]
  tomorrow --> one
  three --> one
  later --> one
  shelf --> kind[分类与品牌抽屉]
  kind --> seven[七类：手动覆盖优先，否则去括号再匹配]
  detail[商品详情或核对页] --> pick[点一下改分类或恢复自动]
  pick --> file[product-kinds.json]
```

今天要下架，指到期日是今天或明天。误下架可以在「最近已下架」里放回。清空已下架记录之后不能再放回，在架商品和照片还在。

<img src="screenshots/shelf-categories.jpg" width="240" alt="两列分类与品牌抽屉">

2026-12-20 实拍的两列分类和品牌抽屉。图里「纯珍杏仁露」还在改归类之前。0.2.57 已把它自动归入饮品乳品，详情页和核对入库也可以手动改分类。

## 日历

月历按已过期、到期、提醒铺浅底色块，下面是胶囊图例。选中今天时，下方「今天要提醒」列出要处理的批次，这一列可以直接下架。

```mermaid
flowchart TD
  month[月历]
  month --> wash[浅底色块：已过期、到期、提醒]
  month --> legend[胶囊图例]
  month --> list[下方今天要提醒]
  list --> pull[这一行可以直接下架]
```

<img src="screenshots/calendar-month.jpg" width="240" alt="浅底色块月历和今天要提醒">

2026-12-20 实拍。浅底色块、胶囊图例，以及下方可以直接下架的「今天要提醒」。

## 闹钟

到点会亮屏，弹出全屏页，循环响铃并持续震动。点「知道了（停止响铃）」就停。通知栏里也有一颗停止按钮。还能稍后时，可以过几分钟再响。60 秒没人管会自己停。免打扰可能没有响铃。设置里可以「测试闹钟（5 秒后响）」。

```mermaid
flowchart TD
  due[到了这一批的提醒]
  due --> full[亮屏并打开全屏页]
  full --> ring[循环响铃并持续震动]
  ring --> know[知道了就停止]
  ring --> shade[通知栏的停止响铃]
  ring --> later[还能稍后时过几分钟再响]
  ring --> timeout[60 秒没人管就停]
```

<img src="screenshots/alarm-screen.jpg" width="240" alt="2026-12-16 测试闹钟全屏">

2026-12-16 真机测试。正文是「测试闹钟：亮屏弹窗、持续响铃和震动都已生效」。钟面 17:20。

<img src="screenshots/alarm-notification.jpg" width="240" alt="2026-12-16 通知栏里的停止响铃">

同一天、同一分钟。通知栏里的「留期 · 测试闹钟」右侧是「停止响铃」。图里其余是这台手机自己的控制中心。

多日后台锁屏响铃压测还没有单独演练。

## 小期

小期只在底栏。可以问在架的货，也可以改某一批的提醒、个数、到期日或品名。没拍过的新货仍要拍照入库。未发送的草稿离开这一页还在。整句确认或致谢在本地立刻回，不打模型。改「几天内算快要过期」仍在进模型前写入，天数用 1 到 30。其余问句交给模型。请求用和在架同一份预计算摘要：静态说明加动态货架。

```mermaid
flowchart TD
  owner[店主]
  talk[小期]
  owner --> talk
  talk --> draft[草稿离开这一页还在]
  talk --> soon{这句话是在改几天内算快要过期}
  soon -->|天数在 1 到 30| saved[写入设置]
  soon -->|天数不在这个范围| bad[告诉店主改用 1 到 30]
  soon -->|不是这句| quick{整句是确认或致谢}
  quick -->|是| local[ChatQuickReply 本地立刻回]
  quick -->|不是| ready{设置里的火山引擎填了吗}
  ready -->|没有| fill[请先去设置填写]
  ready -->|填了| digest[ShelfDigest 与在架同源]
  digest --> prompt[静态 system 加动态 XML user]
  prompt --> model[交给模型]
  saved --> seen[店主看见的话]
  fill --> seen
  bad --> seen
  local --> seen
  model --> back{模型把话送回来了吗}
  back -->|没有| again[可以说再一遍]
  back -->|送回来了| apply[程序执行其中的改动]
  apply --> format[ReplyFormat：粗体、列表、步骤、提示条]
  format --> seen
  apply --> changed{这句改了货或改了天数}
  changed -->|改了| arm[重新排闹钟并刷新在架]
  changed -->|只是提问| hold[不重排闹钟]
```

回答用真粗体、标题、逐行列表、有序步骤和暖杏提示条。气泡统一 16dp，思考区嵌在同一张气泡里。发送后收起键盘并立刻滚到底。超过四张商品卡片先收着。对话记在这台手机的 `files/chats/sessions.json`，不进账本，也不进 `.loaf`。右上角可以新开一条，或从历史抽屉里打开、删除。最多 30 条，每条 60 句。

<img src="screenshots/assistant-plan.jpg" width="240" alt="小期有序处理步骤和可点商品卡片">

2026-12-20 实拍。大约 2 秒出有序处理步骤，真粗体、暖杏提示条，以及可点的商品卡片。

<img src="screenshots/assistant-due.jpg" width="240" alt="小期逐行到期清单和三张卡片">

同一天。逐行到期清单，真粗体、暖杏提示条，下面 3 张卡片。

火山引擎实呼没有单独核过。这两张图是店主当天在这台手机上看到的排版。

## 备份

设置里可以分享一份带当天日期的 `.loaf`，也可以从微信等应用打开一份，或从本机快照里选一份再确认换上。包里是数据库、仍被批次引用的照片、`pull-reasons.json` 和 `product-kinds.json`。不含密钥，不含缩略图，也不含小期的对话。超过 512 KB 的照片只在包里按长边 1600、JPEG 82 重压，手机上的原图不动。换上之前会先把现在这份另存。

```mermaid
flowchart TD
  now[现在这份账]
  now --> out[分享 .loaf]
  out --> db[数据库]
  out --> photos[仍被引用的照片，大图只在包内重压]
  out --> side[pull-reasons.json 和 product-kinds.json]
  snap[微信打开，或选一份本机快照]
  snap --> look[先看在架有多少批]
  look --> yes{确认换上}
  yes -->|换上| aside[先把现在这份另存]
  aside --> swap[再换成那一份]
```

2026-12-15 覆盖安装后旧账本还在。2026-12-20 店主确认过瘦身分享。完整的双机换机演练，以及数据库从 1 回到 5 的覆盖回退，仍未单独演练。已经装过的手机用覆盖安装。不要卸载，卸载会清掉这台手机上的账。

## 这一版不接

- 写入手机自带的日历
- 账号、云同步、收银、多店

这些留在 `PRD.md` 的后面里程碑里。
