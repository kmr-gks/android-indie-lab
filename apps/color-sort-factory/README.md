# Color Sort Factory

2〜7色のボールを、容器ごとに同じ色4個ずつに仕分けるパズルです。容器の一番上のボールを1個ずつ、空の容器か、一番上が同じ色で空きがある容器に移せます。全60ステージがあり、クリアすると次が解放されます。

- **出荷順（順）** 表示された順番の色だけ、4個目を置いて出荷できます。出荷済みの容器にはチェックが付き、取り出せなくなります。
- **コンベア（帯）** 列の先頭だけを取り出せます。列を空にして全色をそろえればクリアです。

遊びかけの盤面、「元に戻す」の履歴、クリア状況と自己最少手数は端末内に保存されます。「ヒント」ではクリアにつながる移動元と移動先が分かります。旧30ステージ版から更新すると、新しいキャンペーンはステージ1から始まります。

リポジトリのルートから実行します。

```sh
./gradlew :color-sort-factory:assembleDebug
./gradlew :color-sort-factory:installDebug
```

`python3 apps/color-sort-factory/tools/generate_stages.py` は固定シードで候補を作り、最短手数を調べて `Stages.kt` 用のデータを出力します。`--report` を付けるとステージの一覧と各仕掛けの比較結果を表示します。出荷順は順番を解除した場合、コンベアは先頭以外の球から取り始めて以降も自由に取得できる場合と比較します。

ゲーム本体、ゲーム用のリリース workflow、共通の Gradle 設定の変更を含む PR が `main` にマージされると、マージコミットから資格アプリと同じ鍵で各 APK と AAB を署名し、検証後に `color-sort-factory-v0.1.<実行番号>` で公開します。添付は `color-sort-factory-<version>.apk`、`color-sort-factory-<version>.aab`、`color-sort-factory-<version>-preview.apk` です。GitHub Releases の Latest は、各アプリの通常版 APK・AAB と preview 版 APK をまとめた「最新版のAPKとAAB」（`latest-apk`）を指します。

「CSF 試遊版」は全60ステージを最初から選べる開発者の確認用です。通常版と同時にインストールでき、進捗は別に保存されます。Google Play には提出しません。
