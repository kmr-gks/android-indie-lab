# Google Play 提出メモ

アプリ名は「環境・エネルギー資格」、アプリ ID は `jp.androidindielab.pollutionstudy`。初回は無料、広告なし、アプリ内課金なし。開発者アカウントの操作と提出は開発者本人が行う。

## 申告の根拠

| 項目 | 回答の根拠と提出時の扱い |
| --- | --- |
| データセーフティ | 提出ビルドが現行の実装と同じなら、アプリによるデータの収集・共有は「なし」。学習履歴はアプリ専用の SQLite、最後に選んだ資格は端末内の設定、解答中の状態は Android の画面状態に保持される。問題は同梱 JSON から読み込む。アプリと学習モジュールのマニフェストに通信権限の宣言はなく、コードに通信・送信処理はない。配布用の依存は内部の学習モジュールで、JUnit、org.json の外部ライブラリ、AndroidX Test Runner はテスト用。端末内処理のみでもフォームとポリシー URL は必要。内部テストのみに限定される場合はフォームの例外がある。[データセーフティ](https://support.google.com/googleplay/android-developer/answer/10787469?hl=ja) |
| 保存・削除・バックアップ | Android 設定でアプリのストレージを消去するか、アンインストールすると端末内のデータが削除される。アカウントの作成機能がないため、アカウント削除フローは対象外。マニフェストは `android:allowBackup="false"`。Android 12 以降の一部端末では OS の端末間移行が行われる場合がある。[ユーザーデータ](https://support.google.com/googleplay/android-developer/answer/10144311?hl=ja)・[Android 12 のバックアップと復元](https://developer.android.com/about/versions/12/behavior-changes-12?hl=ja#backup-restore) |
| 広告 | 「広告を含まない」。広告表示コードと広告 SDK がない。[アプリの審査の準備](https://support.google.com/googleplay/android-developer/answer/9859455?hl=ja) |
| アプリへのアクセス | ログイン、認証、会員限定画面がなく、審査員はすべての機能にアクセスできる。[アプリの審査の準備](https://support.google.com/googleplay/android-developer/answer/9859455?hl=ja) |
| 価格・アプリ内購入 | 初回は「無料」。購入、サブスクリプション、決済 SDK は実装されていない。[アプリの設定](https://support.google.com/googleplay/android-developer/answer/9859152?hl=ja)・[価格の設定](https://support.google.com/googleplay/android-developer/answer/6334373?hl=ja) |
| 対象年齢 | **開発者の判断が必要。** 資格試験の学習用で、水質・法規・熱・電気などの専門的な問題を扱う。想定している受験者に合わせて年齢層を選ぶ。子どもを対象に含める場合はファミリー ポリシーの適用を確認する。[対象ユーザーとコンテンツ](https://support.google.com/googleplay/android-developer/answer/9867159?hl=ja) |
| コンテンツのレーティング | **開発者の判断が必要。** 固定の問題と解説、端末内の学習履歴が中心で、ユーザー投稿やユーザー間のやり取り、購入機能はない。実際に同梱する問題・解説を確認して IARC の質問票に回答する。レーティングは回答に基づいて付与される。[コンテンツのレーティング](https://support.google.com/googleplay/android-developer/answer/9859655?hl=ja) |
| プライバシーポリシー | 公開 HTTPS ページとアプリ内の導線を設置済み。科目一覧の「プライバシーポリシー」から開ける。Play Console に同じ URL を登録する。[公開プライバシーポリシー](https://github.com/kmr-gks/android-indie-lab/blob/main/docs/google-play/privacy-policy.md)・[ユーザーデータ](https://support.google.com/googleplay/android-developer/answer/10144311?hl=ja)・[アプリの審査の準備](https://support.google.com/googleplay/android-developer/answer/9859455?hl=ja) |
| テストと配信 | **開発者の判断が必要。** アカウント種別・作成日、配信先の国・地域、利用するテストトラックを確認する。2023年11月13日より後に作成した個人アカウントは、テスター12人以上が14日間連続で参加したクローズド テストを行い、製品版へのアクセスを申請する。[新規個人アカウントのテスト要件](https://support.google.com/googleplay/android-developer/answer/14151465?hl=ja)・[リリースの準備](https://support.google.com/googleplay/android-developer/answer/9859348?hl=ja) |

実装の確認箇所は、アプリと学習モジュールの `AndroidManifest.xml` と `build.gradle`、学習モジュールの `StudyActivity.kt`、`StudyContent.kt`、`StudyHistory.kt`、`BlankScreenState.kt`、`BlankResultJson.kt`。

## スクリーンショットの要件

標準のスマートフォン用は2〜8枚。掲載に必要な最小枚数は2枚。JPEG またはアルファなしの24ビット PNG で、各辺は320〜3840 px、長辺は短辺の2.3倍以内。スクリーンショットを使うおすすめ掲載枠の要件は、縦1080×1920 px 以上（9:16）または横1920×1080 px 以上（16:9）の画像を4枚以上。[アプリの設定](https://support.google.com/googleplay/android-developer/answer/9859152?hl=ja)・[プレビュー素材の要件](https://support.google.com/googleplay/android-developer/answer/9866151?hl=ja)

## 提出前の確認

- [x] 開発者が確認した27問を `verified` に更新し、[問題確認一覧](question-review.md)を再生成した。両資格の五択とエネルギー管理士の空欄問題は[掲載文](store-listing.md)どおり収録されている。
- [ ] GitHub Releases の `pollution-study-<version>-play.aab` を提出に使用し、同じ Release の `-play.apk` で提出前に端末確認を行う。両方とも `-PquestionScope=verified` でビルドされる。[リリース手順](../../README.md#リリース)
- [ ] 提出用 AAB のアプリ ID、`versionCode`、署名、統合済みマニフェスト、配布用依存を確認する。提出用ビルドの動作とデータの扱いを再確認する。新規のスマートフォン向けアプリは Android 16（API 36）以上が必要で、現行の `targetSdk` は 36。Play App Signing を設定して、アップロード鍵で署名した AAB を提出する。[対象 API レベルの要件](https://support.google.com/googleplay/android-developer/answer/11926878?hl=ja)・[Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756?hl=ja)
- [x] プライバシーポリシーを公開し、未認証で公開 URL が応答することを確認した。アプリの科目一覧に導線を設置済み。
- [ ] Play Console に公開 URL を登録し、提出ビルドのアプリ内リンクから開けることを確認する。ポリシーとデータセーフティの回答を最終ビルドと照合する。
- [x] 確認済みの問題を収録するビルドで、両資格を含む日本語のスマートフォン用スクリーンショットを5枚撮影し、表示を確認した。画像はすべて1080×1920 pxのアルファなし24ビット PNG。[撮影済みスクリーンショット](graphics/screenshots/)
- [ ] 掲載文、[スクリーンショット](graphics/screenshots/)、自作の[アイコン](graphics/icon-512.png)（512×512 px、アルファ付き32ビット PNG、上限1024 KB）、[フィーチャー グラフィック](graphics/feature-graphic.png)（1024×500 px、アルファなし24ビット PNG）を Play Console に登録する。アイコンとフィーチャー グラフィックはリポジトリのルートで `swift docs/google-play/graphics/generate.swift` を実行すると再生成できる。[プレビュー素材の要件](https://support.google.com/googleplay/android-developer/answer/9866151?hl=ja)
- [ ] 対象年齢・質問票・配信先を確定し、広告・課金・アプリアクセスを申告する。アカウントに適用されるテスト要件を満たし、Play Console の未対応項目を確認して審査に提出する。
