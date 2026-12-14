# loaf-ledger

A local Android ledger for one shop. The launcher name is 留期. Version 0.2.17.

店主用一台手机记下在架商品。入库先拍条码，新条码再拍正面和日期，核对后记进这台手机的 SQLite。同一条码用原来的品名。桌面上的名字是「留期」。

许可证是 MIT。仓库公开。安装包里没有密钥。

## 安装

调试包挂在 [Releases](https://github.com/wisdom-km/loaf-ledger/releases)，文件名 `loaf-ledger.apk`。在已经装过的手机上覆盖安装。不要卸载，卸载会清掉这台手机上的账。

## 这一版有什么

- 底栏是「在架」「日历」「助手」。没有应用内的返回。从屏幕左缘或右缘滑一次，或按系统返回，回到上一层。
- 设置在助手页右上角，只填火山方舟的地址、模型 ID 和密钥，可以关闭深度思考，也可以测试连通。设置里不再改铃声和默认钟点。
- 第一次打开会申请通知。准时提醒要在系统页里允许一次。允许之后，应用里不再放这个按钮。还没允许时，按钮在设置里。
- 入库先拍条码，也可以从相册选。没有条码不能入库。对上了只再拍日期，并沿用原来的品名。没录过再拍正面和日期。手填日期可以写 `20261217` 或 `2026-12-17`。同一条码、同一天已经在架上时，可以选择加上去，或另开一批。没认全时，核对页写明哪一项没认出来，这一页不显示编号。
- 在架按已过期、今天到期、快要过期、未过期分组。默认 3 天内算快要过期。样子相近但不是同一条码的名字不会并成一个，例如草莓蛋糕和蛋糕。
- 同一品名可以再记一批，沿用已有照片。也可以改到期日和个数。改到架上已有的那一天，个数加到那一天。品名右边有「改名」。同一条码的每一批跟着改。
- 减一个可以减到卖完。下架之后不再提醒。
- 每一批自己有提醒，默认是到期前一天。没改过钟点时是 21:00。每一批可以单独改铃声和振动。日历上，到期是实心名字，提醒是空心的「铃」。提醒那天写要下架几个，并标出到期日和录入时间。到点的通知写成「品名，3 个需要下架」。
- 照片可以左右滑动切换，双指放大。点哪一张，就先看哪一张。
- 助手只在底栏。文字可以改某一批的提醒或个数，也可以改几天内算快要过期。助手不能入库。
- 日志在 Logcat 标签 `LoafLedger`，也写在 `files/logs/loaf-ledger.log`。设置页能看最近 3 条，也可以导出。日志不写密钥、品名和条码数字。

## 这一版还没有

- 把账本导出成文件，再导入另一台手机
- 写入手机自带日历
- 账号、云同步、收银、多店

这些写在 `PRD.md` 的后面里程碑里。云同步和系统日历只留端口，这一版不接。

## 在 Android Studio 里打开

用 Android Studio 打开文件夹 `D:\loaf-ledger`。本机 SDK 在 `D:\DevAndroidSdk`，JDK 用 Android Studio 自带的 JBR。这台电脑上是 `D:\Andiord\jbr`。

`local.properties` 只在本机，不进 Git。换一台电脑时，Android Studio 会自己写 `sdk.dir`。

## 命令

在项目根目录：

```powershell
$env:JAVA_HOME = "D:\Andiord\jbr"
.\gradlew.bat :core:test
.\gradlew.bat :app:assembleDebug
```

`:core:test` 不需要手机。调试包在 `app/build/outputs/apk/debug/app-debug.apk`。

退出码以最近一次实跑为准，写在 `AGENTS.md` 的命令表里。

## 密钥

设置页的三个空，对应仓库根目录 `.env.example` 的三个名字。应用不读 `.env`。不要把真密钥写进这个文件，也不要打进 APK。

按量地址 `https://ark.cn-beijing.volces.com/api/v3` 和套餐地址 `https://ark.cn-beijing.volces.com/api/plan/v3` 不能混用，密钥也不能混用。应用不替你选其中一个。

## 文档

给改代码的人：先读 `AGENTS.md`。产品在 `PRD.md`，结构在 `ARCHITECTURE.md`，协作禁令在 `RULES.md`。
