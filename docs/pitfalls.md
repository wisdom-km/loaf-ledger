# 留期实战避坑与排障手册

This handbook records pitfalls hit while building 留期 (loaf-ledger) from 0.2.33 through 0.2.57. It is for the shop owner looking back, and for pasting to an AI as background. Each entry has what the phone showed, the term to search, why the code did that, and the file that now holds the fix. No long code. The rest of this file is Chinese.

范围是已经写进 `CHANGELOG.md` 和 `ARCHITECTURE.md` 的行为，对照当前源码核对过文件名。当前发布是 GitHub Release v0.2.58（versionCode 60）。新项目开工前的勾选清单在 `docs/new-project-checklist.md`。

冲突时仍以用户当场的明确指示、`RULES.md`、`ARCHITECTURE.md`、`PRD.md` 为准。这篇只帮助把现象说准确。

## 哪些已经在真机上看过

2026-12-20，店主在 OPPO 上覆盖安装并手测。0.2.49～0.2.53 对下面四件事满意：

- 小期回答速度与稳定性
- 发送后自动收起键盘，以及发送后立刻滚到底
- 统一 16dp 气泡和气泡里的思考区
- `.loaf` 瘦身后的分享

同一天又看过 0.2.54～0.2.57，下面这些通过：

- 0.2.54 月历浅底色块、同色数字和胶囊图例
- 0.2.55 小期草稿离开页面还在，整句「好」「谢谢」秒回
- 0.2.56 回答里的真粗体、有序列表和提示条，大约 1.3～3 秒出字
- 0.2.57 「纯珍杏仁露」自动归到饮品乳品，详情和入库可以手动改分类

下面这些仍写「未核实」，不要在对话里改成已经通过：

- 多日后台锁屏响铃压测
- 完整的两台手机换机恢复演练。瘦身分享满意，不等于做过整库换上的演练
- 瘦身之后那份压缩包的字节数。店主说过改之前有一份大约 142 MB 传不动；这个数没有在仓库里复测成发布包体积
- 手机上从数据库版本 1 升到 5，以及覆盖装回更旧的包。方案写在 `SqliteSchema.kt`，单独真机验过没有
- 首页与手册主截图已更新为 2026-12-20 实拍，仅 2 张闹钟实测图沿用 2026-12-16 拍摄。0.2.48 当时记下的真机点击、大字号、锁屏响铃、跨机恢复和火山引擎实呼，除了上面后来手测覆盖到的，其余仍按「未核实」

## 一条问题怎么写

每条都是四段，方便直接贴给 AI：

- **现象**：当时手机上看到了什么
- **专业术语**：中英文，用来搜索，或让 AI 对准同一件事
- **根因**：代码或系统为什么会这样
- **标准解法与本项目落点**：现在落在哪个源码文件。只写文件名和做法，不贴长段代码

## 一、Android 软键盘、列表滚动与 Jetpack Compose 界面

### 发送后软键盘不收、光标还在

- **现象**：消息已经发出，输入法还盖在屏幕上，输入框里的光标还闪。
- **专业术语**：输入法（IME，Input Method Editor）；软键盘控制器（`SoftwareKeyboardController`）；清焦点（`FocusManager.clearFocus()`）。
- **根因**：发送只把文字送出去，没有告诉系统收起输入法，焦点也还留在输入框上。
- **标准解法与本项目落点**：发送、点快捷问句、点顶栏、手指拖拽列表、轻点列表，以及离开小期页时，收起键盘并 `clearFocus(force = true)`。落点：`AssistantScreen.kt`。程序自己把列表滚到底时不走这一条，见下一条里的拖拽判断。

### 「思考中…」被压在输入框底下，大约一秒才冒出来

- **现象**：刚按下发送，「思考中…」先被输入框挡住，大约一秒后才出现在看得见的位置。
- **专业术语**：窗口插入区（`WindowInsets`）动画时序竞态（Animation Race）；脚手架（`Scaffold`）底栏显隐导致可视高度（Viewport Height）重测量延迟；派生状态（`derivedStateOf`）；末尾锚点（Bottom Sentinel）。
- **根因**：发送时键盘高度和底栏显隐都在变。列表若只在消息条数变化时滚一次，会滚在旧的可视高度上，新气泡停在输入框后面。等插入区动画结束，高度才重新量出来。
- **标准解法与本项目落点**：用 `derivedStateOf` 盯 `listState.layoutInfo.viewportSize.height`，同时读实时的 `WindowInsets.ime` 底部像素。消息变长、会话切换、贴着底部，或键盘与底栏改变可视高度时，滚到列表末尾的锚点项。店主正在用手指翻历史时不滚。落点：`AssistantScreen.kt`、`MainActivity.kt`。2026-12-20 的手测确认了发送后的瞬时滚底。

<img src="diagrams/insets-scroll-race.svg" width="720" alt="发送后键盘动画、底栏显隐，以及滚到末尾锚点的链路">

### 自动滚底把刚弹出的键盘顶掉

- **现象**：键盘刚弹出来，又被收了回去。人并没有去划列表。
- **专业术语**：程序化滚动（Programmatic Scroll）和手势拖拽（User Drag）混淆；`isScrollInProgress` 与 `collectIsDraggedAsState()`。
- **根因**：`isScrollInProgress` 在程序自己 `scrollToItem` 时也是真。拿它去收键盘，等于滚底的副作用把键盘关掉。
- **标准解法与本项目落点**：拖拽状态用 `listState.interactionSource.collectIsDraggedAsState()`，并且先声明它，不要放进滚底副作用的依赖键里。只有手指真的在拖时才收键盘。落点：`AssistantScreen.kt`。

