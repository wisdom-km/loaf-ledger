# ADR 0005 日志

## 背景

识别会失败。没有编号就只能猜是照片、网络还是模型。

## 选项

1. 只在界面上写一句人话。
2. 只看 Logcat。
3. Logcat 加手机里一份可分享的文件。每次识别一个 request_id。不记密钥和整张照片。

## 决定

选 3。用户的原话是要 Logcat，再加手机里的日志文件。

## 后果

core 依赖 `AppLogger`。装配根把事件写到 Logcat 标签 `LoafLedger`，并按天写到 `files/logs/loaf-ledger-YYYY-MM-DD.log`。只留今天和昨天。设置页可以分享这两天。

## 状态

采纳
