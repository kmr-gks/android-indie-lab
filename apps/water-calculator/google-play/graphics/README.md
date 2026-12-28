# 掲載画像の生成

スクリーンショットは、release を引き継ぐ日本語の preview APK（表示名「水質・排水計算」）を API 37 の専用エミュレーターにインストールして撮影しました。画面は縦1080×1920 px、密度320 dpiです。Android のデモモードで時刻を10:00に固定し、通知を非表示にしました。端末の言語にかかわらず日本語の字形で表示される v0.1.6 以降の版で撮影してください。

[審査用の操作手順](../submission.md#審査用の操作手順)の計算例を入力し、結果と途中式が見える位置で `adb -s emulator-<port> exec-out screencap -p` を実行します。撮影後は RGB に変換し、アルファなし24ビット PNG にします。掲載用のスクリーンショットに合成やリサイズは行っていません。

## アイコン・フィーチャー グラフィック・サイト画像

カラーの原画は [icon.svg](icon.svg)、テーマアイコンの単色原画は [icon-monochrome.svg](icon-monochrome.svg) です。

macOS で Python 3、Swift、`cwebp` を使います。リポジトリのルートで次を実行します。

```sh
python3 tools/app-icons/generate.py
swift apps/water-calculator/google-play/graphics/generate.swift --site
```

最初のコマンドは7アプリの Android リソース、Google Play 用の `icon-512.png`、サイト用の144×144 pxのアイコンを生成します。`--check` を付けると、Android の生成済み XML を照合できます。

`--site` を付けると、フィーチャー グラフィックに加え、サイト用の共有画像と画面写真の WebP も生成します。 共有画像の寸法は1200×630 pxです。