### 软键盘把小期输入框顶起两次，中间留白

- **现象**：键盘升起时，输入框先跳一次，再跳一次，中间多出一条空白。
- **专业术语**：窗口插入区双重消费（Double Insets Consumption）；`Scaffold` 的 `contentWindowInsets`；`consumeWindowInsets`；`imePadding`。
- **根因**：脚手架的安全绘制区已经包含输入法。子页面再加一层 `imePadding`，同一块底部空隙被留了两次。
- **标准解法与本项目落点**：脚手架内容区用 `WindowInsets.safeDrawing`。内层先 `.padding(padding).consumeWindowInsets(padding)`，把这份内边距吃掉。小期页自己再加一次 `.imePadding()`，只垫输入法。落点：`MainActivity.kt`、`AssistantScreen.kt`。

### 底栏被拉满整屏，状态栏和暖纸背景断开

- **现象**：底部三个入口被撑得很高，或者状态栏一条颜色和页面的暖纸色对不上。
- **专业术语**：边到边沉浸式（Edge-to-Edge）；`SystemBarStyle.light`；导航条高度（`windowInsetsBottomHeight(WindowInsets.navigationBars)`）。
- **根因**：内容画到系统栏后面之后，如果底栏不单独留出导航条的高度，Dock 会去填那一块，看起来像整屏被拉满。状态栏用了默认深色样式时，图标颜色和暖纸背景也不连在一起。
- **标准解法与本项目落点**：`enableEdgeToEdge`，状态栏和导航条用 `SystemBarStyle.light`，深色字贴在纸色上。底栏内容下面加一条导航条高度的空白。键盘打开且当前在小期时，底栏整段先藏起来，避免和输入法叠两层。落点：`MainActivity.kt`。放大页是深色底，系统栏改浅色图标，落点：`ZoomScreen.kt`。

### 步进器胶囊偏胖，底栏边缘点不到

- **现象**：个数旁边的「− 数量 +」看起来比稿子肥；底栏图标附近，看着能点的边缘点了没反应。
- **专业术语**：最小触控目标（Minimum Touch Target，本项目用 44dp）和视觉尺寸解耦；`drawBehind`。
- **根因**：把胶囊的绘制高度直接写成触控高度，视觉就会偏胖。把 `.padding` 放在 `.clickable` 外面，点到内边距时点不中。
- **标准解法与本项目落点**：步进器热区保持 `heightIn(min = 44.dp)`，浅色胶囊用 `drawBehind` 画在中间，卡片上的视觉高度是 30dp；同时给 `StepGlyph` 显式传 `indication = null` 关掉溢出的默认 44dp 矩形灰色水波纹图层，改用按下时纯字形微缩放（`0.82f`）和透明度变化（`0.42f`），既无多余图层又有细腻按压手感。落点：`QuantityStepper.kt`。底栏每个入口先 `.clickable`，再 `.padding(vertical = 6.dp)`，热区含住视觉边距。落点：`MainActivity.kt`。

### 大字号裁切、单行截断、气泡圆角割裂

- **现象**：系统字号调大后，日历格子或按钮被切掉一行；品名超出后挤出格子；小期气泡一边是尖角，思考区又是另一张灰色盒子，看起来不像同一句话。
- **专业术语**：动态字体适配（用 `heightIn(min = ...)`，不用固定 `height`）；单行溢出（`TextOverflow.Ellipsis`）；圆角家族（Corner Radius Family）。
- **根因**：固定高度在大字号下装不下字形。气泡若按「谁在说话」做成不对称尖角，再把思考过程放到气泡外面的椭圆条上，圆角就不属于同一套。
- **标准解法与本项目落点**：日历格子至少 44dp，用 `heightIn(min = ...)`。品名和放大页标题单行溢出用省略号。落点：`CalendarGrid.kt`、`ZoomScreen.kt`。店主和小期的气泡都是四角相同的 `RoundedCornerShape(16.dp)`，和在架卡片、月历、分组卡同一套。思考折叠和思考正文放进同一张回答气泡。展开时左边一条细线，过长时底部用气泡底色渐隐。思考还在增长时跟到最底；结束后再点开「已思考」，从第一行开始。对话气泡不再使用 999dp 的椭圆条，也不再使用 5dp 的不对称尖角。胶囊按钮、图例条仍可以是全圆角，那是另一类控件。落点：`ChatBubbles.kt`。2026-12-20 的手测确认了这套气泡和内嵌思考区。

### 底部抽屉底部留白、头尾不固定、遮罩盖不全

- **现象**：分类或「今天要下架」从底部升起后，底下多一条空白；长列表把标题和主按钮一起卷走；遮罩左右还露出没挡住的边。
- **专业术语**：模态底部抽屉（`ModalBottomSheet`）；`contentWindowInsets`；导航条内边距（`navigationBarsPadding`）。
- **根因**：抽屉默认再消费一次系统栏插入区，和页面已经留出的导航条叠在一起，底部就空一截。列表若是整页滚动，头和主按钮会跟着走。遮罩若没有铺满宽度，左右会漏出页面。
- **标准解法与本项目落点**：`ModalBottomSheet` 的 `contentWindowInsets` 设成四边都是 0，内容列自己 `.navigationBarsPadding()`。长列表放在中间并限制最大高度，底部主按钮满宽固定。落点：`LedgerUi.kt` 的 `LedgerSheet`，`PullDueDialog.kt` 的「知道了，稍后处理」。

