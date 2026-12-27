# 折り本・コピー本メーカー の Google Play 提出メモ

## 概要

| 項目 | 内容 |
| --- | --- |
| 掲載名 | 折り本・コピー本メーカー 中綴じ面付け |
| 端末での表示名 | 折り本・コピー本メーカー |
| アプリID | `jp.androidindielab.booklet` |
| 提出するファイル | 署名済みの通常版 `booklet-maker-<version>.aab` |
| 確認に使うAPK | 同じ GitHub Release の通常版 `booklet-maker-<version>.apk` |
| 価格・広告・課金 | 無料、広告なし、アプリ内課金なし |
| 配信国 | 日本のみ |
| プライバシーポリシーのURL | [公開ページ](https://kmr-gks.github.io/android-indie-lab/booklet-maker/privacy/) |

日本語の[掲載文](store-listing.md)を使用する。

カテゴリは「ツール」。掲載の既定言語は日本語（ja-JP）で、追加の翻訳素材は登録しない。[紹介ページ](https://kmr-gks.github.io/android-indie-lab/booklet-maker/)

## 公開状況

この文書には公開の記録なし

## 申告の根拠

| 項目 | 回答案と根拠 |
| --- | --- |
| プライバシーポリシー | [公開ページ](https://kmr-gks.github.io/android-indie-lab/booklet-maker/privacy/) を登録する。アプリ内でもホームから同じ URL を開ける。 |
| データセーフティ | 収集なし・共有なし。原稿のコピー、面付けと表示、印刷設定の保存は端末内。アプリのサーバーや分析SDKはない。ファイルの保存・共有は利用者が明示的に選ぶ操作で、選んだアプリやサービスへ渡ることが利用者に分かる。Google Play の利用者が開始した共有の例外に当たる。 |
| 広告 | 「広告なし」。広告の表示、広告SDK、広告 ID の権限がない。 |
| アプリへのアクセス | すべての機能を利用可能。ログイン、アカウント、課金による制限はない。「見本で試す」で原稿を用意せずに基本機能を確認できる。アカウント作成がないため、アカウント削除の手続きもない。 |
| コンテンツ レーティング | IARC の質問票でユーティリティの機能を申告する。同梱の見本はページ番号と印刷方向の確認用。投稿・公開・チャット機能はなく、利用者の手元のPDFやPNG・JPEGを加工し、Androidの共有画面から書き出しを渡せる。共有機能の扱いは、提出時に質問票の設問に沿って回答する。最終レーティングは回答後に確認する。 |
| 権限 | デバッグ版・リリース版のAPKの要求権限は0件。原稿の選択と書き出し先の指定は Android のファイル選択機能を使用。共有では選んだPDFのURIに一時的な読み取り許可を付与する。通信、広範なファイルアクセス、写真・動画、広告 ID に関する権限の申告は、このビルドの構成では不要。 |
| Android 対応 | 最小 API 24、ターゲット API 37。提出時に Play Console で署名済みAABのターゲット API と適用要件を確認する。 |

公式資料は [アプリの審査準備](https://support.google.com/googleplay/android-developer/answer/9859455?hl=ja)、[データセーフティ](https://support.google.com/googleplay/android-developer/answer/10787469?hl=ja)、[ユーザーデータ](https://support.google.com/googleplay/android-developer/answer/10144311?hl=ja)、[コンテンツ レーティング](https://support.google.com/googleplay/android-developer/answer/9859655?hl=ja)、[ターゲット API](https://support.google.com/googleplay/android-developer/answer/11926878?hl=ja) を参照。

## 審査用の操作手順

1. ホームで「見本で試す」を押す。8ページの見本が読み込まれ、「本の作り方を設定」が開く。
2. 作り方を「中綴じ」、綴じ方向を「右綴じ（縦書き・漫画）」、用紙を「A4」、書き出す範囲を「すべて」にする。「仕上がりを確認」を押す。
3. 「本の順」で「次へ」を押し、右に2ページ目、左に3ページ目があることを確認する。「用紙の順」に切り替え、両面印刷に使う4面を確認する。
4. 「保存」で Android の保存画面を開き、端末内の保存場所を選ぶ。「共有」では Android の共有先一覧が開く。
5. 「設定に戻る」で「8ページ折り本」を選んで再度「仕上がりを確認」を押す。「用紙の順」で1面を確認し、「印刷と折り方」で折り目と切り込みの図を確認する。
6. ホームに戻り、「画像を選ぶ」で端末にあるPNG・JPEGを複数選ぶ。「ページの順番」でサムネイルを見ながら前後に移動し、「この順番で進む」を押す。設定で印刷解像度を確認し、同じ手順で印刷用PDFを保存・共有する。

## Play Console で決める項目

2026年12月25日に、ユーザーが Google Play の対象年齢を「18歳以上のみ」と決定した。原稿を自分で用意して印刷・製本する人向けの実用ツールであるため、Play Console では「18歳以上」だけを選択する。

Play Console の「未成年のアクセスを制限する」設定は、年齢制限が必要な内容がないため「制限しない」を案とし、提出時にユーザーが確認する。

対象年齢と IARC のコンテンツ レーティングは別の申告。公式資料は [ターゲット ユーザーとアプリのコンテンツ](https://support.google.com/googleplay/android-developer/answer/9867159?hl=ja) と [ファミリー ポリシー](https://support.google.com/googleplay/android-developer/answer/9893335?hl=ja) を参照。

## 画像

| 素材 | ファイル | 内容 |
| --- | --- | --- |
| アイコン 512×512 | [icon-512.png](graphics/icon-512.png) | 赤い背景に、ページ番号と折り線が印刷された用紙 |
| フィーチャー グラフィック 1024×500 | [feature-graphic.png](graphics/feature-graphic.png) | アプリ名、ページ番号入りの用紙を描いたアイコン、本の見開き画面 |
| スマートフォン 1 | [01-book-spread.png](graphics/screenshots/01-book-spread.png) | 右綴じの本を見開きで確認 |
| スマートフォン 2 | [02-folded-sheet.png](graphics/screenshots/02-folded-sheet.png) | 8ページ折り本の片面印刷用紙 |
| スマートフォン 3 | [03-saddle-settings.png](graphics/screenshots/03-saddle-settings.png) | 中綴じの作り方、綴じ方向、用紙、出力範囲 |
| スマートフォン 4 | [04-folding-guide.png](graphics/screenshots/04-folding-guide.png) | 8ページ折り本の折り目と切り込みの図 |
| スマートフォン 5 | [05-cover-sheet.png](graphics/screenshots/05-cover-sheet.png) | 表紙だけを書き出すときの用紙の表 |
| スマートフォン 6 | [06-image-order.png](graphics/screenshots/06-image-order.png) | PNG原稿のサムネイルとページの並べ替え |

撮影条件と再生成手順は[画像の README](graphics/README.md)を参照。画像の規格は[画像の要件](../../../docs/google-play/README.md#画像の要件)を参照。

## 提出前の確認

- [x] 掲載名と短い説明の文字数、掲載用PNGの寸法・アルファ・容量を確認する。
- [x] デバッグ版とリリース版のAPKで要求権限が0件であることを確認する。
- [ ] 家庭用プリンターやコンビニで実際に印刷して折り、綴じ方向、天地、表裏の位置、切り込みを確認する。
- [ ] GitHub Pages 公開後、紹介ページとポリシーがログインなしで開くことを確認する。アプリのホームからも確認する。
- [ ] 署名済みの公開用AABのアプリID、署名、バージョン、Play Console の検証結果を確認する。
- [x] ユーザーが対象年齢を「18歳以上のみ」と決定した。
- [ ] ユーザーが Play Console で対象年齢を選択し、「未成年のアクセスを制限する」設定を確認する。データセーフティ、アプリのコンテンツ、IARC 質問票を記入する。
- [ ] 日本だけを配信先に指定する。価格、既定言語、連絡先メール、ウェブサイト、掲載文と画像を登録する。
- [ ] アカウントとアプリに適用されるテスト条件を Console で確認する。該当する個人アカウントでは12人以上が14日間連続で参加したクローズドテストを行い、製品版へのアクセスを申請する。[新しい個人アカウントのテスト要件](https://support.google.com/googleplay/android-developer/answer/14151465?hl=ja)
- [ ] ユーザーが Play Console で審査へ提出し、公開する。
