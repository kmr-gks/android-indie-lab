# 掲載画像の生成

## スクリーンショット

日本語のリリースビルドをエミュレーターでプレイして撮影した。[screenshots](screenshots/) の5枚は縦1080×1920 px、アルファなし24ビット PNG。[提出メモの掲載順](../submission-notes.md#画像)に、撮影したステージと場面を記載している。

## アイコンとフィーチャー グラフィック

アイコンとフィーチャー グラフィックは自作。macOS でリポジトリのルートから次を実行して再生成する。

```sh
swift apps/color-sort-factory/google-play/graphics/generate.swift
```