### 日历三色糊在一起

- **现象**：月历上已过期、到期、提醒三颗圆点都偏红棕橙，扫一眼分不清哪天是提醒。
- **专业术语**：高区分度语义配色（Semantic Color）；徽章文字对比度与圆点颜色解耦。
- **根因**：三种状态共用相近的暖色时，色相差太小。若再把徽章上的文字改成同一种颜色，字和底的对比也会一起变。
- **标准解法与本项目落点**：已过期用 `CalOverdue`（红），到期用 `CalExpiry`（橙），提醒用 `CalRemind`（墨水蓝）。徽章上的倒计时文字仍按原来的文字色，不跟着圆点改。落点：`Theme.kt`、`CalendarGrid.kt`。三色圆点之后，格子仍然不够直观，见下一条。

### 月历只有 6dp 小圆点，扫一天分不清

- **现象**：0.2.53 的月历已经分成红、橙、蓝三颗圆点，点只有 6dp。一个月扫下来，仍要凑近才知道哪天过期、哪天该下架、哪天只是提醒。
- **专业术语**：Apple HIG 语义色（Semantic Color）；浅底色块（Wash）；同色粗字；胶囊图例（Legend Capsule）。
- **根因**：颜色分开了，面积还是一颗小点。状态没有占住格子，图例也不在同一套浅底上，扫视时接不住。
- **标准解法与本项目落点**：格子用对应浅底，数字用同色粗体，底下仍留高饱和圆点。优先级是已过期，然后到期，然后提醒。图例改成同色浅底胶囊。今天仍是焦糖实心圆。今天没有到期货时，跳转提示用浅橙胶囊。徽章文字色不改。落点：`Theme.kt`、`CalendarGrid.kt`、`CalendarScreen.kt`。2026-12-20 店主在 OPPO 上看过这套浅底月历。

| 优化前 | 优化后 |
| --- | --- |
| <img src="screenshots/pitfalls/calendar-before-0253.jpg" width="260" alt="旧月历，日期下只有很小的圆点"> | <img src="screenshots/pitfalls/calendar-after-0254.jpg" width="260" alt="新月历，浅底色块和胶囊图例"> |

<img src="diagrams/apple-palette-spec.svg" width="720" alt="纸色、白卡、主棕，以及已过期、到期、提醒的浅底和主色。下方对比中文 SemiBold 与 Bold">

### 中文 SemiBold 看不出粗，多种商品挤在一行

- **现象**：盘点回答里的大类名设了半粗，在 ColorOS 上几乎和正文一样。十一种货写在同一行，巧克力味面包被分进零食。店主要来回找，读不完。
- **专业术语**：字重（`FontWeight.SemiBold` 600 与 `Bold` 700）；排版引擎（Reply Layout）；逐行摘要（One Product Per Line）。
- **根因**：国产中文字体里 600 和 400 的笔画差距很小，当强调等于没强调。摘要若把同一大类的品名用分号串成一行，种数一多就成墙。括号里的口味词还会抢走主分类，见后面的分类一条。
- **标准解法与本项目落点**：气泡里的强调用 `FontWeight.Bold`。排版从第一版就认标题、无序列表、有序列表、提示条和分隔线，用通用规则加少量示例，不靠一句死模板。分类明细一种一行。落点：`ReplyFormat.kt`、`ReplyText.kt`、`ShelfDigest.kt`、`ShelfPrompt.kt`。2026-12-20 店主看过真粗体、有序列表和暖杏提示条，回答大约 1.3～3 秒出来。

| 优化前 | 优化后 |
| --- | --- |
| <img src="screenshots/pitfalls/chat-crammed-mid-0255.jpg" width="260" alt="多种商品挤在一行，半粗看不出"> | <img src="screenshots/pitfalls/chat-structured-after-0256.jpg" width="260" alt="有序步骤、真粗体和提示条"> |

同一套排版的另一问。左边是手机上的逐行清单，右边是读的时候先看哪一层。

| 逐行清单 | 先看哪一层 |
| --- | --- |
| <img src="screenshots/pitfalls/chat-bullets-after-0256.jpg" width="260" alt="逐行清单、真粗体、提示条和三张卡片"> | 一种一行。粗体是标题，暖杏条是提示，卡片是可点的批次。 |

### 切到底栏「在架」，没发出的字没了

- **现象**：小期里打了一半，切到在架去对品名，再回来输入框是空的。
- **专业术语**：状态提升（State Hoisting）；组合函数销毁局部记忆（`when (place)` 丢掉 `remember`）。
- **根因**：草稿写在小期页面自己的 `remember` 里。底栏一切，这个组合函数离开组合，局部状态一起丢掉。
- **标准解法与本项目落点**：未发送文字放在 `ChatFlow` 的 `StateFlow`。离开小期、点进商品、打开设置或历史再回来都还在。只有真正发出才清空。落点：`ChatFlow.kt`、`LedgerModel.kt`、`ShopPages.kt`。2026-12-20 店主看过草稿还在，以及整句确认的秒回。

