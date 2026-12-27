# 掲載画像の生成

## スクリーンショット

確認済みの問題を収録する Play 用ビルドを使い、端末のシステム言語を `ja-JP` に設定する。[screenshots](screenshots/) の画像は1080×1920 px、アルファなし24ビット PNG。ファイル名の順に登録する。

## アイコンとフィーチャー グラフィック

macOS でリポジトリのルートから共通の[生成スクリプト](../../../../tools/qualification-play/generate_graphics.swift)を実行すると、資格学習2アプリ分の画像を再生成できる。

```sh
swift tools/qualification-play/generate_graphics.swift
```
