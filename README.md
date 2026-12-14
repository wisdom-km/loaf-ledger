# loaf-ledger

A local Android ledger for one shop. Photograph one bread package, check the name and the date, and store that batch on the phone.

店主用一台手机拍一个面包包装。核对品名和日期，填上这一批有几个，记进这台手机的 SQLite。首页按已过期、今天、明天、更晚，列出还在架上的批次。

许可证是 MIT。仓库公开。安装包里没有密钥。

## 这一版有什么

- 拍照，把照片留在手机里。
- 设置页填写火山方舟的地址、模型 ID 和密钥。识别走 OpenAI 兼容的 `chat/completions`。
- 入库前可以改品名、日期和个数。日期认错不会直接入账。
- 同一商品、同一到期日、还在架上：可以选择加上去，或另开一批。
- 首页可以加一个、减一个、点下架。
- 日志在 Logcat 标签 `LoafLedger`，也写在应用目录 `files/logs/loaf-ledger.log`。设置页可以分享这份文件。

## 这一版还没有

- 月历
- 到点通知
- 把账本导出成文件，再导入另一台手机
- 写入手机自带日历
- 账号、云同步、收银、多店、条码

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