### 对话气泡里的文字完全无法选中或复制

- **现象**：发给小期的话，以及小期回复的正文和思考过程，长按没有反应，一个字也复制不出来。若为了图省事在每条气泡下面常驻挂一个「复制」文字按钮，真机上（尤其短句「你好」下面）会显得杂乱。
- **专业术语**：Jetpack Compose 默认不可选文本（Non-selectable `Text`）；选区容器（`SelectionContainer` / `DisableSelection`）；静默原生选区（Native Selection Without Exposed Button Chrome）。
- **根因**：Compose 的 `Text()` 与 Web 段落相反，默认完全不可选。全项目原本只在设置页日志处包了 `SelectionContainer`，小期气泡全是裸 `Text()`；且回复里的 `•` / `1.` 与正文分属两个 `Text`，直接套选区还容易在流式 70ms 刷新时打断手柄或复制成 `•\n内容`。
- **标准解法与本项目落点**：去掉常驻外露的「复制」按钮，保持对话气泡干净留白；给用户气泡、流式结束后（`!line.live`）的 AI 正文与展开后的思考过程包 `SelectionContainer`，长按即可划词并调出系统「复制 / 全选」栏；列表项前的 `•` 和序号用 `DisableSelection` 隔离，抬头、折叠钮、商品卡放选区外。落点：`ChatBubbles.kt`、`ReplyText.kt`。2027-01-01 店主在 OPPO 真机覆盖安装 v0.2.58 确认通过。

## 二、大模型（LLM）与思考模式（Reasoning Model）集成

### 想了 9～11 秒只说「这次没有答上来」，或 22 秒后吐出半截 `{"say":`

- **现象**：小期转了好几秒，气泡只有「这次没有答上来」。另一种是转得更久，气泡里露出半截 `{"say":`，像程序把内部格式漏了出来。
- **专业术语**：输出额度截断（`max_tokens` Exhaustion）；结束原因 `finish_reason = "length"`；思维链（Chain of Thought，字段 `reasoning_content`）和正文共用同一次 `max_tokens`。
- **根因**：思考档把额度花在思维链上，正文被截断甚至变成空。空正文被当成「没有答上来」。半截 JSON 若按完整动作去解析，还会把没写完的改货执行掉。
- **标准解法与本项目落点**：思考档上限在 `ThinkGear.kt`：高档 8192、中档 6144、最低 4096。关掉深度思考的那一次兜底是 3072，写在 `ArkLabelReader.kt`，不在 `ThinkGear.kt`。正文是空的时，只对这一问再请求一次且关掉思考，不把该模型的思考能力记成永久关闭。日志是 `agent_retry`，`drop=thinking_empty`，只记 `finish_reason`、思维链字数和耗时。未闭合的 `say` 由 `AgentReply.kt` 解出已经写出的正文，并标明被截断；`ShelfTalk.kt` 不执行半截动作，气泡补一句说明只显示了前面部分。正文仍为空时记 `agent_empty`，带上编号，不静默返回。2026-12-20 的手测确认了回答速度与稳定性。没有留下一条失败请求的 `request_id` 日志，失败路径本身仍未用那条日志复核。

### 流式结尾把 `finish_reason` 弄丢，或读成字面量 `"null"`

- **现象**：日志里的结束原因是空的，或者写成四个字母 null，分不清是正常结束还是被长度截断。
- **专业术语**：服务器推送事件（SSE，Server-Sent Events）；尾帧空增量（empty `delta: {}`）；`org.json.JSONObject.optString` 对 JSON `null` 返回字符串 `"null"`。
- **根因**：流的最后一帧常常只有 `finish_reason`，`delta` 是空对象。若先看见空 delta 就返回，结束原因被丢掉。`optString` 遇到 JSON null 会给出字面量 `"null"`，和「没有这个字段」分不开。
- **标准解法与本项目落点**：在空 delta 早退之前，用 `isNull` 守卫读 `finish_reason`。JSON null 记成空字符串，不记成单词 null。落点：`ArkStream.kt`。

### 19 批被说成 19 种，又慢又错

- **现象**：问在架有多少种时，模型把每一批都说成一种。回答慢，数字也对不上架上的实际种数。
- **专业术语**：算术幻觉（Arithmetic Hallucination）；脏历史上下文污染（Context Pollution）。
- **根因**：让模型自己数批次，它会把行数当成种数。历史里的失败句和上次截断的 JSON 再送回去，会把这一问的上下文带偏。
- **标准解法与本项目落点**：种数、批数、个数、到期分组和按品名合计由 `core` 先算好，写进提示词。落点：`ShelfDigest.kt`、`ShelfPrompt.kt`。历史里「这次没有答上来」「这一问没有回来」「先到右上角的设置」以及未闭合的 `{"say"` 不再送回模型。整句确认和盘点漏大类，见下一条。

### 回一声「好」也要等 8 秒，盘点还漏了大类

