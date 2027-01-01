# 水質・排水計算 の Google Play 提出資料

## Play Console に入力する内容

### アプリ名

```text
水質・排水計算 水処理の現場用
```

### 短い説明

```text
排水処理で使う汚濁負荷量、SVI、薬品注入量など8種類を計算。単位換算と途中式が見られ、結果をテキストで共有できます。
```

### 詳しい説明

```text
工場の排水処理、浄化槽の保守点検、下水処理などで使う8種類の計算を、単位換算と途中式つきで確かめられるアプリです。

濃度と水量から汚濁負荷量を求め、ばっ気槽の容量やMLSSを入力してBOD容積負荷やBOD-MLSS負荷を計算できます。活性汚泥の計算では、SV30とMLSSからSVIを求められます。槽の容量と流量を使う滞留時間の計算にも対応しています。

薬注の計算では、有効成分としての注入率と製品としての注入率を選べます。次亜塩素酸ナトリウム（次亜）などの薬液を扱う場合は、使う製品の表示やSDSで入力値を確認してください。希釈に必要な原液の量や、質量%、ppm、mg/L、g/Lの濃度換算も確認できます。

計算はオフラインで使えます。入力値、結果、途中式は「結果を共有」からテキストで共有できます。広告やアカウント登録はありません。

結果は参考値です。法令への適合判定や、運転・薬品操作の指示は行いません。現場の管理基準、製品の表示とSDSを優先してください。

計算の根拠や参考範囲の一部には、以下の埼玉県の公開資料を参照しています。本アプリは独立して開発しており、行政機関とは関係がありません。資料はアプリ内の「計算の根拠と注意」からも確認できます。

・汚水処理施設の設計にあたっての留意事項
https://www.pref.saitama.lg.jp/documents/15289/todokedenotebiki03shisetsusekkei.pdf
・汚濁負荷量測定の概要
https://www.pref.saitama.lg.jp/documents/15289/todokedenotebiki04fukaryosokutei.pdf
```

### リリースノート

#### v0.1.14

```text
<ja-JP>
・最初のリリースです
・汚濁負荷量、SVI、薬品注入量など8種類の計算に対応しています
・単位換算と途中式を確認でき、計算結果をテキストで共有できます
</ja-JP>
```

### ストアの設定

| 項目 | 入力・選択する内容 |
| --- | --- |
| 既定の言語 | 日本語（ja-JP） |
| カテゴリ | ツール |
| 価格 | 無料 |
| アプリ内課金 | なし |
| 配信国 | 日本のみ |

### アプリのコンテンツ

| 項目 | 入力・選択する内容 |
| --- | --- |
| プライバシーポリシー | `https://kmr-gks.github.io/android-indie-lab/water-calculator/privacy/` |
| アプリへのアクセス | 制限なし |
| 広告 | 広告を含まない |
| コンテンツのレーティング | IARC 質問票に回答 |
| 対象年齢 | 18歳以上のみ |
| データセーフティ | 収集なし・共有なし |
| 行政アプリ | いいえ |

### 審査用の操作手順

1. アプリを起動して「BOD容積負荷」を選びます。流入BODに「200」mg/L、1日の流入水量の単位に「m³/h」を選び、「流入水量」に「12.5」、1日の運転時間に「8」、ばっ気槽の容量に「50」m³を入力します。
2. 「計算する」を押します。「0.4 kg-BOD/(m³・日)」と、水量の換算を含む途中式が表示されます。下にスクロールして「結果を共有」を押すと Android の共有画面が開きます。共有先を選ばず戻れます。
3. 一覧に戻り「SVI」を選びます。SV30 に「200」mL/L、MLSS に「2000」mg/L を入力し「計算する」を押します。結果は「100 mL/g」です。
4. 一覧下部の「計算の根拠と注意」と「プライバシーポリシー」を開けます。外部ページの閲覧にはブラウザーとネット接続が必要です。

### 画像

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

## その他の情報

### 概要

| 項目 | 内容 |
| --- | --- |
| 掲載名 | 水質・排水計算 水処理の現場用 |
| 端末での表示名 | 水質・排水計算 |
| アプリID | `jp.androidindielab.watercalc` |
| 提出するファイル | 署名済みの通常版 `water-calculator-<version>.aab` |
| 確認に使うAPK | 同じ GitHub Release の通常版 `water-calculator-<version>.apk` |

preview 版の表示名は通常版と同じで、アプリ ID の末尾に `.preview` が付く。

### 公開状況

