# 公害防止管理者 水質 問題演習 の Google Play 提出資料

## Play Console に入力する内容

### アプリ名

```text
公害防止管理者 水質 問題演習
```

### 短い説明

```text
公害防止管理者（水質関係）の五択問題を解説付きで演習
```

### 詳しい説明

```text
「公害防止管理者 水質 問題演習」は、受験に向けて科目別に問題を練習できる学習アプリです。

水質関係の科目を選んで五択問題に取り組めます。回答すると採点結果、正答、解説が表示されます。

学習履歴で回答日時や正誤、正解した設問数を確認できます。問題はアプリに同梱されているため、インターネットに接続せずに学習できます。

本アプリは個人が開発した非公式の学習アプリです。国、行政機関、試験実施団体を代表するものではなく、これらの機関との提携や認可もありません。掲載する問題は本アプリ用に独自に作成したものです。

公害防止管理者の制度や試験に関する正確な情報は、次の公式の情報源でご確認ください。

・経済産業省「公害防止管理に係る取組」
https://www.meti.go.jp/policy/energy_environment/kankyokeiei/kougaiboushi/index01.html
・e-Gov法令検索「特定工場における公害防止組織の整備に関する法律」
https://laws.e-gov.go.jp/law/346AC0000000107
・産業環境管理協会「公害防止管理者等国家試験」（指定試験機関）
https://www.jemai.or.jp/polconman/examination/index.html
```

### リリースノート

#### v0.1.30

```text
<ja-JP>
・アプリのアイコンを新しくしました
</ja-JP>
```

#### v0.1.29

```text
<ja-JP>
・続けてタップしたときに、採点結果が閉じてしまうことがある問題を修正しました
・学習履歴の表示を速くしました
・古い Android で、画面下の操作ボタンが見えにくい問題を修正しました
</ja-JP>
```

### ストアの設定

| 項目 | 入力・選択する内容 |
| --- | --- |
| 既定の言語 | 日本語（ja-JP） |
| 価格 | 無料 |
| アプリ内課金 | なし |
| 配信国 | 日本のみ |

### アプリのコンテンツ

| 項目 | 入力・選択する内容 |
| --- | --- |
| プライバシーポリシー | `https://kmr-gks.github.io/android-indie-lab/pollution-study/privacy/` |
| アプリへのアクセス | 制限なし |
| 広告 | 広告を含まない |
| コンテンツのレーティング | 未決定。提出版に沿って IARC 質問票に回答。 |
| 対象年齢 | 未決定。想定する受験者に合わせて選択。 |
| データセーフティ | 収集なし・共有なし |
| 行政アプリ | いいえ |

### 審査用の操作手順

1. 科目一覧で「水質概論」を開き、最初の五択問題で「3 kg/日」を選んで「回答する」を押す。正答と計算の解説を確認する。
2. 「科目一覧へ」で戻り、「学習履歴を見る」で提出した回答を確認する。科目一覧の「プライバシーポリシー」から公開ページを開ける。

### 画像

[アイコン](graphics/icon-512.png)、[フィーチャー グラフィック](graphics/feature-graphic.png)、[スクリーンショット](graphics/screenshots/)を登録する。

フィーチャー グラフィックの代替テキスト案は「公害防止管理者 水質のタイトルと、「水質」のラベルが付いた採水びんのアイコン」。