- **现象**：只回「好」，思考约 8 秒，思维链大约 1611 字，气泡才落下一个字。另一问盘点只给一行总数，不写每种是什么。确认句也被规则卡住，转了半天不像人话。
- **专业术语**：工作流先于代理（Workflows before Agents）；零意图快通道（Fast Path）；前缀缓存（Prefix Cache）；XML 分节隔离。OpenAI、Anthropic、Gemini、DeepSeek 的对话应用都把确定性步骤留在代码里。
- **根因**：确认句没有本地短路，模型把额度花在思维链上。种数和大类让模型现数，就会漏行、把批数说成种数。系统说明和当天货架混在一条提示里，前缀缓存用不满，指令也容易被数据带跑。
- **标准解法与本项目落点**：整句「好」「收到」「谢谢」在 `ChatQuickReply.kt` 本地秒回，句子里多了别的意思仍走模型。在架页和小期共用 `ShelfDigest.kt` 的预计算。`ShelfPrompt.kt` 的系统说明保持静态，货架、历史和问题放进动态 XML，请求体在 `ArkTalkBody.kt`。思考烧空只对这一问关掉思考再试一次，不永久拉黑模型。半截 JSON 只展示已经写出的正文。落点还有 `ArkLabelReader.kt`、`ReplyFormat.kt`。2026-12-20 的手测包含确认词秒回，以及大约 1.3～3 秒的结构化回答。下面两张是改之前的手机画面。

| 确认句想了很久 | 盘点只有一行总数 |
| --- | --- |
| <img src="screenshots/pitfalls/chat-slow-ack-0253.jpg" width="260" alt="思考约 8 秒后只回复好"> | <img src="screenshots/pitfalls/chat-inventory-before-0253.jpg" width="260" alt="盘点只给出一行总数"> |

<img src="diagrams/llm-harness-pipeline.svg" width="720" alt="小期五段链路：快通道、预计算、静态系统说明、降级、排版">

### 查临期或下架时，卡片混进更晚的同品名

- **现象**：问快到期或刚下架的货，卡片里出现同一品名、但到期日更晚的批次。
- **专业术语**：实体消歧（Entity Disambiguation）；后置确定性过滤（Post-Filtering）；短编号映射（Short ID Mapping），用来避免模型编造 UUID。
- **根因**：模型按品名召回，不按日期收窄。完整 UUID 也容易被模型写错。
- **标准解法与本项目落点**：问到期、过期、临期或下架时，`ShelfCards.kt` 去掉更晚的批次。模型没给 show、回答里写了具体日期时，再按那个日期收窄；架上没有那一天就返回空列表，不再退回其他日期的同品名。只含下架动作的回合不挂卡片。批次在提示词里用短编号，`ShelfCodes.kt` 再映射回真实 id。

### 流式界面卡顿，以及换模型就 HTTP 400

- **现象**：思考字往外蹦的时候列表一顿一顿。换一个模型或换一套餐地址后，请求直接 400，下一问还是 400。断过一次网之后，思考也被永久关掉。
- **专业术语**：流式节流（Throttling）；按端点和模型缓存降级能力（Capability Cache，键是 `(endpoint, model)`）。
- **根因**：每个 SSE 增量都重组界面，会把主线程打满。有的模型不接受思考强度或思考字段，服务端回 400。若把断网（拿不到 HTTP 状态）也记成「这个模型不会思考」，下次即使网络好了也不再开思考。
- **标准解法与本项目落点**：界面向上送字的间隔约 70ms，最后一帧强制送出。落点：`ArkStream.kt`。降级旗标按 `端点|模型` 放在 `ArkCapability.kt`。HTTP 400 才记住「跳过思考强度」「关掉思考」或「彻底省略 `thinking` 字段（`skipThinkingField`）」，避免切到严格校验 schema 的 OpenAI 兼容端时聊天必挂 400。状态码 0 的断网会重试一次，不写入永久旗标。拍照路径若「关思考」也被拒绝，另记 `skipThinkingOff`，见 `ArkLabelReader.kt`、`ArkTalkBody.kt`。空正文的那一次自救重试不走这张永久表。另外，本地确认快通道会检查上一轮助手是否发问，避免把多轮追问里的「好 / 可以」误拦截（`ChatQuickReply.kt`、`ShelfTalk.kt`）；聊天加载锁与主业务拆开并支持停止生成（`ChatFlow.kt`、`AssistantScreen.kt`）。v0.2.58 已补单测与构建，真机未核实。

## 三、Android 闹钟、锁屏唤醒与国产 ROM 保活（小米 / OPPO）

### 只有一条安静通知，不响、不震、锁屏也不亮

- **现象**：到点了，通知栏有一条消息，没有铃声，没有震动，锁屏仍是黑的。
- **专业术语**：通知渠道不可变（`NotificationChannel`，声音和震动一旦建好就不能改，要换就用新的渠道 id）；前台服务（`ForegroundService`，类型 `mediaPlayback`）；闹钟音频（`MediaPlayer`，`USAGE_ALARM`）；震动脉冲（`Vibrator`）；全屏意图（Full-Screen Intent）；锁屏显示与点亮屏幕（`showWhenLocked`、`turnScreenOn`）。
- **根因**：渠道在第一次创建时冻结了声音和震动。后来改同一 id，系统仍用旧设置，所以通知是静的。只发一条普通通知，也不会把锁屏点亮。
- **标准解法与本项目落点**：渠道 `due-ring-v2` 把声音和震动留空，定义在 `AlarmNotice.kt`。循环响铃和震动由 `AlarmRingService.kt` 拉起，真正播放在 `AlarmPlayer.kt`（`USAGE_ALARM` 和震动脉冲）。服务类型在 `AndroidManifest.xml` 里是 `mediaPlayback`。锁屏页是 `AlarmActivity.kt`，清单和代码都打开了锁屏显示和点亮屏幕。服务拉不起来时改发高优先级通知，渠道 id 以 `due-ring-fallback-` 开头，这一条自带系统铃声和全屏意图。排程入口在 `ShopAlarms.kt`。多日后台锁屏响铃压测仍未单独专项压测。

