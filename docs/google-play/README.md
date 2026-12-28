# Google Play の公開資料

各アプリの公開資料を次の構成で置く。このガイドは `docs/google-play/README.md` に置く。問題を収録するアプリは、問題確認一覧も用意する。

```text
apps/<app>/google-play/
├── submission.md
└── graphics/
    ├── README.md
    ├── icon.svg
    ├── icon-monochrome.svg
    ├── icon-512.png
    ├── feature-graphic.png
    └── screenshots/
docs/<app>/question-review.md
```

`submission.md` の見出しは、すべてのアプリで次の順序と階層に揃える。

```text
# <端末でのアプリ名> の Google Play 提出資料

## Play Console に入力する内容
### アプリ名
### 短い説明
### 詳しい説明
### リリースノート
### ストアの設定
### アプリのコンテンツ
### 審査用の操作手順
### 画像

## その他の情報
### 概要
### 公開状況
### 申告の根拠
### 未決定の項目
### 提出前の確認
```

- 「アプリ名」には Play の掲載名を書く。「アプリ名」「短い説明」「詳しい説明」の本文は、それぞれ `text` のコードブロックに置く。
- 「ストアの設定」と「アプリのコンテンツ」は表にし、入力・選択する内容を書く。ポリシー URL はそのまま転記できる形で示す。申告の理由や実装は「申告の根拠」に書く。未決定の入力欄にはその旨を記し、案があれば添える。
- 「画像」にはアップロードする素材、代替テキスト案、画像の README へのリンクを置く。
- 「概要」には掲載名、端末での表示名、アプリ ID、提出する AAB、確認に使う APK、該当する場合は preview 版の ID などを書く。「公開状況」には確認日、公開済みの版や審査の状況、次に提出する版を記録する。
- 「未決定の項目」にはユーザーの判断を待っている項目を書く。該当項目がなければ「なし」とする。「提出前の確認」にはチェックリストと、記録があれば掲載文の文字数を置く。
- `graphics/README.md` に撮影条件と再生成手順を記録する。スクリーンショットには `01-` から掲載順に番号を付ける。画像生成スクリプトや原稿も `graphics/` に置ける。
- 資格学習2アプリの問題確認一覧は、ルートで `python3 tools/qualification-play/generate_question_review.py` を実行して生成し、同じコマンドに `--check` を付けて照合する。

## リリースノートの更新

- 利用者に見える変更をする PR では、同じ PR で、まだ公開していない一番新しい版の節に、直前に公開した版からの変更を追記する。
- 新しい版を上に置き、見出しは `#### v<版>` とする。バージョン番号はマージ時に決まるため、新しい節が必要なら `#### 次の版` とし、リリース後の文書更新で番号に置き換える。
- 本文は `text` のコードブロックに置き、`<ja-JP>` と `</ja-JP>` はそれぞれ独立した行に書く。1言語500文字以内とし、宣伝や利用者に行動を求める文は書かない。[リリースノートの要件](https://support.google.com/googleplay/android-developer/answer/9859348?hl=ja)

## 配信設定と申告

- 配信国は日本のみとする。対象年齢は想定する利用者に合わせてユーザーが決める。子どもを対象に含める場合はファミリー ポリシーを確認する。[アプリの設定](https://support.google.com/googleplay/android-developer/answer/9859152?hl=ja)・[対象ユーザーとコンテンツ](https://support.google.com/googleplay/android-developer/answer/9867159?hl=ja)・[ファミリー ポリシー](https://support.google.com/googleplay/android-developer/answer/9893335?hl=ja)
- 対象年齢の選択と IARC のコンテンツ レーティングは別の申告。提出版の内容と機能に沿って質問票に回答し、回答に基づく地域別のレーティングを確認する。[コンテンツ レーティング](https://support.google.com/googleplay/android-developer/answer/9859655?hl=ja)
- 広告、購入、アプリへのアクセス、データセーフティは、提出するビルドに合わせて申告する。端末内だけで処理するアプリもフォームとプライバシーポリシー URL を登録する。内部テストのみに限定する場合はデータセーフティ フォームの例外がある。[アプリの審査準備](https://support.google.com/googleplay/android-developer/answer/9859455?hl=ja)・[データセーフティ](https://support.google.com/googleplay/android-developer/answer/10787469?hl=ja)
- アプリごとのプライバシーポリシーは GitHub Pages で公開する。認証なしで本文が読めることを確認し、アプリ内から開く HTTPS URL と同じ URL を Play Console に登録する。提出版でのデータの扱いと本文・申告を照合する。[ユーザーデータ](https://support.google.com/googleplay/android-developer/answer/10144311?hl=ja)
- 無料で公開したアプリは、同じアプリ ID で有料ダウンロードに切り替えられない。[価格の設定](https://support.google.com/googleplay/android-developer/answer/6334373?hl=ja)

## 画像の要件

| 素材 | 要件 |
| --- | --- |
| アイコン | 512×512 px、アルファ付き32ビット PNG、1024 KB 以下。角丸と外側の影は Play 側で処理される。 |
| フィーチャー グラフィック | 1024×500 px、JPEG またはアルファなし24ビット PNG。主要な図柄と文字は端から離す。 |
| スマートフォン用スクリーンショット | 2〜8枚。JPEG またはアルファなし24ビット PNG。各辺320〜3840 px、長辺は短辺の2.3倍以内。 |

スマートフォン用のスクリーンショットだけで公開できる。タブレット用と Chromebook 用は任意。追加する場合は各4〜8枚、横16:9または縦9:16、各辺1080 px以上。Wear OS と Android TV 用は、それぞれの端末に配信する場合だけ必要。[プレビュー素材の要件（英語）](https://support.google.com/googleplay/android-developer/answer/9866151?hl=en)

スクリーンショットを使うおすすめ枠の要件は、縦1080×1920 px 以上の9:16、または横1920×1080 px 以上の16:9で、アプリは4枚以上、ゲームは3枚以上。各画像の内容を伝える代替テキストを用意する。[プレビュー素材の要件](https://support.google.com/googleplay/android-developer/answer/9866151?hl=ja)・[アイコンのデザイン仕様](https://developer.android.com/distribute/google-play/resources/icon-design-specifications?hl=ja)

## テストと提出

1. アプリ別の提出資料で指定した同一の GitHub Release の通常版 APK と AAB を使う。APK で動作を確認し、AAB のアプリ ID、バージョン、署名、統合済みマニフェスト、配布用依存と、提出時に適用されるターゲット API 要件を確認する。Play App Signing を設定し、アップロード鍵で署名した AAB を提出する。[対象 API レベルの要件](https://support.google.com/googleplay/android-developer/answer/11926878?hl=ja)・[Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756?hl=ja)
2. Play Console に掲載文、アイコン、フィーチャー グラフィック、スクリーンショットを登録する。提出版との一致、ポリシー URL、価格、対象年齢、レーティング、配信先と各申告を確認する。
3. 必要に応じて内部テストで提出候補を確認し、アカウント種別と作成日、アプリに適用されるテスト条件を確認する。2023年11月13日より後に作成した個人アカウントでは、テスター12人以上が14日間連続で参加するクローズド テストを行い、製品版へのアクセスを申請する。[新しい個人アカウントのテスト要件](https://support.google.com/googleplay/android-developer/answer/14151465?hl=ja)
4. Play Console の未対応項目を確認する。登録、申告、審査への提出と公開、支払い、規約への同意、本人確認はユーザーが行う。[リリースの準備](https://support.google.com/googleplay/android-developer/answer/9859348?hl=ja)
