# 水質・排水計算 の Google Play 提出メモ

## 概要

| 項目 | 内容 |
| --- | --- |
| 掲載名 | 水質・排水計算 水処理の現場用 |
| 端末での表示名 | 水質・排水計算 |
| アプリID | `jp.androidindielab.watercalc` |
| 提出するファイル | 署名済みの通常版 `water-calculator-<version>.aab` |
| 確認に使うAPK | 同じ GitHub Release の通常版 `water-calculator-<version>.apk` |
| 価格・広告・課金 | 無料、広告なし、アプリ内課金なし |
| 配信国 | 日本のみ |
| プライバシーポリシーのURL | [公開ページ](https://kmr-gks.github.io/android-indie-lab/water-calculator/privacy/) |

日本語の[掲載文](store-listing.md)を使用する。

preview 版の表示名は通常版と同じで、アプリ ID の末尾に `.preview` が付く。

## 公開状況

この文書には公開の記録なし

## 申告の根拠

| 項目 | 実装と申告案 |
| --- | --- |
| データセーフティ | 収集なし、共有なしの申告案。ネットワーク権限、サーバー、広告・解析・クラッシュ報告 SDK はない。「結果を共有」は利用者が操作し、共有先を選んだ場合だけ入力値と結果を含むテキストを渡す。利用者が想定できる明示的な操作による共有の例外に該当することを提出時に確認する。収集がなくてもフォームとポリシーを登録する。[データセーフティ](https://support.google.com/googleplay/android-developer/answer/10787469?hl=ja) |
| 端末内の設定 | 最後に使った単位だけを SharedPreferences の `watercalc.units` に保存する。ストレージ消去またはアンインストールで削除できる。入力と結果の履歴は保存しない。 |
| バックアップ | `allowBackup=false` でクラウドバックアップを無効にしている。Android 12 以降の一部端末では、OS の端末間移行で単位の設定が移る場合がある。[Android のバックアップ](https://developer.android.com/identity/data/autobackup) |
| 広告 | なし。 |
| アプリへのアクセス | 制限なし。アカウント、ログイン、課金なしで全8種類の計算を使える。[アプリの審査の準備](https://support.google.com/googleplay/android-developer/answer/9859455?hl=ja) |
| プライバシーポリシー | 一覧下部の「プライバシーポリシー」と根拠画面の資料リンクは外部ブラウザーで開く。Play Console に同じポリシー URL を登録する。[公開ポリシー](https://kmr-gks.github.io/android-indie-lab/water-calculator/privacy/) |

## 審査用の操作手順

1. アプリを起動して「BOD容積負荷」を選びます。流入BODに「200」mg/L、1日の流入水量の単位に「m³/h」を選んで「12.5」、1日の運転時間に「8」、ばっ気槽の容量に「50」m³を入力します。
2. 「計算する」を押します。「0.4 kg-BOD/(m³・日)」と、水量の換算を含む途中式が表示されます。下にスクロールして「結果を共有」を押すと Android の共有画面が開きます。共有先を選ばず戻れます。
3. 一覧に戻り「SVI」を選びます。SV30 に「200」mL/L、MLSS に「2000」mg/L を入力し「計算する」を押します。結果は「100 mL/g」です。
4. 一覧下部の「計算の根拠と注意」と「プライバシーポリシー」を開けます。外部ページの閲覧にはブラウザーとネット接続が必要です。

## Play Console で決める項目

- 対象年齢は未決定。案は18歳以上。工場、浄化槽、下水の処理担当者向けの実務ツールとして、想定する利用者の年齢層を確定する。[対象ユーザーとコンテンツ](https://support.google.com/googleplay/android-developer/answer/9867159?hl=ja)
- コンテンツのレーティングは IARC 質問票に実装に沿って回答する。アプリ内に利用者同士の交流、投稿の公開、広告、購入はない。外部資料へのリンクと Android の共有機能を踏まえ、質問ごとの定義を確認する。[コンテンツのレーティング](https://support.google.com/googleplay/android-developer/answer/9859655?hl=ja)
- 行政機関との関係の申告では、行政機関による開発・委託・提携や行政サービスの提供がないことを確認する。一方で、埼玉県の資料を参照しているため、掲載文とアプリ内に出典を示し、掲載文に行政機関と関係がない旨を明記する。[行政情報を伝えるアプリの要件](https://support.google.com/googleplay/android-developer/answer/9514050?hl=ja)
- カテゴリは「ツール」、価格は無料、言語は日本語、配信国は日本のみ。開発者アカウントに適用されるテスト条件も確認する。[個人アカウントのテスト要件](https://support.google.com/googleplay/android-developer/answer/14151465?hl=ja)

## 画像

| 素材 | 登録するファイル |
| --- | --- |
| アイコン | [icon-512.png](graphics/icon-512.png)。512×512 px、アルファ付き32ビット PNG、1024 KB 以下。ランチャーと同じ図柄。 |
| フィーチャー グラフィック | [feature-graphic.png](graphics/feature-graphic.png)。1024×500 px、アルファなし24ビット PNG。代替テキスト案「水質・排水計算のタイトルと、BOD容積負荷の結果と途中式」。 |
| スマートフォン用スクリーンショット | 下記の5枚。 |

| 掲載順 | 画面 |
| --- | --- |
| 1 | [BOD容積負荷](graphics/screenshots/01-bod-volume-load.png)（設計書第5節の単位換算例） |
| 2 | [計算の一覧](graphics/screenshots/02-calculator-list.png) |
| 3 | [SVI](graphics/screenshots/03-svi.png)（設計書第7節 #9） |
| 4 | [薬品注入量](graphics/screenshots/04-chemical-dose.png)（設計書第7節 #14） |
| 5 | [濃度の換算](graphics/screenshots/05-concentration.png)（設計書第7節 #18） |

撮影条件と再生成手順は[画像の README](graphics/README.md)を参照。画像の規格は[画像の要件](../../../docs/google-play/README.md#画像の要件)を参照。

## 提出前の確認

- [x] 端末での表示名「水質・排水計算」とアプリ ID `jp.androidindielab.watercalc` は2026年12月25日にユーザーが確定した。
- [x] ストア掲載名は「水質・排水計算 水処理の現場用」に確定（2026年12月25日）。
- [ ] GitHub Release の通常版 APK を実機で確認する。入力、結果と途中式、オフラインでの計算、共有、終了後に単位だけが残ることを確認する。
- [x] 製品基準の薬品注入量はTCEQ「Directed Assistance Module 2A: Establishing Appropriate Chemical Feed Rates」とアクティオ「ADP-20N型処理装置 取扱説明書」、注入率の区別と有効成分基準の式は水道技術研究センター「高濁度原水への対応の手引き」資料編と照合済み。希釈はタクミナ「次亜注入量計算」、濃度の換算はバンクーバーアイランド大学「Units of Concentration」と照合済み。詳細は[設計書の第4節](../../../docs/water-calculator/design.md#4-根拠資料)を参照。
- [ ] 対象者に近い人に試用してもらい、足りない計算や分かりにくい表示を確認する。
- [ ] GitHub Release の通常版 AAB の ID、versionCode、アップロード鍵での署名、統合済みマニフェストと実行時依存を確認する。
- [ ] サイト公開後、アプリ内からプライバシーポリシーが開くことを確認する。掲載文、画像、ポリシー URL を登録し、各申告と日本のみの配信設定を確認する。
- [ ] アカウントに必要なテストを完了し、ユーザーが審査に提出する。
