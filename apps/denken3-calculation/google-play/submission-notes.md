# 電験三種 計算ドリルの Google Play 提出メモ

端末の表示名とストア掲載名は「電験三種 計算ドリル」、通常版のアプリ ID は `jp.androidindielab.denken3calc` です。2026年12月25日にユーザーが表示名、掲載名、アプリ ID を確定しました。preview 版の ID は `jp.androidindielab.denken3calc.preview` です。[日本語の掲載文](store-listing.md)と通常版の署名済み AAB を用意します。

## 提出前のチェックリスト

- [x] 2026年12月25日にユーザーが[例題52問](../../../docs/denken3-calculation/question-review.md)の内容を確認し、全問の公開を了承した。52ひな型を `verified` にした。
- [x] 表示名・掲載名「電験三種 計算ドリル」とアプリ ID `jp.androidindielab.denken3calc` は2026年12月25日にユーザーが確定した。
- [ ] このPRのマージ後に作られる GitHub Release で、通常版に52種類の問題が出題されることを確認する。確認までは Play Console に提出しない。
- [ ] 掲載文と画像を、提出する通常版で使える問題数・機能と照合する。
- [ ] GitHub Release の通常版 APK を実機で確認する。出題、解答、内蔵電卓、復習、記録の消去、オフラインでの学習を確認する。
- [ ] 通常版 AAB の ID、versionCode、署名、統合済みマニフェストと依存関係を確認する。
- [ ] GitHub Pages 公開後、アプリからポリシーを開く。掲載文、画像、ポリシー URL、申告と日本のみの配信設定を確認する。
- [ ] アカウントに適用される[テスト要件](https://support.google.com/googleplay/android-developer/answer/14151465?hl=ja)を満たし、ユーザーが審査に提出する。

## 申告の根拠

| 項目 | 実装と申告案 |
| --- | --- |
| データセーフティ | アプリによる収集なし・共有なし。通信権限、アカウント、サーバー、広告・解析・クラッシュ報告 SDK はない。学習記録は端末のアプリ専用領域に保存する。外部ブラウザーでポリシーの固定 URL を開く際、記録は渡さない。収集がなくてもフォームとポリシーを登録する。[データセーフティ](https://support.google.com/googleplay/android-developer/answer/10787469?hl=ja) |
| 端末内の記録 | 回答数、正答数、直近の正誤、復習の状態と直前の解答情報を SharedPreferences に保存する。ホームの「記録の消去」で削除できる。 |
| バックアップ | `allowBackup=false` で Android のクラウドバックアップを無効にしている。Android 12 以降の一部端末では OS の端末間移行で記録が移る場合がある。[Android のバックアップ](https://developer.android.com/identity/data/autobackup) |
| 広告・課金・アプリへのアクセス | 広告とアプリ内課金はなし。ログインや利用者登録は不要。内容確認を終えた問題は審査用アカウントなしで確認できる。 |
| 対象年齢 | 16〜17歳、18歳以上を案とする。高校の電気系学科の生徒や成人の受験者向けの、日本語の専門科目の計算練習である。確定時に対象と表示内容を照合する。[対象ユーザーとコンテンツ](https://support.google.com/googleplay/android-developer/answer/9867159?hl=ja) |
| レーティング | IARC の質問票で最終判定。内容は計算問題と解説で、暴力、性的内容、賭博、交流機能、利用者の投稿はない。外部ブラウザーで開くプライバシーポリシーも踏まえて各設問に答える。[コンテンツのレーティング](https://support.google.com/googleplay/android-developer/answer/9859655?hl=ja) |
| 行政機関・試験実施団体との関係 | 国・行政機関や電気技術者試験センターによる開発・委託・提携はなく、行政サービスを扱わない。法規の問題で公的資料を参照しているため、掲載文と紹介ページに出典と独立性を明記する。[行政情報を伝えるアプリの要件](https://support.google.com/googleplay/android-developer/answer/9514050?hl=ja) |
| プライバシーポリシー | アプリのホームから開く固定 URL を Play Console に登録する。[公開ポリシー](https://kmr-gks.github.io/android-indie-lab/denken3-calculation/privacy/) |
| ストア設定 | カテゴリは「教育」、言語は日本語（ja-JP）、配信国は日本のみ、価格は無料。 |

## 審査用の操作手順

1. ホームの「10問に挑戦」を押します。五肢から1つ選び「解答する」を押すと、正答と途中式が表示されます。典型的な誤りから作った選択肢には説明が表示されます。
2. 出題画面の「電卓を開く」で四則演算や平方根を試せます。「次の問題」を押して進むと、最後に得点と問題ごとの正誤が表示されます。
3. ホームの「間違えた問題を復習」から誤答した種類を練習できます。ホームの「公式一覧」から科目ごとの式を確認できます。学習記録は「記録の消去」で削除できます。

## 画像

| 素材 | 登録するファイル |
| --- | --- |
| アイコン | [icon-512.png](graphics/icon-512.png)。512×512 px・32ビット PNG。 |
| フィーチャー グラフィック | [feature-graphic.png](graphics/feature-graphic.png)。1024×500 px・24ビット PNG。代替テキスト案「電験三種 計算ドリルのタイトルと、計算問題を見ながら電卓を使う画面」。 |
| スマートフォン用スクリーンショット | 下表の5枚。preview の実画面で、1080×1920 px・24ビット PNG。 |

| 掲載順 | 画面と代替テキスト案 |
| --- | --- |
| 1 | [出題](graphics/screenshots/01-question.png) — RL直列回路の電流を求める問題文と5つの選択肢 |
| 2 | [内蔵電卓](graphics/screenshots/02-calculator.png) — 抵抗12 Ωとリアクタンス16 Ωからインピーダンス20 Ωを求めた電卓 |
| 3 | [解説](graphics/screenshots/03-explanation.png) — 解答後の正答と公式、代入、途中の値 |
| 4 | [公式一覧](graphics/screenshots/04-formulas.png) — 理論の公式、記号の意味と単位 |
| 5 | [結果](graphics/screenshots/05-results.png) — 10問の得点と、問題ごとの正誤 |

画像の再生成は[画像の README](graphics/README.md)を参照。[Google Play の画像要件](https://support.google.com/googleplay/android-developer/answer/9866151?hl=ja)
