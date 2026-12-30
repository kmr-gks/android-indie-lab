# 掲載画像の生成

## 撮影用の原稿

『水たまりの地図』は掲載素材のために書き下ろした8ページのZINEです。雨あがりの散歩を、短い文と図形で描いています。PDFと生成コードはこのフォルダに置き、アプリには同梱していません。アプリの「見本で試す」はページ順や印刷設定を確かめるための別の原稿です。

本文には Noto Sans JP を埋め込んでいます。配布元は [Google Fonts の Noto Sans JP](https://github.com/google/fonts/tree/295d98a7a0c17c68f1341eaeea354e7960ea70d3/ofl/notosansjp)、ライセンスは [SIL Open Font License 1.1](NotoSansJP-OFL.txt) です。PDFには使用する字形をサブセットとして埋め込んでいます。

作業用の仮想環境で Python 3 と以下のライブラリを使い、リポジトリのルートから実行します。

```sh
python -m pip install reportlab==5.2.0 fonttools==4.69.1
curl -fL 'https://raw.githubusercontent.com/google/fonts/295d98a7a0c17c68f1341eaeea354e7960ea70d3/ofl/notosansjp/NotoSansJP%5Bwght%5D.ttf' \
  -o /tmp/booklet-noto-sans-jp.ttf
python apps/booklet-maker/google-play/graphics/generate-manuscript.py /tmp/booklet-noto-sans-jp.ttf
```

## スクリーンショット

専用の API 37 エミュレーター `ai-api37` で `:booklet-maker:assembleDebug` のAPKを撮影しました。縦1080×1920 px、密度320 dpi、標準の文字サイズで使用しました。Android のデモモードで時計を10:00、電池を100%（充電表示なし）に揃え、通知とBluetoothなどのステータスアイコンを隠しています。今回の撮影は計装テストの一時的な提供元で同じ名前と原稿を渡し、UiAutomation.takeScreenshot() で撮影しました。手動での再現手順は以下です。UIの日本語はアプリの日本語ロケール指定、原稿の日本語は埋め込みフォントで表示します。

撮影専用の使い捨てエミュレーターで、起動したポートに合わせて次を実行します。デモモードを一度終了して以前の通信表示をリセットし、通知を非表示にするコマンドだけでは残るアイコンも隠します。以下の設定は実機には使いません。

```sh
booklet_serial=emulator-5594
adb -s "$booklet_serial" emu avd name  # ai-api37 であることを確認
adb -s "$booklet_serial" shell <<'SH'
wm size 1080x1920
wm density 320
settings put global sysui_demo_allowed 1
am broadcast -a com.android.systemui.demo -e command exit
sleep 1
settings put secure icon_blacklist bluetooth,location,alarm_clock,volume,zen,rotate,headset,cast,hotspot,wifi,mobile,satellite,airplane
dumpsys battery unplug
dumpsys battery set level 100
am broadcast -a com.android.systemui.demo -e command enter
am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1000
am broadcast -a com.android.systemui.demo -e command notifications -e visible false
am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false
cmd statusbar send-disable-flag notification-icons
SH
```

API 37では時間がたつと衛星アイコンが出ることがあります。画面ごとに、スクロールバーが消えるのを待ってから上記のデモモードの exit を実行し、約350 ms後に enter から battery までを再実行します。約550 ms後に撮影します。撮影後に6枚の上端を並べ、時計と電池だけが表示されていることを確認します。

1. Android のダウンロードフォルダに『水たまりの地図.pdf』を置き、ホームの「PDFを選ぶ」から開きます。
2. 初期設定の中綴じ・右綴じ・A4・すべて、詳細設定を閉じた状態で設定画面（03）を撮ります。「仕上がりを確認」から「本の順」の「次へ」で2・3ページの見開き（01）を撮ります。
3. 設定に戻って「書き出す範囲」を「表紙の用紙だけ」に変更し、「仕上がりを確認」の「用紙の順」で表紙用紙の表（05）を撮ります。
4. 作り方を「8ページ折り本」に変更し、「仕上がりを確認」の「用紙の順」で1面（02）を撮ります。「印刷と折り方」を開き、折り目と切り込みを示すダイアログ（04）を撮ります。

5. 同じ原稿をPNGに書き出してダウンロードフォルダに置きます。ホームの「画像を選ぶ」で8枚をまとめて開き、「ページの順番」（06）を撮ります。Ghostscriptで各ページを書き出す例は以下です。

```sh
gs -q -dNOPAUSE -dBATCH -sDEVICE=png16m -r144 \
  -sOutputFile='水たまりの地図-%d.png' '水たまりの地図.pdf'
```

撮影は対象AVDを `adb -s "$booklet_serial" emu avd name` で確認したうえで、`adb -s "$booklet_serial" exec-out screencap -p` を使います。PNGは Pillow の `convert("RGB")` でアルファを除きます。掲載用スクリーンショットの合成、リサイズ、トリミングは行っていません。

## アイコン・フィーチャー グラフィック・サイト画像

カラーの原画は [icon.svg](icon.svg)、テーマアイコンの単色原画は [icon-monochrome.svg](icon-monochrome.svg) です。

原画の数字は Zen Maru Gothic（SIL Open Font License 1.1）の字形を輪郭に変換して使用しています。

macOS で Python 3、Swift、`cwebp` を使います。リポジトリのルートで次を実行します。

```sh
python3 tools/app-icons/generate.py
swift apps/booklet-maker/google-play/graphics/generate.swift --site
```

最初のコマンドは7アプリの Android リソース、Google Play 用の `icon-512.png`、サイト用の144×144 pxのアイコンを生成します。`--check` を付けると、Android の生成済み XML を照合できます。

`--site` を付けると、フィーチャー グラフィックに加え、サイト用の共有画像と画面写真の WebP も生成します。 共有画像の寸法は1200×630 pxです。
