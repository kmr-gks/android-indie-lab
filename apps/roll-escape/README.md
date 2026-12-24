# Roll & Escape

指で盤面を傾けて、ボールを出口へ運ぶ全30ステージのパズルです。

- 盤面のどこからでもドラッグできます。触れた点からの向きと距離で傾きが決まり、指を離すと水平に戻ります。盤面上端の丸い表示で傾きを確認できます。
- 盤面に最初に触れると計時を開始します。穴に落ちたり動く壁に挟まれたりするとスタートに戻り、タイムは進み続けます。一時停止中はタイムも止まります。
- 加速床は矢印の向きに加速します。バネは矢印がある面に当たると、その向きにボールを弾きます。3連の矢印がある坂では矢印の向きに強く押し戻されるため、反対向きに弾くバネで越えます。一方通行の扉は矢印の向きに通れます。
- ステージごとに星3と星2の制限時間を表示します。制限時間を超えても、クリアで星1を獲得できます。最短タイムに応じた星が記録され、次のステージが解放されます。効果音はステージ選択で切り替えられます。

## ビルド

リポジトリのルートから実行します。

```sh
./gradlew :roll-escape:installDebug :roll-escape:testDebugUnitTest :roll-escape:lintDebug
```

通常版の ID は `jp.androidindielab.rollescape` です。`:roll-escape:assemblePreview` で全ステージを開放した別アプリ（`.preview`）をビルドできます。

## ステージの追加

`AdvancedCourses.kt` の `advancedCourses` にステージを末尾追加します。座標範囲は幅12、高さ16で、左上が原点です。スタートと出口は壁、穴、動く壁の軌道から離して配置します。往復する壁の移動量は盤面座標、周期は秒で指定します。各ステージの星3と星2の秒数も設定します。既存の順番は保存済みの記録と対応しています。

バネは矢印側に当たると矢印の向きに速度の上限まで弾き、ほかの面では通常の壁として働きます。坂は加速床の倍率で下り方向の加速を強くし、助走の速度とバネの発射速度の差で登れる幅を設定します。扉の中では停止、前進、横方向への退出ができます。往復する壁に押されたときも扉の向きが適用され、押し先が塞がれている場合はスタートに戻ります。

`CourseTest.kt` に経由点を追加し、本番と同じ物理で星3を余裕を持って獲得でき、入力の遅れや傾きのずれがあっても星2の時間内に通過できることを確認します。経由点を使わない軌道探索と坂を最大の助走で試す検査も行います。操作感と時間の余裕は端末でも確認します。

## リリース

対象ファイルを変更した PR が `main` にマージされると、GitHub Actions が署名とアプリ ID を検証し、`Roll & Escape <version>`（`roll-escape-v<version>`）を公開します。添付ファイルは `roll-escape-<version>.apk`、`roll-escape-<version>.aab`、`roll-escape-<version>-preview.apk` です。署名用 Secrets は[ルートの README](../../README.md#リリース)を参照してください。

## Google Play と公開サイト

- [ストア掲載文](google-play/store-listing.md)、[提出メモ](google-play/submission-notes.md)、[掲載画像](google-play/graphics/)
- [アプリ紹介ページ](../../site/roll-escape/index.html)と[プライバシーポリシー](../../site/roll-escape/privacy/index.html)のソース
- [公開用プライバシーポリシー](https://kmr-gks.github.io/android-indie-lab/roll-escape/privacy/)
