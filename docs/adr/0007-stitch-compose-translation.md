# ADR 0007 画面按 Stitch 稿翻译成本地 Compose

## 背景

ADR 0006 决定界面直接在 Android Studio 里写，因为当时没有 Stitch 导出的 `code.html`。2026-12-19 店主把设计稿放在本机 `D:\loaf-ledger-ui-stitch`（不在这个 Git 仓库里）。先是 16 屏，随后补上 `17-sheet-pull-due`、`18-sheet-default-clock`、`19-sheet-backup-restore`，一共 19 屏。`code.html` 引用了 Tailwind CDN、Google Fonts CDN 和示例图片 URL。

## 选项

1. 用 WebView 加载 `code.html`。
2. 把 HTML 和 CDN 依赖打进 APK。
3. 按 `DESIGN.md` 和各屏 `preview.png` 翻译成仓库里的 Jetpack Compose，运行时仍不访问外网。

## 决定

选 3。权威色值以 `D:\loaf-ledger-ui-stitch\DESIGN.md` 为准，写在 `ui/Theme.kt` 的 `LoafInk`。单张预览图里的笔误（铃铛底栏、示例品名、占位照片、第 18 屏虚化背景上的 `v1.2.0`）不进应用。商品照片仍来自本机 `files/photos/`。三张新抽屉都用 `LedgerSheet`，贴紧屏底。

运行时零 CDN、零 WebView。数据库仍是第 5 版。下架原因写在 `files/pull-reasons.json`，不进 SQLite。

## 后果

ADR 0006 的「没有视觉合同」不再成立。视觉合同是本机那套 19 屏稿，实现以这个仓库的 Compose 为准。真机点击、大字号、软键盘、小米/OPPO 锁屏响铃、跨机恢复和火山引擎实呼这一版未核实。放大页没有接「重拍」。

## 状态

采纳。替代 ADR 0006 里「画面不来自 Stitch」这一句。ADR 0006 保留，作为当时没有稿件时的记录。
