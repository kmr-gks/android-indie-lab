# Color Sort Factory の Google Play 提出資料

## Play Console に入力する内容

### アプリ名

```text
Color Sort Factory 色分け出荷パズル
```

### 短い説明

```text
決められた色の順に出荷する仕分けパズル。コンベアの仕掛けもある全60ステージ
```

### 詳しい説明

```text
次に出荷する色はどれ？「Color Sort Factory」の出荷順ステージでは、表示された順に同じ色のボールを4個ずつそろえます。どのボールを先に動かすかを考えながら、工場の容器を仕分けましょう。

容器の一番上のボールを、空の容器か一番上が同じ色の容器に移します。全60ステージの中には、コンベアの先頭からボールを取り出すステージや、出荷順とコンベアが同時に登場するステージもあります。

手が止まったときはヒントで次の一手を確認できます。直前の操作を元に戻して、別の手順も試せます。ボールは色と記号の両方で見分けられます。

インターネットに接続せずにプレイでき、広告は表示されません。
```

### リリースノート

#### v0.1.22

```text
<ja-JP>
・アプリを開き直したときに盤面や自己最少手数が古い状態に戻る問題を修正しました
・行き止まりのとき、ヒントで何手戻せば解けるかを案内します
・プレイ途中のやり直しに確認を追加し、連続タップによる誤操作を防ぎました
・大きな文字や分割画面での表示、ステージ一覧の位置、読み上げとキーボード操作を改善しました
</ja-JP>
```

#### v0.1.20

```text
<ja-JP>
・最初のリリースです
・色と記号でボールを仕分けるパズルを全60ステージ収録しています
・出荷順やコンベアの仕掛けがあり、ヒントと直前の操作を元に戻す機能を使えます
</ja-JP>
```

### ストアの設定

| 項目 | 入力・選択する内容 |
| --- | --- |
| 既定の言語 | 日本語（ja-JP） |
| カテゴリ | パズル（Google Play の掲載ページで確認） |
| 価格 | 無料（初回公開） |
| アプリ内課金 | なし |
| 配信国 | 日本のみ |

### アプリのコンテンツ

| 項目 | 入力・選択する内容 |
| --- | --- |
| プライバシーポリシー | `https://kmr-gks.github.io/android-indie-lab/color-sort-factory/privacy/` |
| アプリへのアクセス | 制限なし |
| 広告 | 広告を含まない |
| コンテンツのレーティング | 3歳以上（日本向けの Google Play 掲載ページで確認） |
| 対象年齢 | 申告済み。Play Console で選択した区分は「13〜15歳、16〜17歳、18歳以上」。 |
| データセーフティ | 収集なし・共有なし |

### 審査用の操作手順

初回起動でステージ1が始まります。容器をタップして一番上のボールを選び、空の容器か一番上が同じ色の容器をタップして移します。「ヒント」を押すと移動元と移動先が表示されます。表示された順に容器をタップし、必要に応じてヒントを繰り返してください。

クリア後は「次のステージ」で先へ進みます。ステージ1〜6をクリアすると出荷順が登場するステージ7、1〜15をクリアするとコンベアが登場するステージ16、1〜25をクリアすると両方が登場するステージ26が解放されます。解放済みのステージは「ステージ選択」から開けます。

出荷順では、枠で囲まれた色から順に4個ずつそろえます。コンベアは、列をタップして先頭のボールを選び、移動先の容器をタップします。

### 画像

| 素材 | 登録するファイル |
| --- | --- |
| アイコン | [icon-512.png](graphics/icon-512.png)。ランチャーと同じ図柄を正方形に配置。 |
| フィーチャー グラフィック | [feature-graphic.png](graphics/feature-graphic.png)。代替テキスト案「色と記号の異なるボールを仕分ける容器と Color Sort Factory のロゴ」。 |

