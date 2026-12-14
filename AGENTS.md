# loaf-ledger

店主用一台手机把在架商品按批次记进本机账本。先拍条码，新条码再拍正面和日期，核对后入库。在架、日历和助手都能看到还在架上的批次。桌面名字是「留期」。当前版本 0.2.21。

不是字帖，不是收银，不是云同步，不是多店，也不是账号系统。

本文只做指针。冲突时：用户当场的明确指示 > `RULES.md` > `ARCHITECTURE.md` > `PRD.md` > 聊天记录。

## 开工前

读 `RULES.md` 的禁止清单和文末完成标准。

## 强制项

- 档位：长期小项目
- [D] 是。SQLite 里会是真实进货数据。
- [P] 否。没有对外开放的服务器。仓库公开。调试安装包挂在 GitHub Releases，包内没有密钥。
- 本档 MUST：M-01、M-02、M-03、M-04、M-05、M-06、M-07、M-08、M-09、M-11、M-12、M-13
- M-10、M-14 因为 [P] 否，不适用
- 全量检查：`gradlew.bat :core:test`
- 豁免：`docs/WAIVERS.md`。当前没有豁免。
- 任一 MUST 不满足，不得说完成。

## 按任务类型读

| 任务 | 读 |
| --- | --- |
| 改入库、合并、改品名、下架 | `PRD.md` 的 US-01 到 US-07，`ARCHITECTURE.md` 的依赖规则和数据模型 |
| 改界面 | `ARCHITECTURE.md` 的禁止表。不要把规则写进 `ui/` |
| 改火山引擎 | `ARCHITECTURE.md` 的端口，`app/.../adapters/ArkLabelReader.kt` |
| 改日志 | `ARCHITECTURE.md` 日志节，`RULES.md` 的 L-01 起 |
| 排查失败 | 先拿请求 ID 看日志，再读日志节 |
| 合入 | `RULES.md` 的完成标准 |

画面不来自 Stitch。见 `docs/adr/0006-android-studio-ui.md`。

## 命令

| 命令 | 作用 | 预期 |
| --- | --- | --- |
| `gradlew.bat :core:test` | 核心规则、日志脱敏、依赖方向 | 2026-12-15 04:37，Windows，`JAVA_HOME=D:\Andiord\jbr`。49 项，0 失败 |
| `gradlew.bat :app:assembleDebug` | 调试 APK | 2026-12-15 04:37 退出码 0。`apk/loaf-ledger.apk` 13,431,701 字节，versionCode 23 |
| Logcat 标签 `LoafLedger` | 开发时看一次识别 | 行内有 `request_id` |
| 文件 `files/logs/loaf-ledger.log` | 手机上可分享的日志 | 设置页「导出日志」 |

关键流程：拍条码 → 新条码再拍正面 → 拍日期 → 确认页改品名、日期和条码（日期可写 20261217）→ 入库 → 在架能看见。点名字看各到期日，点照片可左右滑。每批提醒默认在到期前一天。日历选中今天时写成「今天要下架几个」，每一行有下架日期和录入时间，不写提醒钟点。品名右边是「改名」。助手可以改已有批次的提醒、个数、到期日和品名，也可以再记一天。问快要过期、没有过期或某一个品有几个时，只回答问到的那一部分。真机点击尚未在本仓库记录，不能写成已经点过。

## 禁止摘要

密钥不进仓库，不进日志，不进 APK。`core` 不引用 Android、OkHttp 和界面。`ui` 不打开数据库，不发网络请求。不要建 `utils` 或 `helpers`。细则在 `RULES.md`。

## 停下问人

规格冲突、要做收银或云同步、要提交密钥、要删真实账本、要放宽门禁。
