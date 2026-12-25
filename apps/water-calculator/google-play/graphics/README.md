# 掲載画像の生成

スクリーンショットは、release を引き継ぐ日本語の preview APK（表示名「水質・排水計算」）を API 37 の専用エミュレーターにインストールして撮影しました。画面は縦1080×1920 px、密度320 dpiです。Android のデモモードで通知を非表示にしました。

[提出メモ](../submission-notes.md)の計算例を入力し、結果と途中式が見える位置で `adb -s emulator-<port> exec-out screencap -p` を実行します。撮影後は PNG を RGB に変換してアルファを除きます。掲載用のスクリーンショットに合成やリサイズは行っていません。

リポジトリのルートで以下を実行すると、既存のスクリーンショットを使ってアイコンとフィーチャー グラフィックを再生成できます。

```sh
swift apps/water-calculator/google-play/graphics/generate.swift
```

`cwebp` が使える環境では `--site` を付けると、サイト用のスクリーンショット、アイコン、1200×630 px の共有画像も再生成できます。