撮影条件と再生成手順は[画像の README](graphics/README.md)を参照。画像の規格は[画像の要件](../../../docs/google-play/README.md#画像の要件)を参照。

## その他の情報

### 概要

| 項目 | 内容 |
| --- | --- |
| 掲載名 | 公害防止管理者 水質 問題演習 |
| 端末での表示名 | 公害防止管理者 水質 問題演習 |
| アプリID | `jp.androidindielab.pollutionstudy` |
| 提出するファイル | 署名済みの通常版 `pollution-study-<version>-play.aab` |
| 確認に使うAPK | 同じ GitHub Release の通常版 `pollution-study-<version>-play.apk` |

「公害防止管理者 水質 問題演習 `<version>`」（タグ `pollution-study-v<version>`）を使用する。[リリース手順](../../../README.md#リリース)

### 公開状況

通常版 v0.1.29 は [Google Play](https://play.google.com/store/apps/details?id=jp.androidindielab.pollutionstudy) で公開済み（2026年12月27日確認）。[紹介ページ](../../../site/pollution-study/index.html)

次に提出する版は v0.1.30。

### 申告の根拠

開発者が確認済みの五択6問を収録する。[問題確認一覧](../../../docs/pollution-study/question-review.md)

| 項目 | 回答の根拠と提出時の扱い |
| --- | --- |
| 政府関連の情報 | 国家資格を扱うため、詳しい説明に `.go.jp` の情報源の URL と、国・行政機関・試験実施団体を代表しない旨を必ず書く。行政アプリの申告は「いいえ」。[政府関連の情報を提供するアプリの要件](https://support.google.com/googleplay/android-developer/answer/9514050?hl=ja) |
| データセーフティ | 提出ビルドが現行の実装と同じなら、アプリによるデータの収集・共有は「なし」。学習履歴はアプリ専用の SQLite に保存し、解答中の状態は Android の画面状態に保持される。問題は同梱 JSON から読み込む。アプリと学習モジュールのマニフェストに通信権限の宣言はなく、コードに通信・送信処理はない。配布用の依存は共通学習モジュール、Kotlin 標準ライブラリとそのアノテーション依存。JUnit、外部の org.json、AndroidX Test Runner はテスト用。端末内処理のみでもフォームとポリシー URL は必要。内部テストのみに限定される場合はフォームの例外がある。[データセーフティ](https://support.google.com/googleplay/android-developer/answer/10787469?hl=ja) |
| 保存・削除・バックアップ | Android 設定でアプリのストレージを消去するか、アンインストールすると端末内のデータが削除される。アカウントの作成機能がないため、アカウント削除フローは対象外。マニフェストは `android:allowBackup="false"`。Android 12 以降の一部端末では OS の端末間移行が行われる場合がある。[ユーザーデータ](https://support.google.com/googleplay/android-developer/answer/10144311?hl=ja)・[Android 12 のバックアップと復元](https://developer.android.com/about/versions/12/behavior-changes-12?hl=ja#backup-restore) |
| 広告 | 「広告を含まない」。広告表示コードと広告 SDK がない。[アプリの審査の準備](https://support.google.com/googleplay/android-developer/answer/9859455?hl=ja) |
| アプリへのアクセス | ログイン、認証、会員限定画面がなく、審査員はすべての機能にアクセスできる。[アプリの審査の準備](https://support.google.com/googleplay/android-developer/answer/9859455?hl=ja) |
| 価格・アプリ内購入 | 初回は「無料」。購入、サブスクリプション、決済 SDK は実装されていない。[アプリの設定](https://support.google.com/googleplay/android-developer/answer/9859152?hl=ja)・[価格の設定](https://support.google.com/googleplay/android-developer/answer/6334373?hl=ja) |
| プライバシーポリシー | 科目一覧の「プライバシーポリシー」に公開予定の HTTPS URL を設定済み。公開を確認してから Play Console に同じ URL を登録する。[ユーザーデータ](https://support.google.com/googleplay/android-developer/answer/10144311?hl=ja)・[アプリの審査の準備](https://support.google.com/googleplay/android-developer/answer/9859455?hl=ja) |

実装の確認箇所は、アプリと学習モジュールの `AndroidManifest.xml` と `build.gradle`、共通の `gradle/qualification-app.gradle` と学習モジュールの `StudyActivity.kt`、`StudyContent.kt`、`StudyHistory.kt`、`BlankScreenState.kt`、`BlankResultJson.kt`。

| 項目 | 判断材料 |
| --- | --- |
| 対象年齢 | 資格試験の学習用で、各資格の専門的な問題を扱う。想定している受験者に合わせて年齢層を選ぶ。子どもを対象に含める場合はファミリー ポリシーの適用を確認する。[対象ユーザーとコンテンツ](https://support.google.com/googleplay/android-developer/answer/9867159?hl=ja) |
| コンテンツのレーティング | 固定の問題と解説、端末内の学習履歴が中心で、ユーザー投稿やユーザー間のやり取り、購入機能はない。実際に同梱する問題・解説を確認して IARC の質問票に回答する。レーティングは回答に基づいて付与される。[コンテンツのレーティング](https://support.google.com/googleplay/android-developer/answer/9859655?hl=ja) |

### 未決定の項目

- 対象年齢
- IARC 質問票の回答

### 提出前の確認

アカウント種別・作成日と使用するテストトラックを確認する。[テストと提出](../../../docs/google-play/README.md#テストと提出)

- [ ] 詳しい説明に記載した情報源の URL がすべて開けることと、国・行政機関・試験実施団体を代表しない旨の免責文があることを確認する。
- [ ] 概要で指定した同一 Release の Play 用 APK と AAB を使用する。提出用 AAB のアプリ ID、`versionCode`、署名、統合済みマニフェスト、配布用依存を確認する。新規スマートフォン向けアプリの対象 API は 36 以上で、このアプリの `targetSdk` は 37。Play App Signing を設定し、アップロード鍵で署名した AAB を提出する。[対象 API レベルの要件](https://support.google.com/googleplay/android-developer/answer/11926878?hl=ja)・[Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756?hl=ja)
- [ ] プライバシーポリシーが認証なしで読めることを確認し、Play Console に登録する。APK の科目一覧からポリシーを開き、最終ビルドでのデータの扱いと申告内容を照合する。
- [ ] 掲載文と「画像」に記載したスクリーンショット、アイコン、フィーチャー グラフィックを登録する。
- [ ] 対象年齢と質問票の回答を確定し、日本のみの配信設定を確認する。広告・課金・アプリアクセスを申告する。アカウントに適用されるテスト要件を満たし、Play Console の未対応項目を確認して審査に提出する。[テストと提出](../../../docs/google-play/README.md#テストと提出)
