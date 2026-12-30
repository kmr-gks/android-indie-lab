# 掲載画像の生成

## スクリーンショット

v0.1.18 と同じソースから `./gradlew :roll-escape:assembleDebug` で通常版のデバッグ APK をビルドし、日本語の Android エミュレーター（API 37、1080×1920 px、420 dpi）で撮影した。ステータスバーはデモモードで時刻を10:10に固定した。

撮影用のクリア記録は、アプリを停止してエミュレーター内の `roll.progress` に設定した。選択画面はステージ23までの記録で24まで解放し、ステージ30の撮影時は29までの記録を用意した。プレイ画面は実際に盤面をドラッグして進め、`adb exec-out screencap -p` で撮影した。透明度を除いた PNG から `cwebp -q 92` でサイト用の WebP を生成した。

[screenshots](screenshots/) の5枚は縦1080×1920 px、アルファなし24ビット PNG。[提出資料の掲載順](../submission.md#画像)に、撮影したステージと場面を記載している。

## アイコン・フィーチャー グラフィック・サイト画像

カラーの原画は [icon.svg](icon.svg)、テーマアイコンの単色原画は [icon-monochrome.svg](icon-monochrome.svg) です。

macOS で Python 3、Swift、`cwebp` を使います。リポジトリのルートで次を実行します。

```sh
python3 tools/app-icons/generate.py
swift apps/roll-escape/google-play/graphics/generate.swift --site
```

最初のコマンドは7アプリの Android リソース、Google Play 用の `icon-512.png`、サイト用の144×144 pxのアイコンを生成します。`--check` を付けると、Android の生成済み XML を照合できます。

`--site` を付けると、フィーチャー グラフィックに加え、サイトのプライバシーポリシー用共有画像も生成します。 共有画像の寸法は1200×630 pxです。
