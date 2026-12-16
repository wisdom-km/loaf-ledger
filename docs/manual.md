# 使用手册

This is the owner handbook for 留期 0.2.45. One phone, three dock tabs: shelf, calendar, and 小期. The pictures below are Mermaid diagrams. GitHub draws them when the page opens. The phone photos are from the owner's handset on the evening of 2026-12-16. The rest of this file is Chinese.

回到 [中文首页](../README.md) 或 [English](../README.en.md)。分层和开发流程在 [技术路线](vibe-coding.md)。

图和首页用的是同一种写法：Markdown 里的 Mermaid。GitHub 会画成白底圆角、连线上带字的流程图。不另存图片，改步骤时图一起改。

## 三个入口

底栏只有在架、日历、小期。没有应用内的返回。从屏幕左缘或右缘滑一次，或按系统返回，回到上一层。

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

设置分成闹钟与提醒、账本备份、AI 识别与小期、诊断日志。火山方舟的地址、模型 ID 和密钥填在这里。按量地址和套餐地址不能混用。

## 入库

没有条码不能入库。对上了只再拍日期，并沿用原来的品名。没录过再拍正面和日期。拍完正面就可以去拍日期，品名在后台认。核对之后才写入账本。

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
  check --> miss{认全了吗}
  miss -->|没有| stay[停在核对页并写明缺哪一项]
  miss -->|认全了| clash{同一码同一天已经在架上}
  clash -->|加上去| merge[个数加到那一天]
  clash -->|另开一批| batch[新开一批]
  clash -->|没有撞上| batch
  merge --> book[写入这台手机的 SQLite]
  batch --> book
```

手填日期可以写 `20261217` 或 `2026-12-17`。核对页上的照片可以点开放大。

<img src="screenshots/shelf-capture.jpg" width="270" alt="在架列表和拍条码">

2026-12-16 17:19。浮层写着先对上是不是同一种货。对上了，接下来只拍日期。下面是拍照和从相册选。当时在架上，桃李面包包和一批徐园炖梨都在 2026-12-20 到期，提醒都是 12月19日 21:00。再下一批徐园炖梨到期 2026-12-25，被浮层挡住了一部分。

## 在架

同一批只出现在一处。上面是搜索，右上角是「已下架」。点「分类」拉起底部抽屉。卡片左边改个数，右边下架。减一个和下架都会先问一声。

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
  shelf --> kind[分类抽屉]
  kind --> seven[七个大类两列]
```

今天要下架，指到期日是今天或明天。误下架可以在「最近已下架」里放回。清空已下架记录之后不能再放回，在架商品和照片还在。

<img src="screenshots/shelf-categories.jpg" width="270" alt="选择分类">

这张是分类抽屉。烘焙面包、饮品乳品各 1 种，其余五类是 0 种。抽屉盖住后面的在架。

## 日历

到期日是实心名字。提醒日是空心的「铃」。选中某一天，标题写这一天要下架几个。每一行写这批哪天离开货架，以及录入时间。

```mermaid
flowchart TD
  month[月历]
  month --> solid[实心名字是到期日]
  month --> bell[空心铃是提醒日]
  month --> pick[选中一天]
  pick --> title[标题写这一天要下架几个]
  pick --> row[每一行写离开货架的那一天]
  row --> pull[这一行可以直接下架]
```

<img src="screenshots/calendar-month.jpg" width="270" alt="2026年12月">

2026 年 12 月，当时选中今天 16 日。页脚是「今天没有到期的货」和「12月20日有2个到期」。19 日、24 日是提醒，20 日、25 日是到期。

<img src="screenshots/calendar-day.jpg" width="270" alt="12月19日的两批">

选中 19 日时，标题是「这一天要下架 2 个」。两行都写 2026年12月20日 下架。19 日是提醒日，货在 20 日离开货架。录入时间是 2026年12月15日 02:24 和 03:04。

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

<img src="screenshots/alarm-screen.jpg" width="270" alt="测试闹钟全屏">

测试闹钟的正文是「测试闹钟：亮屏弹窗、持续响铃和震动都已生效」。钟面 17:20。

<img src="screenshots/alarm-notification.jpg" width="270" alt="通知栏里的停止响铃">

同一分钟，通知栏里的「留期 · 测试闹钟」右侧是「停止响铃」。图里其余是这台手机自己的控制中心。

多日后台锁屏响铃压测还没有做。

## 小期

小期只在底栏。可以问在架的货，也可以改某一批的提醒、个数、到期日或品名。没拍过的新货仍要拍照入库。问句交给模型。程序不再先用关键词判断这句是改货、是查全部，还是只切出一片。唯一在模型前面截住的，是「几天内算快要过期」，天数用 1 到 30。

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
```

回答可以按加粗、列表和分组排开。超过四张商品卡片先收着。对话记在这台手机的 `files/chats/sessions.json`，不进账本。右上角可以新开一条，或从历史抽屉里打开、删除。最多 30 条，每条 60 句。

<img src="screenshots/assistant-chat.jpg" width="270" alt="小期把炖改成徐园炖梨">

店主说把 12 月 20 号那个炖改成徐园炖梨。回答先收成「已思考」，再写品名已改成徐园炖梨，并留下到期日仍是 2026-12-20 的那一张卡片。上面先列了在架 3 种、3 个。三张卡片没有超过四张，所以这张图看不到折叠。右上角有「历史」，抽屉本身没有打开。总览那一行在这张图上没有显示成加粗。

火山引擎实呼没有单独核过。这张图说明当时这台手机上的改名走通了一次。

## 备份

设置里可以导出一份带当天日期的备份，也可以从一份备份或本机快照恢复。导出的是数据库和照片，不含密钥，不含缩略图，也不含小期的对话。换上之前会先把现在这份另存。

```mermaid
flowchart TD
  now[现在这份账]
  now --> out[导出 zip]
  out --> db[数据库]
  out --> photos[照片]
  snap[选一份快照或备份]
  snap --> look[先看在架有多少批]
  look --> yes{确认换上}
  yes -->|换上| aside[先把现在这份另存]
  aside --> swap[再换成那一份]
```

2026-12-15 覆盖安装后旧账本还在。完整的跨机恢复演练仍待专项核实。已经装过的手机用覆盖安装。不要卸载，卸载会清掉这台手机上的账。

## 这一版不接

- 写入手机自带的日历
- 账号、云同步、收银、多店

这些留在 `PRD.md` 的后面里程碑里。