| 掲載順 | 内容 |
| --- | --- |
| 1 | [出荷順](graphics/screenshots/01-shipping-order.png)（ステージ13の途中） |
| 2 | [コンベア](graphics/screenshots/02-conveyor.png)（ステージ22の途中） |
| 3 | [出荷順とコンベア](graphics/screenshots/03-combined.png)（ステージ26の途中） |
| 4 | [ヒント](graphics/screenshots/04-hint.png)（ステージ27の途中） |
| 5 | [ステージ選択](graphics/screenshots/05-stage-select.png)（26ステージクリア時点） |

撮影条件と再生成手順は[画像の README](graphics/README.md)を参照。画像の規格は[画像の要件](../../../docs/google-play/README.md#画像の要件)を参照。

## その他の情報

### 概要

| 項目 | 内容 |
| --- | --- |
| 掲載名 | Color Sort Factory 色分け出荷パズル |
| 端末での表示名 | Color Sort Factory |
| アプリID | `jp.androidindielab.colorsortfactory` |
| 提出するファイル | 署名済みの通常版 `color-sort-factory-<version>.aab` |
| 確認に使うAPK | 同じ GitHub Release の通常版 `color-sort-factory-<version>.apk` |

出荷順とコンベアを含む全60ステージを収録する。「CSF 試遊版」（`color-sort-factory-<version>-preview.apk`）は開発者の確認用。

### 公開状況

2026年12月29日にユーザーから公開の報告を受け、同日に日本向け・日本語の [Google Play 掲載ページ](https://play.google.com/store/apps/details?id=jp.androidindielab.colorsortfactory) で公開を確認した。公開版は v0.1.20、ストアの最終更新日は2026年12月28日。掲載名、短い説明、詳しい説明、リリースノートは本資料の記載と一致する。

次に提出する版は v0.1.22 で、まだ Google Play に提出していない。提出には [GitHub Release](https://github.com/kmr-gks/android-indie-lab/releases/tag/color-sort-factory-v0.1.22) の `color-sort-factory-0.1.22.aab` を使う。

### 申告の根拠

| 項目 | 回答の根拠と提出時の扱い |
| --- | --- |
| データセーフティ | 掲載ページで収集なし・共有なしと表示されることを確認した。クリア状況と自己最少手数、盤面を復元する選択状態と操作手順の履歴、最後にプレイしたステージをアプリ専用の `SharedPreferences` に保存する。マニフェストにインターネット通信権限の宣言がなく、通信・送信処理もない。Gradle の外部ライブラリ宣言はテスト用の JUnit のみ。端末内で完結する場合も、製品版の公開にはフォームとポリシー URL が必要。[データセーフティ](https://support.google.com/googleplay/android-developer/answer/10787469?hl=ja) |
| 保存・削除・バックアップ | Android 設定でアプリのストレージを消去するか、アンインストールすると端末内の記録が削除される。アカウント作成機能がないため、アカウント削除の申告は対象外。マニフェストに `android:allowBackup="false"` を設定している。Android 12 以降の一部端末では OS の端末間移行が行われる場合がある。[ユーザーデータ](https://support.google.com/googleplay/android-developer/answer/10144311?hl=ja)・[Android 12 のバックアップと復元](https://developer.android.com/about/versions/12/behavior-changes-12?hl=ja#backup-restore) |
| 広告 | 「広告を含まない」。現行のアプリに広告表示コード、広告 SDK、解析 SDK はない。将来の更新で広告を導入する場合は、導入する SDK の通信とデータの取り扱いを確認し、その版の提出前に広告の申告、データセーフティ、プライバシーポリシーと掲載文を更新する。対象年齢と配信先に適用される広告の要件も確認する。[アプリの審査の準備](https://support.google.com/googleplay/android-developer/answer/9859455?hl=ja)・[ユーザーデータ](https://support.google.com/googleplay/android-developer/answer/10144311?hl=ja) |
| アプリへのアクセス | ログインや会員限定機能はない。ステージはゲーム内で順に解放される。仕掛けを確認する手順は「審査用の操作手順」を転記する。[アプリの審査の準備](https://support.google.com/googleplay/android-developer/answer/9859455?hl=ja) |
| 価格・アプリ内購入 | 初回は「無料」。購入やサブスクリプションの機能、決済 SDK はない。一度無料で公開したアプリを同じアプリ ID のまま有料ダウンロードに変更することはできない。[価格の設定](https://support.google.com/googleplay/android-developer/answer/6334373?hl=ja) |
| プライバシーポリシー | ステージ選択画面の下部にある「プライバシーポリシー」から、公開 URL を外部ブラウザーで開く。受け付けるブラウザーがない場合は、同じ URL をダイアログに表示する。Play Console にも同じ URL を登録する。[公開ポリシー](https://kmr-gks.github.io/android-indie-lab/color-sort-factory/privacy/)・[ユーザーデータ](https://support.google.com/googleplay/android-developer/answer/10144311?hl=ja) |

実装の確認箇所は `AndroidManifest.xml`、`build.gradle`、`FactoryScreen.kt`（保存先）、`GameActivity.kt`（書き込み）、`FactoryProgress.kt`（保存項目）、`SortGame.kt`（操作履歴からの盤面復元）。

| 項目 | 掲載ページと申告の確認状況 |
| --- | --- |
| 対象年齢 | 2026年12月29日のユーザーの回答によると、Play Console で選択した区分は「13〜15歳、16〜17歳、18歳以上」。[対象ユーザーとコンテンツ](https://support.google.com/googleplay/android-developer/answer/9867159?hl=ja) |
| コンテンツのレーティング | 日本向けの掲載ページで「3歳以上」と表示されることを確認した。IARC 質問票の個々の回答は未確認。[コンテンツのレーティング](https://support.google.com/googleplay/android-developer/answer/9859655?hl=ja) |
| カテゴリ・配信先 | 掲載ページでカテゴリ「パズル」を確認した。配信先は日本のみとし、掲載情報は日本語で案内する。[アプリの設定](https://support.google.com/googleplay/android-developer/answer/9859152?hl=ja) |

### 未決定の項目

なし。IARC 質問票の個々の回答は未確認。

### 提出前の確認

初回の提出は完了し、2026年12月29日に Google Play での公開を確認した。以下は次回以降の更新でも使うチェックリスト。内部テストで提出候補を実機確認してから、アカウントに適用されるテストを進める。[テストと提出](../../../docs/google-play/README.md#テストと提出)

- [ ] 出荷順とコンベアを含む全60ステージの実装を取り込んだビルドで、両方の仕掛け、ヒント、元に戻す操作、色と記号、進捗の保存・復元、オフライン動作を実機で確認する。
- [ ] GitHub Releases の該当する `color-sort-factory-<version>.aab` を提出に使い、同じリリースの APK で動作確認する。アプリ ID、`versionCode`、署名、統合済みマニフェスト、配布用依存、提出時に適用される対象 API レベルの要件を確認し、実際のデータの取り扱いを申告に反映する。Play App Signing の設定を確認し、アップロード鍵で署名した AAB を提出する。[対象 API レベルの要件](https://support.google.com/googleplay/android-developer/answer/11926878?hl=ja)・[Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756?hl=ja)
- [ ] Play Console に公開済みのポリシー URL を登録し、配布用に署名した提出版からも本文を開けることを確認する。
- [ ] 提出版と上記5枚の画像が一致することを確認し、掲載文、アイコン、フィーチャー グラフィックとともに登録する。
- [ ] 対象年齢、IARC 質問票、カテゴリ、広告・価格・アプリへのアクセス・データセーフティを提出版に照らして確認し、必要に応じて設定や申告を更新する。配信先が日本のみであることを確認し、アカウントに適用されるテスト要件を満たしてから審査に提出する。
