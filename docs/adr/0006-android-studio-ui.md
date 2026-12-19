# ADR 0006 界面在 Android Studio 里写

## 背景

长期项目默认要把画面稿的来源写下来。这个应用没有 Stitch 导出的 `code.html`。

## 选项

1. 先做 Stitch 稿，再搬进 Android。
2. 直接在 Android Studio 工程里用 Compose 写界面。

## 决定

选 2。用户原话是：「等咱们对齐需求之后，在Android Studio里咱们再写代码。」以及：「你在我本地用Android Studio，因为之前我那个周末的项目，你新开一个项目去写代码。」

运行时不请求外网来加载样式。

## 后果

没有视觉合同文件。界面以这个仓库里的 Compose 为准。真机上好不好看，这一版未核实。

## 状态

被 ADR 0007 替代「画面不来自 Stitch」这一句。当时没有设计稿，所以直接写 Compose。2026-12-19 起，画面按本机 Stitch 稿翻译成 Compose，运行时仍不加载外网样式。
