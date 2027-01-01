# loaf-ledger

[中文](README.md) · English

A local Android ledger for one shop. The launcher name is 留期. This tree is v0.2.58 (versionCode 60). The lowest Android version stays 24. `java.time` comes from desugar_jdk_libs 2.1.5.

The owner keeps on-shelf goods on one phone. Stock-in starts with a barcode photo. A new barcode also needs a front photo and a date photo. After a check, the batch is written to SQLite on that phone. A known barcode keeps the stored name. The home-screen name is 留期.

The license is MIT. The repository is public. The install package contains no key.

The code is in [`core`](core/) and [`app`](app/). The docs start at [`AGENTS.md`](AGENTS.md). The package is [loaf-ledger.apk](https://github.com/wisdom-km/loaf-ledger/releases/download/v0.2.57/loaf-ledger.apk). How to use the app is in the [manual](docs/manual.md). The skills used on this project are in [Skills](docs/skills.md), from [agent-skills](https://github.com/wisdom-km/agent-skills). The Vibe Coding technical route is in [the technical route](docs/vibe-coding.md). Real-device pitfalls are in [Troubleshooting & Pitfalls](docs/pitfalls.md). The pre-code checklist is in [New project checklist](docs/new-project-checklist.md). Both notes are in Chinese.

```mermaid
flowchart TD
  owner[Owner]
  app[留期 on one phone]
  owner --> app
  app --> shelf[Shelf]
  app --> cal[Calendar]
  app --> qi[小期]
  shelf --> book[Ledger on this phone]
  cal --> book
  qi --> book
```

The picture above is the three places the owner can go. Stock-in, alarms, and the layer diagram are in the manual and the technical route. Both of those notes are in Chinese. GitHub draws the diagram from the Mermaid block in the Markdown.

## Install

The published debug package is on [Releases](https://github.com/wisdom-km/loaf-ledger/releases/tag/v0.2.57), file name `loaf-ledger.apk`. The local build on this branch is v0.2.58 (versionCode 60), 14,964,544 bytes, sha256 `87a3722b8099d70c99059a3214ec8f5b9ca753f022c88184148b13400dc2d875` (unverified on a physical phone yet). The latest published release is v0.2.57 (versionCode 59), 14,948,032 bytes, sha256 `089e6fde06695804fe4e9d9caf65591786e22b87d411cd9c41a3fa83e8474186`. On a phone that already has the app, install over it. Do not uninstall. Uninstalling clears the ledger on that phone. The package is not in Git. On 2026-12-20 the owner overlay-installed through 0.2.57 on an OPPO phone and checked answer speed, the keyboard hiding after send, the instant scroll, the 16dp bubbles, the slimmer `.loaf` share, the washed calendar, the kept draft, the instant acknowledgements, the structured replies, drink classification for 纯珍杏仁露, and manual categories. A multi-day lock-screen soak, a full two-phone restore, and a database downgrade from 5 back through 1 are still not separate drills. The previous release v0.2.53 is 14,915,268 bytes, sha256 `87abcc5a9e8b2598b90d766a2346c15fe5aca6c0b8d2888a347a805fca1c20cc`. v0.2.48 is 14,882,056 bytes, sha256 `a2f7f6c702d9cbdde183dbb63c9f5251072ea1f36fece4b7f1dda914d3065059`.

## Screens

The five pictures in the first two rows are from the owner's OPPO phone on 2026-12-20, running v0.2.57. The two alarm pictures are still the 2026-12-16 device test. They were not reshot.

| Shelf home | Categories and brands | Washed month |
| --- | --- | --- |
| <img src="docs/screenshots/shelf-home.jpg" width="240" alt="Shelf home, centered 留期, 13 bakery kinds"> | <img src="docs/screenshots/shelf-categories.jpg" width="240" alt="Two-column category and brand sheet"> | <img src="docs/screenshots/calendar-month.jpg" width="240" alt="Washed calendar and today's reminders"> |

The shelf home centers 留期. The top left says 在架共 33 件. The top right is 已下架. Under that is a compact search field. 烘焙面包 shows 13 kinds. Each card has a slim stepper. A floating 拍照入库 capsule sits at the bottom right.

The category picture is that day's two-column sheet of kinds and brands. 纯珍杏仁露 is still in the pre-change grouping in the photo. 0.2.57 now classifies it as 饮品乳品, and the product page and the check-in page can set a category by hand or restore the automatic one.

The month uses washed color blocks, a capsule legend, and a 今天要提醒 list underneath. A row in that list can pull the batch off the shelf.

| 小期, ordered plan | 小期, line-by-line due list |
| --- | --- |
| <img src="docs/screenshots/assistant-plan.jpg" width="240" alt="Ordered steps, true bold, and tappable goods cards"> | <img src="docs/screenshots/assistant-due.jpg" width="240" alt="Line-by-line due list, true bold, and three cards"> |

The ordered plan appears in about 2 seconds: true bold, an apricot note bar, and tappable goods cards. The due list uses the same bold and note bar, with 3 cards under it.

| Full-screen test alarm (2026-12-16) | Stop from the shade (2026-12-16) |
| --- | --- |
| <img src="docs/screenshots/alarm-screen.jpg" width="240" alt="2026-12-16 full-screen test alarm"> | <img src="docs/screenshots/alarm-notification.jpg" width="240" alt="2026-12-16 stop control in the notification shade"> |

These two are from the 2026-12-16 device test. The full-screen title is 留期 · 测试闹钟. The clock reads 17:20. The shade shows a cinnabar 停止响铃 on the right. The rest of that picture is the phone's own control center.

## In this version

- The dock is a warm camel bar: 在架, 日历, 小期. Shelf and calendar keep the same outline when selected. The 小期 field sends from the keyboard Send key. Secondary pages can show a back button. It is on by default. One swipe from either screen edge, or the system back key, still goes up one level.
- Settings sit at the top right of 小期, in four groups: alarms, ledger backup, recognition and 小期, and diagnostic logs. The default reminder clock applies only to newly stocked goods. Alarm permissions can be checked, and 测试闹钟（5 秒后响） is there. The ledger can share one `.loaf`, open that file on another phone, or roll back from a local snapshot. The Volcengine Ark address, model id, and key collapse once they are filled, and the connection can be tested. The thinking gear and bubble colors save on tap. Diagnostic logs can be opened and can export yesterday and today.
- The first launch asks for notifications. Exact alarms, the lock-screen full-screen page, and unrestricted battery are checked in settings. An item that is already allowed can still open the matching system page.
- Stock-in starts with a barcode, from the camera or the album. There is no stock-in without a barcode. A match only needs a date photo and keeps the stored name. A new barcode also needs a front photo and a date photo. After the front photo, the date photo can start while the name is recognized in the background. A typed date may be `20261217` or `2026-12-17`. If the same barcode is already on the shelf for that day, the count can be added or a new batch can be opened. A partial read says which field was missed. That page shows no internal id. A photo on the check page can be opened larger, and typed values are still there on return.
- The shelf shows, in order, goods to pull today (expiry today or tomorrow), watch tomorrow, within three days, then later. A batch appears in one band only. The search field is compact. 已下架 matches its height and does not show a count. It opens recent removals, which can be cleared. A cleared removal cannot be put back. On-shelf goods and photos stay. Seven kinds can filter the shelf. A manual override is checked first. Without one, a parenthetical flavor is stripped before the keyword match, and the drink list includes common bottled drinks. 分类 opens a two-column sheet over the whole screen. The product page and the check-in page can set a category in one tap, or restore the automatic kind. The override lives in `files/product-kinds.json`, outside the database. A rename moves the key, and `.loaf` carries the file. A repeated brand can filter too, and a second tap clears it. A chip says how many kinds it has. A card has minus, count, and plus on the left, and pull-off on the right. Shelf notices float at the bottom and leave after two seconds. Search, kinds, and cards had a short phone check on 2026-12-15 in 0.2.38. Similar names that are not the same barcode stay separate, such as 草莓蛋糕 and 蛋糕. A mistaken pull-off can be restored from recent removals.
- The same name can take another batch and reuse the photo. Expiry and count can change, and the front or date photo can be retaken. Moving onto a day that already has that goods adds the count to that day. 改名 sits beside the name. Every batch of that barcode follows the new name.
- Minus one and pull-off both ask first. Minus on the last unit says the batch will leave the shelf. A removed batch is not reminded again. The barcode stays, so the next scan reuses the name and the front photo.
- Each batch has its own reminder, by default the day before expiry. If the clock was never changed, that is 21:00. Each batch can have its own sound and vibration. The calendar uses washed blocks: overdue, expiry, and reminder each have a light fill, with a capsule legend under the month. When today is selected, 今天要提醒 lists the batches to handle, and a row there can pull one off with the same confirm copy as the shelf. At the time, a full-screen alarm lights the phone, rings in a loop, and keeps vibrating. The copy is the name plus how many need to leave the shelf. 知道了（停止响铃） stops it. The stop control on the notification and on the lock screen is a warm cinnabar capsule. A dark notification uses light text. When another ring is still allowed, it can come back after a few minutes. If nobody answers for 60 seconds, it stops. It also rings while the app is open. If the system blocks notifications, the log says `reminder_blocked`. Do Not Disturb may mute the sound. Settings can run 测试闹钟（5 秒后响） and lists the pages to open on Xiaomi or OPPO. While the screen is on, the alarm page opens again, with a banner that says the alarm is ringing. The test alarm is raised once and does not post a missed notice when it times out. A later ring uses a system alarm. Selling the last unit also lands in recent removals. A multi-day lock-screen soak and the vendor pages are still unverified. After a full exit, goods whose reminder day is today or earlier and that are still on the shelf open 今天要下架的商品. Each row has the name, expiry, and count. The name opens that goods, and the row can pull it off. A reminder later the same day is listed too. Returning from another app does not open it again. If the owner is already in the app when the clock hits, it still opens. Notifications still go out at their own times. 知道了 dismisses that list once.
- Photos swipe sideways and pinch to zoom. The photo that was tapped is the one shown first.
- 小期 is only on the dock. Text can change one batch's reminder, count, expiry, or name, add another expiry for a name already on the shelf, or change how many days count as soon. One sentence can change both the reminder and the count. A blank clock means the day before expiry. Several batches of one name need a day. Goods that were never photographed still need a photo to enter. A whole-sentence acknowledgement is answered at once by `ChatQuickReply`, with no model call. Changing how many days count as soon is still saved before the model. Other questions go to the model. An unsent draft stays when the owner leaves the page. Sending hides the keyboard and scrolls to the bottom at once. The prompt uses the same `ShelfDigest` the shelf already computed. The request is a static system message plus a dynamic XML user message. A question about what is expiring names the goods and the count, and attaches cards that can be opened. A later batch of the same name is not mixed into those cards. After a pull-off, the reply is text only and does not attach other dates of that name. A before-or-after day is compared on the expiry date. The thought streams, with a second count. Settings offer 最低, 中档, and 高档, and the default is 最低. The thought sits inside the same 16dp bubble. Once the answer starts, it collapses to 已思考 and opens again only on tap. `ReplyFormat` lays the answer out as true bold, headings, line-by-line lists, ordered steps, and an apricot note bar. More than four goods cards start collapsed. A real change is still applied by the program. A question alone does not re-arm the alarm. Bubble colors are chosen in settings and save on tap. Chats live in `files/chats/sessions.json` on the phone, outside the ledger. Opening the app again restores the last chat. The top right can start a new chat, or open and delete history from a sheet that matches the category sheet. At most 30 chats are kept, and 60 messages in each.
- Settings can export a ledger backup named with the day's date, restore a backup, or pick a local snapshot and confirm the swap. The export is a `.loaf`: the database, photos that a batch still references, `pull-reasons.json`, and `product-kinds.json`. It does not include chats, the Volcengine key, or the thumbnails. A photo over 512 KB is recompressed only inside the package, long edge 1600 and JPEG 82. The original on the phone is left as it is. The current ledger is copied aside before the swap. A cover install on 2026-12-15 kept the old ledger. A full phone-to-phone restore drill is still unverified.
- Logs use the Logcat tag `LoafLedger` and a daily file under `files/logs/`. Only today and yesterday are kept. Settings collapse the latest 3 lines, and can open or export those two days. Logs do not contain the key, product names, or barcode digits.

## Not in this version

- Writing into the phone's own calendar
- Accounts, cloud sync, checkout, or more than one shop

Those stay in later milestones in `PRD.md`. Cloud sync and the system calendar remain ports. This version does not connect them.

## Open in Android Studio

Open the folder `D:\loaf-ledger` in Android Studio. The SDK on this machine is `D:\DevAndroidSdk`. The JDK is Android Studio's JBR. On this computer that is `D:\Andiord\jbr`.

`local.properties` stays on the machine and is not in Git. On another computer, Android Studio writes `sdk.dir` itself.

## Commands

From the project root:

```powershell
$env:JAVA_HOME = "D:\Andiord\jbr"
.\gradlew.bat :core:test
.\gradlew.bat :app:assembleDebug
```

`:core:test` does not need a phone. The debug package is `app/build/outputs/apk/debug/app-debug.apk`.

The latest exit codes are in the command table in `AGENTS.md`.

## Keys

The three settings fields use the three names in `.env.example` at the repo root. The app does not read `.env`. Do not put a real key in that file, and do not bake one into the APK.

The pay-as-you-go address `https://ark.cn-beijing.volces.com/api/v3` and the plan address `https://ark.cn-beijing.volces.com/api/plan/v3` must not be mixed, and their keys must not be mixed. The app does not pick one for you.

## Docs

People changing the code start at `AGENTS.md`. The product is `PRD.md`, the structure is `ARCHITECTURE.md`, and the collaboration bans are `RULES.md`.

How to use the app is in the [manual](docs/manual.md). The skills are in [Skills](docs/skills.md), from [agent-skills](https://github.com/wisdom-km/agent-skills). The layers and the Vibe Coding technical route are in [the technical route](docs/vibe-coding.md). Symptoms, terms, and the source files that hold each fix are in [Troubleshooting & Pitfalls](docs/pitfalls.md). The checklist to run before the first line of a new project is in [New project checklist](docs/new-project-checklist.md). Those notes are in Chinese, with a short English abstract at the top.
