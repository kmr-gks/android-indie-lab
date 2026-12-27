# 掲載画像の生成

## スクリーンショット

日本語のリリースビルドをエミュレーターでプレイして撮影した。[screenshots](screenshots/) の5枚は縦1080×1920 px、アルファなし24ビット PNG。[提出メモの掲載順](../submission-notes.md#画像)に、撮影したステージと場面を記載している。

## アイコン・フィーチャー グラフィック・サイト画像

カラーの原画は [icon.svg](icon.svg)、テーマアイコンの単色原画は [icon-monochrome.svg](icon-monochrome.svg) です。

macOS で Python 3、Swift、`cwebp` を使います。リポジトリのルートで次を実行します。

```sh
python3 tools/app-icons/generate.py
swift apps/color-sort-factory/google-play/graphics/generate.swift --site
```

最初のコマンドは7アプリの Android リソース、Google Play 用の `icon-512.png`、サイト用の144×144 pxのアイコンを生成します。`--check` を付けると、Android の生成済み XML を照合できます。

`--site` を付けると、フィーチャー グラフィックに加え、サイトのプライバシーポリシー用共有画像も生成します。 共有画像の寸法は1200×630 pxです。
