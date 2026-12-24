# Google Play 提出メモ

Google Play の掲載名は「Color Sort Factory 色分け出荷パズル」、端末のアプリ名は「Color Sort Factory」。アプリ ID は `jp.androidindielab.colorsortfactory`。初回は無料、広告なし、アプリ内課金なし。出荷順とコンベアを含む全60ステージを収録。[掲載文](store-listing.md)

「CSF 試遊版」（`color-sort-factory-<version>-preview.apk`）は開発者の確認用です。Google Play には提出しません。

## 申告の根拠

| 項目 | 回答の根拠と提出時の扱い |
| --- | --- |
| データセーフティ | 提出ビルドのデータの取り扱いが現行の実装と同じなら、収集・共有ともに「なし」。クリア状況と自己最少手数、盤面を復元する選択状態と操作手順の履歴、最後にプレイしたステージをアプリ専用の `SharedPreferences` に保存する。マニフェストにインターネット通信権限の宣言がなく、通信・送信処理もない。Gradle の外部ライブラリ宣言はテスト用の JUnit のみ。端末内で完結する場合も、製品版の公開にはフォームとポリシー URL が必要。[データセーフティ](https://support.google.com/googleplay/android-developer/answer/10787469?hl=ja) |
| 保存・削除・バックアップ | Android 設定でアプリのストレージを消去するか、アンインストールすると端末内の記録が削除される。アカウント作成機能がないため、アカウント削除の申告は対象外。マニフェストに `android:allowBackup="false"` を設定している。Android 12 以降の一部端末では OS の端末間移行が行われる場合がある。[ユーザーデータ](https://support.google.com/googleplay/android-developer/answer/10144311?hl=ja)・[Android 12 のバックアップと復元](https://developer.android.com/about/versions/12/behavior-changes-12?hl=ja#backup-restore) |
| 広告 | 「広告を含まない」。現行のアプリに広告表示コード、広告 SDK、解析 SDK はない。将来の更新で広告を導入する場合は、導入する SDK の通信とデータの取り扱いを確認し、その版の提出前に広告の申告、データセーフティ、プライバシーポリシーと掲載文を更新する。対象年齢と配信先に適用される広告の要件も確認する。[アプリの審査の準備](https://support.google.com/googleplay/android-developer/answer/9859455?hl=ja)・[ユーザーデータ](https://support.google.com/googleplay/android-developer/answer/10144311?hl=ja) |
| アプリへのアクセス | ログインや会員限定機能はない。ステージはゲーム内で順に解放される。仕掛けを確認する手順は下記の「審査用メモ」を転記する。[アプリの審査の準備](https://support.google.com/googleplay/android-developer/answer/9859455?hl=ja) |
| 価格・アプリ内購入 | 初回は「無料」。購入やサブスクリプションの機能、決済 SDK はない。一度無料で公開したアプリを同じアプリ ID のまま有料ダウンロードに変更することはできない。[価格の設定](https://support.google.com/googleplay/android-developer/answer/6334373?hl=ja) |
| プライバシーポリシー | ステージ選択画面の下部にある「プライバシーポリシー」から、公開 URL を外部ブラウザーで開く。受け付けるブラウザーがない場合は、同じ URL をダイアログに表示する。Play Console にも同じ URL を登録する。[公開ポリシー](https://kmr-gks.github.io/android-indie-lab/color-sort-factory/privacy/)・[ユーザーデータ](https://support.google.com/googleplay/android-developer/answer/10144311?hl=ja) |

実装の確認箇所は `AndroidManifest.xml`、`build.gradle`、`FactoryScreen.kt`（保存先）、`GameActivity.kt`（書き込み）、`FactoryProgress.kt`（保存項目）、`SortGame.kt`（操作履歴からの盤面復元）。

## 審査用メモ

初回起動でステージ1が始まります。容器をタップして一番上のボールを選び、空の容器か一番上が同じ色の容器をタップして移します。「ヒント」を押すと移動元と移動先が表示されます。表示された順に容器をタップし、必要に応じてヒントを繰り返してください。

クリア後は「次のステージ」で先へ進みます。ステージ1〜6をクリアすると出荷順が登場するステージ7、1〜15をクリアするとコンベアが登場するステージ16、1〜25をクリアすると両方が登場するステージ26が解放されます。解放済みのステージは「ステージ選択」から開けます。

出荷順では、枠で囲まれた色から順に4個ずつそろえます。コンベアは、列をタップして先頭のボールを選び、移動先の容器をタップします。

## 開発者が決める項目

| 項目 | 判断材料と推奨案 |
| --- | --- |
| 対象年齢 | 色と記号を使う仕分けは子どもにも親しみやすく、後半では順序や手順を考える必要がある。**推奨案**として、一般向けの手順パズルとして設計・訴求する方針なら、まず13〜15歳、16〜17歳、18歳以上を候補に、遊び方の文章やストア素材が各層に合うかを確認する。子どもを対象に含める設計・訴求なら該当区分を選び、配信先の子どもの定義とファミリー ポリシーを確認する。[対象ユーザーとコンテンツ](https://support.google.com/googleplay/android-developer/answer/9867159?hl=ja) |
| コンテンツのレーティング | **推奨案**はゲームとして IARC 質問票に回答し、提出版に暴力、性的表現、ギャンブル、ユーザー間交流や購入がないことを画面と実装で確かめてから該当項目を回答する。地域別のレーティングは質問票の回答に基づいて付与される。[コンテンツのレーティング](https://support.google.com/googleplay/android-developer/answer/9859655?hl=ja) |
| カテゴリ・配信先 | **推奨案**は「ゲーム」の「パズル」。配信先は、日本語の掲載情報で案内し、問い合わせに対応できる国・地域から選ぶ。[アプリの設定](https://support.google.com/googleplay/android-developer/answer/9859152?hl=ja) |
| テストトラック | **推奨案**は内部テストで提出候補を実機確認してから、アカウントに必要なテストを進める。2023年11月13日より後に作成した個人アカウントでは、テスター12人以上が14日間連続で参加したクローズド テストを行い、製品版へのアクセスを申請する。[新規個人アカウントのテスト要件](https://support.google.com/googleplay/android-developer/answer/14151465?hl=ja) |

## 画像の要件

| 素材 | Google Play の要件と登録内容 |
| --- | --- |
| [アイコン](graphics/icon-512.png) | 512×512 px、アルファ付き32ビット PNG、上限1024 KB。ランチャーと同じ図柄を正方形に配置し、角丸と外側の影は Play 側の処理に任せる。 |
| [フィーチャー グラフィック](graphics/feature-graphic.png) | 1024×500 px、JPEG またはアルファなし24ビット PNG。主要な図柄とタイトルは端から離す。代替テキスト案「色と記号の異なるボールを仕分ける容器と Color Sort Factory のロゴ」。 |
| スマートフォン用スクリーンショット | 公開には2枚以上（スマートフォン用は2〜8枚）。JPEG またはアルファなし24ビット PNG、各辺320〜3840 px、長辺は短辺の2倍を上限とする。ゲームをスクリーンショット付きのおすすめ枠に掲載するための仕様は、縦1080×1920 px 以上の9:16、または横1920×1080 px 以上の16:9を3枚以上。 |

[プレビュー素材の要件](https://support.google.com/googleplay/android-developer/answer/9866151?hl=ja)・[アイコンのデザイン仕様](https://developer.android.com/distribute/google-play/resources/icon-design-specifications?hl=ja)・[アプリの設定](https://support.google.com/googleplay/android-developer/answer/9859152?hl=ja)

アイコンとフィーチャー グラフィックは自作。macOS でリポジトリのルートから `swift apps/color-sort-factory/google-play/graphics/generate.swift` を実行すると再生成できる。

スマートフォン用として、日本語のリリースビルドをエミュレーターでプレイして撮影した、縦1080×1920 px、アルファなし24ビット PNG の5枚を次の順に登録する。

| 掲載順 | 内容 |
| --- | --- |
| 1 | [出荷順](graphics/screenshots/01-shipping-order.png)（ステージ13の途中） |
| 2 | [コンベア](graphics/screenshots/02-conveyor.png)（ステージ22の途中） |
| 3 | [出荷順とコンベア](graphics/screenshots/03-combined.png)（ステージ26の途中） |
| 4 | [ヒント](graphics/screenshots/04-hint.png)（ステージ27の途中） |
| 5 | [ステージ選択](graphics/screenshots/05-stage-select.png)（26ステージクリア時点） |

## 提出前の確認

- [ ] 出荷順とコンベアを含む全60ステージの実装を取り込んだビルドで、両方の仕掛け、ヒント、元に戻す操作、色と記号、進捗の保存・復元、オフライン動作を実機で確認する。
- [ ] GitHub Releases の該当する `color-sort-factory-<version>.aab` を提出に使い、同じリリースの APK で動作確認する。アプリ ID、`versionCode`、署名、統合済みマニフェスト、配布用依存を確認し、実際のデータの取り扱いを申告に反映する。スマートフォン向け新規アプリは Android 16（API 36）以上が必要で、現行の `targetSdk` は37。Play App Signing を設定し、アップロード鍵で署名した AAB を提出する。[対象 API レベルの要件](https://support.google.com/googleplay/android-developer/answer/11926878?hl=ja)・[Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756?hl=ja)
- [ ] Play Console に公開済みのポリシー URL を登録し、配布用に署名した提出版からも本文を開けることを確認する。
- [ ] 提出版と上記5枚の画像が一致することを確認し、掲載文、アイコン、フィーチャー グラフィックとともに登録する。
- [ ] 対象年齢、IARC 質問票、カテゴリ、配信先を確定する。広告・価格・アプリへのアクセス・データセーフティを申告し、アカウントに適用されるテスト要件を満たしてから審査に提出する。
