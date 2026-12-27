# 掲載画像の生成

スクリーンショットは、日本語の preview APK（`jp.androidindielab.denken3calc.preview`）の実画面です。専用の `ai-api37` で縦1080×1920 px、密度320 dpi、標準文字サイズにして撮影しました。Android のデモモードで時刻を10:00に固定し、通知アイコンを非表示にしました。撮影専用エミュレーターでステータスバーの通知・システムアイコン表示も無効にして、5枚の表示をそろえました。

| ファイル | 撮影手順 |
| --- | --- |
| `01-question.png` | ホームから「理論」を選び、「RL直列回路の電流」を開く。 |
| `02-calculator.png` | 同じ問題で「電卓を開く」を選ぶ。`12 × 12 M+ 16 × 16 M+ MR √` と入力してインピーダンスを計算する。 |
| `03-explanation.png` | 選択肢を選んで「解答する」を押し、途中式を表示する。 |
| `04-formulas.png` | ホームの「公式一覧」から「理論」を開く。 |
| `05-results.png` | 「理論」の10問を最後まで解いて結果を表示する。 |

作業用ポートを指定し、AVD名を確認してから `adb -s emulator-<port> exec-out screencap -p` で保存します。保存時は RGB に変換し、アルファなし24ビット PNG にします。スクリーンショットの合成、切り抜き、リサイズは行いません。出題の数値は撮影時と異なることがあります。

## アイコン・フィーチャー グラフィック・サイト画像

カラーの原画は [icon.svg](icon.svg)、テーマアイコンの単色原画は [icon-monochrome.svg](icon-monochrome.svg) です。

macOS で Python 3、Swift、`cwebp` を使います。リポジトリのルートで次を実行します。

```sh
python3 tools/app-icons/generate.py
swift apps/denken3-calculation/google-play/graphics/generate.swift --site
```

最初のコマンドは7アプリの Android リソース、Google Play 用の `icon-512.png`、サイト用の144×144 pxのアイコンを生成します。`--check` を付けると、Android の生成済み XML を照合できます。

`--site` を付けると、フィーチャー グラフィックに加え、サイト用の共有画像と画面写真の WebP も生成します。 共有画像の寸法は1200×630 pxです。