### 整点闹铃漏响，或在一秒里反复重排

- **现象**：正好整点的那一批有时不响。有时日志里同一秒内反复重排下一次闹钟。
- **专业术语**：字符串时间比较的边界精度；`Instant` 分区。
- **根因**：用字符串比 `Instant.toString()` 时，毫秒和结尾的 `Z` 会让「刚刚到点」和「还差不到一秒」排序错位。差一毫秒就可能漏掉，或在边界上来回重排。
- **标准解法与本项目落点**：SQL 先把上界放宽 2 秒查出候选（`ReminderWindow.sqlUpper`），再由 `ReminderWindow.partition` 用 `Instant` 分成已到和下一响。落点：`ReminderWindow.kt`、`SqliteBatchStore.kt`。

### 小米澎湃 OS / OPPO ColorOS 把后台杀掉，或权限被拦

- **现象**：设置里看起来开了通知，锁屏仍不出现闹钟。测试按钮点了没反应，或跳进厂商页面就失败。
- **专业术语**：精确闹钟（`SCHEDULE_EXACT_ALARM`）；Android 14 起的全屏意图权限（`USE_FULL_SCREEN_INTENT`）；电池优化白名单；厂商自启动与后台限制。
- **根因**：精确闹钟、全屏意图、电池无限制、自启动是四套开关。国产系统还会再拦一层后台。只申请标准通知权限不够。
- **标准解法与本项目落点**：设置页先自检通知、精确闹钟、全屏意图和电池。可以 5 秒后试响一次，测试闹钟不读写账本，令牌只领一次。步骤文案在 `AlarmGuide.kt`（`core`），自检和按钮在 `AlarmCheckCard.kt`，系统设置跳转在 `AlarmPermission.kt`。小米权限页、自启动页和 OPPO 后台页打不开时，回到应用详情。落点：`AlarmVendor.kt`。厂商页面是否都能打开，仍待专项核实。

## 四、本地数据安全、SQLite 保护与跨机一键迁移（`.loaf`）

### 覆盖安装旧包后一打开就崩溃

- **现象**：装回更旧的安装包，应用打不开，日志里是数据库降级失败。
- **专业术语**：SQLite 架构降级（`onDowngrade`）。`SQLiteOpenHelper` 默认遇到「库版本高于代码版本」会抛错。
- **根因**：把数据库版本升到 6 之后，旧包仍只认识 5，一打开就走降级并崩溃。没有降级脚本时，升上去就回不来。
- **标准解法与本项目落点**：数据库版本停在 5，不升到 6。`onUpgrade` 只加列。高于 5 又没有迁移脚本时直接抛错，不删表。`onConfigure` 打开 WAL。`onOpen` 用 `CREATE INDEX IF NOT EXISTS` 补四条索引，这样不靠升版本也能补上索引。落点：`SqliteSchema.kt`。数据库替换和下架原因、手动分类、聊天记录统一走 `FileBackup.replaceAtomic`（`.tmp` + `fsync` + `.old` 回滚），损坏隔离按时间戳生成 `.bad.<ts>`（留最近 3 份）防二次变砖。`LedgerFiles` 导出与自动备份均加 `withExclusiveLock`，导入校验 `user_version` 在 1..5 与解压大小上限，恢复挂 `viewModelScope` 抗旋转并清空旧缩略图与内存图缓存。`BootReceiver` 补监听覆盖升级、改时区和精确闹钟权限变更重排闹钟。`AndroidLog` 写盘全包容错，`LoafApp` 未捕获异常同步落盘。落点：`FileBackup.kt`、`LedgerFiles.kt`、`LedgerDesk.kt`、`PhotoThumb.kt`、`ReminderReceiver.kt`、`AndroidLog.kt`、`LoafApp.kt`。2027-01-01 店主已在 OPPO 真机确认 v0.2.58 无问题；手机上从 1 升到 5、以及覆盖装回旧包，都还没有单独验过。

### 恢复时认错格式、照片路径失效、和闹钟抢同一份库

- **现象**：把一份不是账本的文件选进来会闪退，或恢复后照片全空。恢复进行到一半，闹钟也在读写同一份数据库。
- **专业术语**：文件头魔数（Magic Bytes，本地 zip 头是 `PK\x03\x04`，空 zip 头是 `PK\x05\x06`）；互斥锁（`withExclusiveLock`）；跨机路径重写（`PhotoPathRebase`）；恢复前安全副本（`before-restore-*.db`）。
- **根因**：按文件名后缀判断会把改过名的压缩包认错。照片在库里存的是上一台手机的绝对路径。恢复和闹铃若同时打开连接，会撞上 WAL。
- **标准解法与本项目落点**：是不是压缩包只看前 4 字节，不看后缀。落点：`BackupFormat.kt`。换上的全过程在 `SqliteBatchStore.withExclusiveLock` 里：关连接、删 wal/shm、原子覆盖、拷照片、把三条照片路径重写到本机 `files/photos/`。失败则换回恢复前那份。落点：`LedgerFiles.kt`、`PhotoPathRebase.kt`。坏包返回「读不出」，不抛到界面。读文件头、预览和完整性检查里，打不开的文件会落到「读不出」或 false；这些分支是有意的，不要改成静默当成成功，也不要扩成吞掉别的错误。