2027年1月1日にユーザーから公開の報告を受け、同日に Claude が日本向け・日本語の [Google Play 掲載ページ](https://play.google.com/store/apps/details?id=jp.androidindielab.watercalc) で公開を確認した。公開版は v0.1.14、ストアの最終更新日は2027年1月1日。カテゴリは「ツール」、データセーフティの表示は「共有なし・収集なし」。掲載名、短い説明、詳しい説明、リリースノートは本資料の記載と一致する。

次に提出する版はまだない。

### 申告の根拠

| 項目 | 実装と申告内容 |
| --- | --- |
| データセーフティ | 収集なし、共有なし。ネットワーク権限、サーバー、広告・解析・クラッシュ報告 SDK はない。「結果を共有」は利用者が操作し、共有先を選んだ場合だけ入力値と結果を含むテキストを渡す。利用者が想定できる明示的な操作による共有の例外に該当することを提出時に確認する。収集がなくてもフォームとポリシーの登録が必要。[データセーフティ](https://support.google.com/googleplay/android-developer/answer/10787469?hl=ja) |
| 端末内の設定 | 最後に使った単位だけを SharedPreferences の `watercalc.units` に保存する。ストレージ消去またはアンインストールで削除できる。入力と結果の履歴は保存しない。 |
| バックアップ | `allowBackup=false` でクラウドバックアップを無効にしている。Android 12 以降の一部端末では、OS の端末間移行で単位の設定が移る場合がある。[Android のバックアップ](https://developer.android.com/identity/data/autobackup) |
| 広告 | なし。 |
| アプリへのアクセス | 制限なし。アカウント、ログイン、課金なしで全8種類の計算を使える。[アプリの審査の準備](https://support.google.com/googleplay/android-developer/answer/9859455?hl=ja) |
| プライバシーポリシー | 一覧下部の「プライバシーポリシー」と根拠画面の資料リンクは外部ブラウザーで開く。Play Console の登録 URL と一致することを確認する。[公開ポリシー](https://kmr-gks.github.io/android-indie-lab/water-calculator/privacy/) |

- 工場、浄化槽、下水の処理担当者向けの実務ツールのため、対象年齢は「18歳以上のみ」と申告した。[対象ユーザーとコンテンツ](https://support.google.com/googleplay/android-developer/answer/9867159?hl=ja)
- コンテンツのレーティングは IARC 質問票に実装に沿って回答する。アプリ内に利用者同士の交流、投稿の公開、広告、購入はない。外部資料へのリンクと Android の共有機能を踏まえ、質問ごとの定義を確認する。[コンテンツのレーティング](https://support.google.com/googleplay/android-developer/answer/9859655?hl=ja)
- 行政機関との関係の申告では、行政機関による開発・委託・提携や行政サービスの提供がないことを確認する。一方で、埼玉県の資料を参照しているため、掲載文とアプリ内に出典を示し、掲載文に行政機関と関係がない旨を明記する。[行政情報を伝えるアプリの要件](https://support.google.com/googleplay/android-developer/answer/9514050?hl=ja)

### 未決定の項目

なし

### 提出前の確認

初回の提出は完了し、以下のチェックリストは次回以降の更新でも使う。アカウントに適用されるテストは[テストと提出](../../../docs/google-play/README.md#テストと提出)を参照する。

- [x] 端末での表示名「水質・排水計算」とアプリ ID `jp.androidindielab.watercalc` は2026年12月25日にユーザーが確定した。
- [x] ストア掲載名は「水質・排水計算 水処理の現場用」に確定（2026年12月25日）。
- [x] ユーザーが実機で入力、計算結果と途中式、オフラインでの計算、結果の共有、終了後に単位だけが残ることを確認した。
- [x] 製品基準の薬品注入量はTCEQ「Directed Assistance Module 2A: Establishing Appropriate Chemical Feed Rates」とアクティオ「ADP-20N型処理装置 取扱説明書」、注入率の区別と有効成分基準の式は水道技術研究センター「高濁度原水への対応の手引き」資料編と照合済み。希釈はタクミナ「次亜注入量計算」、濃度の換算はバンクーバーアイランド大学「Units of Concentration」と照合済み。詳細は[設計書の第4節](../../../docs/water-calculator/design.md#4-根拠資料)を参照。
- [ ] 公開後に対象者に近い人に試用してもらい、足りない計算や分かりにくい表示を確認する。
- [x] Claude が GitHub Release の v0.1.14 の APK と AAB を確認した。アプリ ID は `jp.androidindielab.watercalc`、versionCode は 14、versionName は 0.1.14、targetSdk は 37、要求する権限は0件。AAB の署名検証と bundletool による検証に成功し、APK と AAB の署名証明書は一致した。統合済みマニフェストに `debuggable` の指定はなく、`allowBackup=false` で、外部に公開する画面は起動画面のみ。実行時の依存は Kotlin の標準ライブラリとその注釈ライブラリのみ。
- [ ] アプリ内からプライバシーポリシーが開くことを確認する。掲載文、画像、ポリシー URL の登録内容、各申告、日本のみの配信設定を確認する。
- [ ] アカウントに必要なテストの完了を確認する。
- [x] ユーザーが v0.1.14 を Google Play の審査に提出した（2027年1月1日）。
