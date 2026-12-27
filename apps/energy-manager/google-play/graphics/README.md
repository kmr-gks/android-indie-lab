# 掲載画像の生成

## スクリーンショット

確認済みの問題を収録する Play 用ビルドを使い、端末のシステム言語を `ja-JP` に設定する。[screenshots](screenshots/) の画像は1080×1920 px、アルファなし24ビット PNG。ファイル名の順に登録する。

## アイコン・フィーチャー グラフィック・サイト画像

カラーの原画は [icon.svg](icon.svg)、テーマアイコンの単色原画は [icon-monochrome.svg](icon-monochrome.svg) です。

原画の「MPa」は Barlow Condensed（SIL Open Font License 1.1）の字形を輪郭に変換して使用しています。

macOS で Python 3、Swift、`cwebp` を使います。リポジトリのルートで次を実行します。

```sh
python3 tools/app-icons/generate.py
swift tools/qualification-play/generate_graphics.swift --site
```

最初のコマンドは7アプリの Android リソース、Google Play 用の `icon-512.png`、サイト用の144×144 pxのアイコンを生成します。`--check` を付けると、Android の生成済み XML を照合できます。

`--site` を付けると、資格学習2アプリのフィーチャー グラフィックに加え、サイト用の共有画像も生成します。 共有画像の寸法は1200×630 pxです。
