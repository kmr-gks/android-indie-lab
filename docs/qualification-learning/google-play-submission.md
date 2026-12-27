# 資格学習アプリ共通の Google Play 提出ガイド

対象は公害防止管理者（水質関係）版とエネルギー管理士版。初回は無料、広告なし、アプリ内課金なし。開発者アカウントの操作と提出は開発者本人が行う。

## 申告の根拠

| 項目 | 回答の根拠と提出時の扱い |
| --- | --- |
| 政府関連の情報 | 国家資格を扱うため、詳しい説明に `.go.jp` の情報源の URL と、国・行政機関・試験実施団体を代表しない旨を必ず書く。行政アプリの申告は「いいえ」。[政府関連の情報を提供するアプリの要件](https://support.google.com/googleplay/android-developer/answer/9514050?hl=ja) |
| データセーフティ | 提出ビルドが現行の実装と同じなら、アプリによるデータの収集・共有は「なし」。学習履歴はアプリ専用の SQLite に保存し、解答中の状態は Android の画面状態に保持される。問題は同梱 JSON から読み込む。アプリと学習モジュールのマニフェストに通信権限の宣言はなく、コードに通信・送信処理はない。配布用の依存は共通学習モジュール、Kotlin 標準ライブラリとそのアノテーション依存。JUnit、外部の org.json、AndroidX Test Runner はテスト用。端末内処理のみでもフォームとポリシー URL は必要。内部テストのみに限定される場合はフォームの例外がある。[データセーフティ](https://support.google.com/googleplay/android-developer/answer/10787469?hl=ja) |
| 保存・削除・バックアップ | Android 設定でアプリのストレージを消去するか、アンインストールすると端末内のデータが削除される。アカウントの作成機能がないため、アカウント削除フローは対象外。マニフェストは `android:allowBackup="false"`。Android 12 以降の一部端末では OS の端末間移行が行われる場合がある。[ユーザーデータ](https://support.google.com/googleplay/android-developer/answer/10144311?hl=ja)・[Android 12 のバックアップと復元](https://developer.android.com/about/versions/12/behavior-changes-12?hl=ja#backup-restore) |
| 広告 | 「広告を含まない」。広告表示コードと広告 SDK がない。[アプリの審査の準備](https://support.google.com/googleplay/android-developer/answer/9859455?hl=ja) |
| アプリへのアクセス | ログイン、認証、会員限定画面がなく、審査員はすべての機能にアクセスできる。[アプリの審査の準備](https://support.google.com/googleplay/android-developer/answer/9859455?hl=ja) |
| 価格・アプリ内購入 | 初回は「無料」。購入、サブスクリプション、決済 SDK は実装されていない。[アプリの設定](https://support.google.com/googleplay/android-developer/answer/9859152?hl=ja)・[価格の設定](https://support.google.com/googleplay/android-developer/answer/6334373?hl=ja) |
| 対象年齢 | **開発者の判断が必要。** 資格試験の学習用で、各資格の専門的な問題を扱う。想定している受験者に合わせて年齢層を選ぶ。子どもを対象に含める場合はファミリー ポリシーの適用を確認する。[対象ユーザーとコンテンツ](https://support.google.com/googleplay/android-developer/answer/9867159?hl=ja) |
| コンテンツのレーティング | **開発者の判断が必要。** 固定の問題と解説、端末内の学習履歴が中心で、ユーザー投稿やユーザー間のやり取り、購入機能はない。実際に同梱する問題・解説を確認して IARC の質問票に回答する。レーティングは回答に基づいて付与される。[コンテンツのレーティング](https://support.google.com/googleplay/android-developer/answer/9859655?hl=ja) |
| プライバシーポリシー | 科目一覧の「プライバシーポリシー」に公開予定の HTTPS URL を設定済み。公開を確認してから Play Console に同じ URL を登録する。[ユーザーデータ](https://support.google.com/googleplay/android-developer/answer/10144311?hl=ja)・[アプリの審査の準備](https://support.google.com/googleplay/android-developer/answer/9859455?hl=ja) |
| テストと配信 | **開発者の判断が必要。** アカウント種別・作成日、配信先の国・地域、利用するテストトラックを確認する。2023年11月13日より後に作成した個人アカウントは、テスター12人以上が14日間連続で参加したクローズド テストを行い、製品版へのアクセスを申請する。[新規個人アカウントのテスト要件](https://support.google.com/googleplay/android-developer/answer/14151465?hl=ja)・[リリースの準備](https://support.google.com/googleplay/android-developer/answer/9859348?hl=ja) |

実装の確認箇所は、アプリと学習モジュールの `AndroidManifest.xml` と `build.gradle`、共通の `gradle/qualification-app.gradle` と学習モジュールの `StudyActivity.kt`、`StudyContent.kt`、`StudyHistory.kt`、`BlankScreenState.kt`、`BlankResultJson.kt`。

## スクリーンショットの要件

標準のスマートフォン用は2〜8枚。掲載に必要な最小枚数は2枚。JPEG またはアルファなしの24ビット PNG で、各辺は320〜3840 px、長辺は短辺の2.3倍以内。スクリーンショットを使うおすすめ掲載枠の要件は、縦1080×1920 px 以上（9:16）または横1920×1080 px 以上（16:9）の画像を4枚以上。[アプリの設定](https://support.google.com/googleplay/android-developer/answer/9859152?hl=ja)・[プレビュー素材の要件](https://support.google.com/googleplay/android-developer/answer/9866151?hl=ja)

## 提出前の共通確認

- [ ] 詳しい説明に記載した情報源の URL がすべて開けることと、国・行政機関・試験実施団体を代表しない旨の免責文があることを確認する。
- [ ] アプリ別の提出メモで指定した同一 Release の Play 用 APK と AAB を使用する。提出用 AAB のアプリ ID、`versionCode`、署名、統合済みマニフェスト、配布用依存を確認する。新規スマートフォン向けアプリの対象 API は 36 以上で、両アプリの `targetSdk` は 37。Play App Signing を設定し、アップロード鍵で署名した AAB を提出する。[対象 API レベルの要件](https://support.google.com/googleplay/android-developer/answer/11926878?hl=ja)・[Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756?hl=ja)
- [ ] プライバシーポリシーが認証なしで読めることを確認し、Play Console に登録する。APK の科目一覧からポリシーを開き、最終ビルドでのデータの扱いと申告内容を照合する。
- [ ] アプリ別の掲載文、スマートフォンのスクリーンショット、512×512 px の 32 ビット PNG アイコン（上限 1024 KB）、1024×500 px のアルファなし 24 ビット PNG フィーチャー グラフィックを登録する。[プレビュー素材の要件](https://support.google.com/googleplay/android-developer/answer/9866151?hl=ja)
- [ ] 対象年齢・質問票・配信先を確定し、広告・課金・アプリアクセスを申告する。アカウントに適用されるテスト要件を満たし、Play Console の未対応項目を確認して審査に提出する。
