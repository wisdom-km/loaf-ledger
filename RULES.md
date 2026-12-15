# RULES

人和改这个仓库的 AI 都适用。冲突时以 `AGENTS.md` 写的优先级为准。

## 编码

- 业务判断放在 `core`。界面把 `RejectReason` 翻成人话。
- 不写空的 catch。失败要记一条带 request_id 的日志，或把原因交回给上一步。
- 不新增 `TODO` 来代替没做的规则。
- 一个源文件不超过 400 行。

## 日志

- L-01 错误记一次，带 request_id 和 reason。不记第二次堆栈给店主看。
- L-02 core 只用注入的 `AppLogger`。
- L-03 新的外部调用要加一条开始失败或完成的事件，并写回 `ARCHITECTURE.md` 的事件表。
- L-04 不记密钥、令牌、整张照片、请求正文、响应正文。
- L-05 店主看到的是人话。核对页不显示编号。助手连不上时，那一句可以带编号。堆栈和 request_id 留在日志里。

## 测试

名字用「结果 when 条件」的英文句子，能对上 AC 编号就在测试名或提交说明里写上。

全量检查是 `gradlew.bat :core:test`。同一次提交只跑一轮全量。失败只重跑失败的那一项。跳过测试不算通过。

真机和付费的模型调用不进这一轮门禁。没跑就写未核实。

## 依赖

允许：AndroidX、Compose、OkHttp、DataStore、org.json、JUnit、Kotlin 协程、`com.android.tools:desugar_jdk_libs` 2.1.5。版本写在 `gradle/libs.versions.toml`。

desugar 的用途：`minSdk` 仍是 24，代码里的 `java.time` 要在 Android 7.0 和 7.1 上能跑。许可证 Apache-2.0。

新增依赖要写用途和许可证。不引入第二套网络库或第二套数据库。不引入第二套图片库。图片用 `LruCache`、`BitmapFactory` 和 `ExifInterface`。

## 提交和 PR

一次提交一件事。不要把月历和这条入库路径捆在同一次提交里。

不要 force push。不要把密钥写进提交。

PR 用 `.github/pull_request_template.md`。

## AI 不能做

| 编号 | 禁止 | 兜底 |
| --- | --- | --- |
| N-01 | 把密钥写进仓库、日志、APK | review，红线 R-1 |
| N-02 | 没有备份就删或覆盖真实账本 | review，红线 R-2 |
| N-03 | 没跑命令就写测试通过 | review，红线 R-3 |
| N-04 | 在 ui 里写入库规则 | ArchitectureTest |
| N-05 | 放宽 ArchitectureTest 来让自己通过 | review |
| N-06 | 自行把范围扩到收银、云同步、多店 | 停下问人 |

## 文档

行为以 `PRD.md` 和 `ARCHITECTURE.md` 为准。改了规格就在同一次改动里改文档。没跑过的数字写待定标。没在手机上点过的流程写未核实。

## 完成标准

下面几条都要有证据，才可以说这一次任务完成：

- 任务单里的验收命令退出码是 0
- 新边界有 request_id
- 门禁表里本关口的 MUST 是 PASS 或 WAIVED
- 文档和代码不互相矛盾

缺一条就停，并写出缺的编号。
