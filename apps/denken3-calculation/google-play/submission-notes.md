# 電験三種 計算ドリル の Google Play 提出メモ

## 概要

| 項目 | 内容 |
| --- | --- |
| 掲載名 | 電験三種 計算ドリル |
| 端末での表示名 | 電験三種 計算ドリル |
| アプリID | `jp.androidindielab.denken3calc` |
| 提出するファイル | 署名済みの通常版 `denken3-calculation-<version>.aab` |
| 確認に使うAPK | 同じ GitHub Release の通常版 `denken3-calculation-<version>.apk` |
| 価格・広告・課金 | 無料、広告なし、アプリ内課金なし |
| 配信国 | 日本のみ |
| プライバシーポリシーのURL | [公開ページ](https://kmr-gks.github.io/android-indie-lab/denken3-calculation/privacy/) |

日本語の[掲載文](store-listing.md)を使用する。

preview 版の ID は `jp.androidindielab.denken3calc.preview`。

## 公開状況

日本語の掲載文と通常版 v0.1.6 の署名済み AAB を提出し、2026年12月27日に [Google Play](https://play.google.com/store/apps/details?id=jp.androidindielab.denken3calc) で公開されました。[v0.1.3](https://github.com/kmr-gks/android-indie-lab/releases/tag/denken3-calculation-v0.1.3) は、Android 13〜15の端末の戻る操作と電卓の小数表示に不具合があるため、提出対象外です。

## 申告の根拠

| 項目 | 実装と申告案 |
| --- | --- |
| データセーフティ | アプリによる収集なし・共有なし。通信権限、アカウント、サーバー、広告・解析・クラッシュ報告 SDK はない。学習記録は端末のアプリ専用領域に保存する。外部ブラウザーでポリシーの固定 URL を開く際、記録は渡さない。収集がなくてもフォームとポリシーを登録する。[データセーフティ](https://support.google.com/googleplay/android-developer/answer/10787469?hl=ja) |
| 端末内の記録 | 回答数、正答数、直近の正誤、復習の状態と直前の解答情報を SharedPreferences に保存する。ホームの「記録の消去」で削除できる。 |
| バックアップ | `allowBackup=false` で Android のクラウドバックアップを無効にしている。Android 12 以降の一部端末では OS の端末間移行で記録が移る場合がある。[Android のバックアップ](https://developer.android.com/identity/data/autobackup) |
| 広告・課金・アプリへのアクセス | 広告とアプリ内課金はなし。ログインや利用者登録は不要。内容確認を終えた問題は審査用アカウントなしで確認できる。 |
| 対象年齢 | 18歳以上のみ。2026年12月25日にユーザーが決定した。[対象ユーザーとコンテンツ](https://support.google.com/googleplay/android-developer/answer/9867159?hl=ja) |
| レーティング | IARC の質問票で最終判定。内容は計算問題と解説で、暴力、性的内容、賭博、交流機能、利用者の投稿はない。外部ブラウザーで開くプライバシーポリシーも踏まえて各設問に答える。[コンテンツのレーティング](https://support.google.com/googleplay/android-developer/answer/9859655?hl=ja) |
| 行政機関・試験実施団体との関係 | 国・行政機関や電気技術者試験センターによる開発・委託・提携はなく、行政サービスを扱わない。法規の問題で公的資料を参照しているため、掲載文と紹介ページに出典と独立性を明記する。[行政情報を伝えるアプリの要件](https://support.google.com/googleplay/android-developer/answer/9514050?hl=ja) |
| プライバシーポリシー | アプリのホームから開く固定 URL を Play Console に登録する。[公開ポリシー](https://kmr-gks.github.io/android-indie-lab/denken3-calculation/privacy/) |
| ストア設定 | カテゴリは「教育」、言語は日本語（ja-JP）、配信国は日本のみ、価格は無料。 |

## 審査用の操作手順

1. ホームの「10問に挑戦」を押します。五肢から1つ選び「解答する」を押すと、正答と途中式が表示されます。典型的な誤りから作った選択肢には説明が表示されます。
2. 出題画面の「電卓を開く」で四則演算や平方根を試せます。「次の問題」を押して進むと、最後に得点と問題ごとの正誤が表示されます。
3. ホームの「間違えた問題を復習」から誤答した種類を練習できます。ホームの「公式一覧」から科目ごとの式を確認できます。学習記録は「記録の消去」で削除できます。

## Play Console で決める項目

- 対象年齢は18歳以上のみ。2026年12月25日にユーザーが決定した。
- カテゴリは「教育」、言語は日本語（ja-JP）、配信国は日本のみ、価格は無料。
- IARC 質問票は「申告の根拠」に沿って回答する。共通の確認項目は[共通の公開手順](../../../docs/google-play/README.md)を参照。

## 画像

| 素材 | 登録するファイル |
| --- | --- |
| アイコン | [icon-512.png](graphics/icon-512.png)。512×512 px・32ビット PNG。 |
| フィーチャー グラフィック | [feature-graphic.png](graphics/feature-graphic.png)。1024×500 px・24ビット PNG。代替テキスト案「電験三種 計算ドリルのタイトルと、計算問題を見ながら電卓を使う画面」。 |
| スマートフォン用スクリーンショット | 下表の5枚。 |

| 掲載順 | 画面と代替テキスト案 |
| --- | --- |
| 1 | [出題](graphics/screenshots/01-question.png) — RL直列回路の電流を求める問題文と5つの選択肢 |
| 2 | [内蔵電卓](graphics/screenshots/02-calculator.png) — 抵抗12 Ωとリアクタンス16 Ωからインピーダンス20 Ωを求めた電卓 |
| 3 | [解説](graphics/screenshots/03-explanation.png) — 解答後の正答と公式、代入、途中の値 |
| 4 | [公式一覧](graphics/screenshots/04-formulas.png) — 理論の公式、記号の意味と単位 |
| 5 | [結果](graphics/screenshots/05-results.png) — 10問の得点と、問題ごとの正誤 |

撮影条件と再生成手順は[画像の README](graphics/README.md)を参照。画像の規格は[画像の要件](../../../docs/google-play/README.md#画像の要件)を参照。

## 提出前の確認

- [x] 2026年12月25日にユーザーが[例題52問](../../../docs/denken3-calculation/question-review.md)の内容を確認し、全問の公開を了承した。52ひな型を `verified` にした。
- [x] 表示名・掲載名「電験三種 計算ドリル」とアプリ ID `jp.androidindielab.denken3calc` は2026年12月25日にユーザーが確定した。
- [x] 2026年12月25日、GitHub Release v0.1.3 の通常版で4科目すべてが出題されることをエミュレーターで確認した。通常版の出題対象が52種類であることは単体テストで検査している。
- [x] 2026年12月25日、ユーザーが v0.1.3 をエミュレーターと実機で動作確認し、問題はなかった。
- [x] 2026年12月25日、v0.1.3 の通常版 AAB の versionName が `0.1.3` であり、ほかのアプリと同じ証明書のアップロード鍵で署名されていることを確認した。
- [x] 2026年12月25日、v0.1.3 の通常版 APK のアプリ ID が `jp.androidindielab.denken3calc`、versionCode が `3` であり、権限の宣言がないことを確認した。
- [x] 2026年12月25日、v0.1.3 のアプリ内リンクからブラウザーが開くことと、公開ポリシーの URL が HTTP 200 を返すことを確認した。
- [x] v0.1.3 の出題範囲と機能を掲載文・画像と照合した。4科目52種類の出題、内蔵電卓、解説、公式一覧、結果、復習の記載や画像は通常版の機能と一致する。
- [x] 2026年12月26日、v0.1.4 の公開版 APK を API 37 のエミュレーターで動かし、端末の戻る操作（ホームへの復帰と練習終了の確認）、電卓の小数表示（1÷3、√）、v0.1.3 からの更新時の学習記録の保持を確認した。同日、ユーザーが実機で戻る操作を確認し、問題はなかった。指数表示は単体テストで確認済みで、公開版の画面では未確認。
- [x] 2026年12月27日、v0.1.6 の公開版 APK のアプリ ID が `jp.androidindielab.denken3calc`、versionCode が `6`、versionName が `0.1.6` で、権限の宣言がないことを確認した。APK と AAB は v0.1.4 と同じ証明書で署名されていた。v0.1.6 はエミュレーターと実機での動作が未確認。v0.1.4 からのアプリの変更は共通ボタンの無効状態の配色のみで、[PR #68](https://github.com/kmr-gks/android-indie-lab/pull/68) で API 24 と API 37 の表示を確認した。
- [x] 2026年12月27日にユーザーから審査への提出と公開の報告を受けた。Play Console での個々の申告内容は未確認。
- [x] 2026年12月27日、Google Play での公開を確認した。

掲載文の文字数（改行・URLを含む実測）は、掲載名 10/30、短い説明 60/80、詳しい説明 714/4,000。