### 微信把 `.zip` 当压缩包预览，大包传不动

- **现象**：导出的 zip 在 OPPO 或微信里被当成压缩包打开，只能预览，进不了留期。店主曾遇到一份大约 142 MB 的包发不出去。这个体积没有在仓库里复测。
- **专业术语**：专属后缀 `.loaf`（内容仍是标准 ZIP，向后兼容旧的 `.zip` 和本机 `.db`，识别仍看文件头）；`FileProvider`；`ACTION_SEND` 分享；`ACTION_VIEW` / `ACTION_SEND` 接收；`singleTop` 与 `onNewIntent`。
- **根因**：系统按后缀把 `.zip` 交给解压预览。包里若塞进全部历史原图，体积会大到微信传不动。分享用的临时文件若在对方还没读完时就删掉，对方打开的是空文件。
- **标准解法与本项目落点**：导出文件名是 `loaf-ledger-日期.loaf`。设置里可以分享到微信或文件传输助手，也可以另存到本机。分享用的临时文件留到下一次分享前再清。另一台手机点开后，留期预览在架批次数，确认才换上。活动是 `singleTop`，已在前台时走 `onNewIntent`。清单里的接收入口写在 `AndroidManifest.xml`。落点还有 `LedgerBackupCard.kt`、`IncomingBackup.kt`、`LedgerFiles.kt`。包里只有仍被批次引用的照片、数据库和已有的 `pull-reasons.json`。不含 `files/chats/sessions.json`，不含 DataStore 里的火山引擎密钥。单张超过 512 KB 的，只把写进压缩包的那一份按长边 1600、JPEG 质量 82 重压；解码失败就改写磁盘上的原字节，并记 `ledger_photo_fallback`（只记异常类名）。本机 `files/photos/` 不删也不改。压缩级别是 `Deflater.BEST_SPEED`。读取和恢复各有不能点掉的进度句，拷贝缓冲 64 KB。下架原因写回失败只记 `pull_reason_failed`，不回滚已经换上的账本。2026-12-20 确认了瘦身分享。完整换机演练和瘦身之后的字节数仍未核实。0.2.57 起，包里在 `pull-reasons.json` 旁边可以再带 `product-kinds.json`。文件不存在就跳过，旧包没有这一项时不删本机那份。

<img src="diagrams/backup-slim-flow.svg" width="720" alt="打包引用照片和旁路 JSON，恢复前快照、互斥锁和路径重定">

## 五、性能优化与图片处理

### 拍照入库慢，大图把内存打满

- **现象**：拍完正面要等很久才进核对页。连续看很多商品时应用变慢，大图解码时内存尖峰。
- **专业术语**：EXIF 方向旋正；主图与缩略图双轨；最近最少使用缓存（LRU）；条码解码快路径；月历一次遍历后的当天快照（查当天是 O(1)）；品牌前缀索引。
- **根因**：按相机原始像素整图解码，又在主线程上等品名识别结束，入库就会卡住。月历若每天都重扫全部批次，滑动月份会重复做同一份工作。品牌若两两比较品名，商品一多就会慢。
- **标准解法与本项目落点**：入库主图长边不超过 1600、JPEG 质量 82，同名再写一张长边不超过 256 的缩略图。方向在 `PhotoFiles.kt` 读取，旋转在 `PhotoBitmap.kt`。列表优先读缩略图，缓存是 LRU。落点：`PhotoThumb.kt`。条码先按长边 960 解，解不出再按 1600。落点：`BarcodeImage.kt`。正面品名在后台认，界面先去拍日期，两路都回来再进核对页。落点：`CaptureFlow.kt`。月历一次遍历建成按天的表。落点：`MonthBoard.kt`。品牌用共享前缀索引，同一个名字单独出现不算品牌。落点：`ShelfKinds.kt`。打进 `.loaf` 的重压只影响压缩包里的那一份，不改本机原图，见第四节。

### 括号口味抢走分类，杏仁露掉进「其他」

- **现象**：「桃李巧乐角面包（巧克力味）」被分进零食。货架上的「纯珍杏仁露」进了「其他」，商品详情里也没有地方改这一品名的大类。
- **专业术语**：关键词最长匹配（Longest Keyword Match）；去括号后再匹配；手动覆盖（Manual Override）；零迁移旁路文件（Sidecar JSON）。
- **根因**：括号里的「巧克力」比「面包」更像零食关键词，主品名被口味抢走。词库盖不住每一种瓶装饮。只靠自动分类，店主无法纠正，在架筛选和小期统计会一起错。
- **标准解法与本项目落点**：`ShelfKinds.kt` 先去掉括号里的口味，再用原名兜底；饮品词补上杏仁露、农夫山泉、养乐多等，沐浴露、花露水、护发素、洗手液仍留在日化。自动结果不够时，详情页和核对入库页同一张 `ProductKindSheet.kt`，点一下就生效。覆盖写在 `files/product-kinds.json`（`ProductKindFile.kt`），不升数据库版本。在架、小期和 `.loaf` 读同一份。改名时键跟着走。小期改名之后 `LedgerModel.refresh` 会重新加载这份缓存。点「恢复自动」才去掉覆盖。2026-12-20 店主看过「纯珍杏仁露」归到饮品，以及手动改分类。下图是改之前，它还在「其他」里。

