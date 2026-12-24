# Roll & Escape の Google Play 提出メモ

全30ステージです。掲載名は「Roll & Escape ボール転がしパズル」、端末での表示名は「Roll & Escape」です。日本語の[掲載文](store-listing.md)を使用します。通常版のアプリ ID は `jp.androidindielab.rollescape` です。全ステージ解放済みの「R&E 試遊版」（`jp.androidindielab.rollescape.preview`）は確認用です。Google Play には通常版の AAB を提出します。

## 申告の根拠

| 項目 | 現行ビルドの実装と申告 |
| --- | --- |
| データセーフティ | 収集なし、共有なし。通常版のマニフェストにはインターネット通信権限がなく、Gradle の実行時依存はリポジトリ内の `:game-ui` のみ。JUnit はテスト専用。広告、アクセス解析、クラッシュ報告の SDK は含まれない。収集がない場合もフォームとプライバシーポリシーを登録する。[データセーフティ](https://support.google.com/googleplay/android-developer/answer/10787469?hl=ja) |
| 端末内のデータ | `RollActivity.kt` と `RollProgress.kt` は端末内の `roll.progress` に各ステージの最短タイム（計時の刻み数）と効果音のオン・オフを保存する。星と解放状況はタイムから算出する。Android の画面復元用の状態には選択画面のスクロール位置、ステージ番号とクリア結果を一時的に保持する。アプリのストレージ消去またはアンインストールで端末内の記録を削除できる。 |
| バックアップ | `AndroidManifest.xml` で `android:allowBackup="false"` を指定している。Android 12 以降の一部端末では、OS の端末間移行の対象になる場合がある。[Android のバックアップ](https://developer.android.com/identity/data/autobackup) |
| 広告・効果音 | 広告を含まない。`RollSounds.kt` は壁との衝突、落下、クリアで、端末内で合成した短い効果音を `AudioTrack` で再生する。バネは衝突音を共用する。マイクや外部音源は使わない。 |
| アプリへのアクセス | ログイン、アカウント登録、会員制限なし。後続ステージはゲーム内のクリアで順に解放する。確認手順は下記を使用する。[アプリの審査の準備](https://support.google.com/googleplay/android-developer/answer/9859455?hl=ja) |
| プライバシーポリシー | ステージ選択の「プライバシーポリシー」から公開ページを外部ブラウザーで開く。対応アプリがない端末ではダイアログに URL を表示する。Play Console にも同じ URL を登録する。[公開ポリシー](https://kmr-gks.github.io/android-indie-lab/roll-escape/privacy/) |

## 審査用メモ

1. 初回起動時のステージ選択で「1」を押します。盤面の中央付近に触れ、そのまま右上へドラッグします。右より上への移動量を少し大きくし、指を止めて傾きを保つと、左下のスタートから右上の旗へボールが転がります。指を離すと傾きが戻ります。
2. 出口に着くとクリア結果と星が表示されます。「次のステージ」でステージ2を開きます。左下のスタートから右へ転がし、横壁の右端を越えてから上へ傾けると、右上の出口に着きます。「ステージ選択」で戻るとステージ1の星とステージ2の解放を確認できます。
3. 続けてクリアすると、ステージ3に穴、ステージ4に縞模様の往復する壁、ステージ5に矢印の加速床が登場します。穴に落ちるとスタートに戻り、加速床に乗ると矢印の向きに加速します。プレイ中の「一時停止」で計時が止まり、「再開」で続けられます。
4. ステージ14では3連の矢印がある坂に進むと押し戻されます。右側のバネに当てて左に弾かれた勢いで坂を越えます。ステージ18では扉を矢印の向きに通過できます。
5. ステージ選択で「効果音 オン／オフ」を切り替えられます。同じ画面の「プライバシーポリシー」は外部ブラウザーで開きます。

## 開発者が決める項目

- 対象年齢と配信先。指のドラッグとタイム計測を使うパズルとして、実際に想定する年齢層と国・地域を選ぶ。子どもを対象に含める場合は該当するファミリー ポリシーを確認する。[対象ユーザーとコンテンツ](https://support.google.com/googleplay/android-developer/answer/9867159?hl=ja)
- コンテンツのレーティング。ゲームとして IARC 質問票に回答する。提出版ではボールが穴に落ちる表現があり、人物や対人機能、ギャンブル、購入はない。[コンテンツのレーティング](https://support.google.com/googleplay/android-developer/answer/9859655?hl=ja)
- カテゴリと価格。カテゴリ候補は「ゲーム」の「パズル」。現行実装にはアプリ内購入や定期購入がなく、ダウンロード価格は開発者が決める。一度無料で配信したアプリは同じ ID で有料ダウンロードに切り替えられない。[価格の設定](https://support.google.com/googleplay/android-developer/answer/6334373?hl=ja)
- テストトラック。アカウントに適用されるテスト条件を確認する。2023年11月13日より後に作成された個人アカウントでは、12人以上が14日間連続で参加するクローズド テストを行い、製品版へのアクセスを申請する。[新規個人アカウントのテスト要件](https://support.google.com/googleplay/android-developer/answer/14151465?hl=ja)

## 画像の要件

| 素材 | 登録するファイル |
| --- | --- |
| アイコン | [icon-512.png](graphics/icon-512.png)。512×512 px、アルファ付き32ビット PNG、1024 KB 以下。ランチャーと同じ図柄。 |
| フィーチャー グラフィック | [feature-graphic.png](graphics/feature-graphic.png)。1024×500 px、アルファなし24ビット PNG。代替テキスト案「Roll & Escape のタイトルと、穴、加速床、ゴールの緑の旗がある盤面」。 |
| スマートフォン用スクリーンショット | 下記の5枚を登録する。すべて日本語の通常版リリース APK を操作して撮った縦1080×1920 px のアルファなし24ビット PNG。Google Play にはスマートフォン用として2〜8枚を登録できる。 |

アイコンとフィーチャー グラフィックは自作です。macOS でリポジトリのルートから `swift apps/roll-escape/google-play/graphics/generate.swift` を実行すると再生成できます。[Google Play の画像要件](https://support.google.com/googleplay/android-developer/answer/9866151?hl=ja)

| 掲載順 | 画面 |
| --- | --- |
| 1 | [穴](graphics/screenshots/01-holes.png)（ステージ3） |
| 2 | [バネと坂](graphics/screenshots/02-spring.png)（ステージ14） |
| 3 | [一方通行の扉](graphics/screenshots/03-gate.png)（ステージ18） |
| 4 | [仕掛けの組み合わせ](graphics/screenshots/04-combined.png)（ステージ30。往復する壁、扉、バネと坂） |
| 5 | [ステージ選択](graphics/screenshots/05-stage-select.png)（クリア記録あり） |

## 提出前の確認

- [ ] GitHub Releases の配布用 APK を実機で確認し、同じリリースの `roll-escape-<version>.aab` を提出する。アプリ ID、versionCode、アップロード鍵での署名、統合済みマニフェスト、実行時依存を照合する。現行の targetSdk は 37。[対象 API レベル](https://support.google.com/googleplay/android-developer/answer/11926878?hl=ja)・[Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756?hl=ja)
- [ ] アカウントなしで遊べること、進捗と効果音の設定が再起動後も残ること、効果音とオフラインでのプレイを実機で確認する。
- [ ] 公開後にアプリ内リンクからポリシー本文が開くことを確認し、Play Console に URL を登録する。
- [ ] 掲載文と画像を登録し、広告・アクセス・データセーフティを申告する。対象年齢、レーティング、配信先と価格を確定し、該当するテストを完了してから審査に提出する。
