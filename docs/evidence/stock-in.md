# 入库第一条路径

这是 2026-12-14 第一次组装的记录。当前测试数字在 `AGENTS.md`。

日期：2026-12-14

环境：Windows，主机 DESKTOP-0GI64S8，`JAVA_HOME=D:\Andiord\jbr`，SDK `D:\DevAndroidSdk`。

命令：

```
.\gradlew.bat :core:test :app:assembleDebug --no-daemon
```

退出码：0

core 测试：ArchitectureTest 2，RuleTest 5，StockInTest 5。失败 0，错误 0。结果目录 `core/build/test-results/test/`。

APK：`app/build/outputs/apk/debug/app-debug.apk`，12,891,447 字节，2026-12-14 21:20。这次组装发生在加上未捕获异常日志之后。core 测试仍是上面那 12 项，没有改 core。

未核实：没有在手机或模拟器上打开应用，没有拍过真实包装，没有调用火山引擎。

这次证据写在提交前的同一次工作区上。提交号以推送后的 `git rev-parse HEAD` 为准。若提交里除了证据页和命令表没有再改代码，测试对应的就是这批源码。