<img src="screenshots/pitfalls/category-other-before-0257.jpg" width="260" alt="纯珍杏仁露被分在其他，没有改分类的入口">

## 六、工程纪律、可观测性与 Vibe Coding 防翻车

### 报错带了编号，日志里却找不到

- **现象**：气泡上有一串编号，设置里导出的日志对不上，或者根本没有这一条。
- **专业术语**：全链路请求号（`request_id`）；禁止静默返回；空正文事件 `agent_empty`；日志脱敏；按天滚动。
- **根因**：失败若直接 `return` 而不写日志，编号只活在界面上。空的 `catch` 会把异常吃掉。日志若写下密钥、正文、思维链、品名或条码，导出文件就不能拿去问人。
- **标准解法与本项目落点**：助手正文为空时必须记 `agent_empty`，带 `finish_reason`、思维链字数、档位和耗时，不记正文和思维链。落点：`ShelfTalk.kt`。字段顺序和禁止项在 `ARCHITECTURE.md` 的日志节。文件写到 `files/logs/loaf-ledger-YYYY-MM-DD.log`，Logcat 标签 `LoafLedger`。只留今天和昨天，过期文件名由 `LogRetention.kt` 算出（`keepDays = 2`）。单日超过 512 KB 时截断，留下尾部最近 256 KB 的完整行，这一刀在 `AndroidLog.kt`，不在 `LogRetention.kt`。导出昨天加今天的入口在 `PhoneLogs.kt`。设置页可以导出。新代码不要加空 `catch`。已有的「读不出就返回 false / 读不出」只服务于坏备份，见第四节，不要扩到别的失败上。

### AI 改坏分层，或没跑就说做完

- **现象**：一次改动把数据库调用写进了界面，或新增了 `utils` / `helpers`。对话里说「已经在真机上过了」，仓库里没有那次手测的记录。
- **专业术语**：架构测试（`ArchitectureTest`）；诚实门禁（没在手机上点过的流程写「未核实」）；分支保护与密钥推送保护。
- **根因**：只靠文档提醒挡不住越层引用和超长文件。把未跑的检查写成通过，下一次会在错误的前提下继续改。
- **标准解法与本项目落点**：`ArchitectureTest.kt` 走查全部 Kotlin 文件（跳过构建目录）：单文件不超过 400 行，禁止 `utils` / `helpers`，界面不打开数据库、不发网络请求，`core` 不引用 Android。协作禁令在 `RULES.md`，开工路由在 `AGENTS.md`。`main` 只经 PR 合入，必需检查是 GitHub Actions 的 `core`（`:core:test`）。禁止强推和删除 `main`。密钥推送保护已开。没跑过的真机项保持「未核实」。任一强制项没有证据，不把这一轮写成完成。

## 七、再遇到问题时的 5 步标准排障与提问模板

按这个闭环做，避免一上来就改代码：

1. 留下现场：截图，加上从哪个页面、点了什么、看到哪句原文。软键盘、抽屉和闹钟要记下锁屏是否亮着、字号是否放大。
2. 设置页导出日志。用气泡或提示里的编号搜 `request_id`。看停在 `agent_empty`、`agent_failed`、`agent_retry`、`ledger_backup_failed` 还是 `reminder_failed`。日志里不应出现密钥、正文、思维链、品名和条码。
3. 用本文的术语给现象起名，并点出对应的源码文件。先对照 `CHANGELOG.md` 里 0.2.33～0.2.57 是否已经修过同一件事。
4. 让 AI 先写出日志里的证据和根因假设，再改代码。修过的行为要补一条回归测试。没有日志时，先补那条日志，再修。
5. 覆盖安装到真机上看一遍，确认旧账本还在。通过后再走功能分支、PR、等 `core` 通过、合入 `main`。不要直接推 `main`。不要把 `apk/loaf-ledger.apk` 和 `gradle/gradle-daemon-jvm.properties` 放进提交。

可复制给 AI 的提问：

```text
留期（loaf-ledger，已发布 v0.2.57）遇到一个问题。请先读 AGENTS.md、docs/pitfalls.md 里对应的那一条、以及 CHANGELOG.md 的 0.2.33～0.2.57。不要先改代码。

现象（手机上看到的原文）：
操作步骤：
页面：
request_id：
日志里相关事件名和字段（不要贴密钥、正文、思维链、品名、条码）：

请按这个顺序回答：
1. 这是 pitfalls 手册里的哪一条，术语用中英各写一遍。
2. 日志证据支持哪个根因。证据不够就写还缺哪一条日志。
3. 准备改哪个文件，为什么不改 SqliteSchema.kt 的数据库版本，为什么不加 utils。
4. 回归测试放在哪。没在真机上点过的部分写成「未核实」。
```

## 和别的文档怎么分工

| 想知道 | 去读 |
| --- | --- |
| 开工先读什么、命令和退出码 | `AGENTS.md` |
| 店主怎么点 | `docs/manual.md` |
| 分层、端口、日志事件表 | `ARCHITECTURE.md` |
| 每一版改了什么 | `CHANGELOG.md` |
| 这次为什么会错、下次怎么说 | 本文件 |
| 新项目开工前先对哪几条 | `docs/new-project-checklist.md` |
