# Android Indie Lab

## 資格学習アプリ

公害防止管理者（水質関係）とエネルギー管理士（必須基礎・熱分野・電気分野）を収録しています。資格と科目を選んで問題に回答し、採点・解説・資格別の学習履歴を確認できます。両資格に五択問題を、エネルギー管理士の必須基礎・熱分野・電気分野に空欄問題を収録しています。問題は端末に同梱し、履歴はアプリ内のSQLiteに保存します。学習時のネット接続は不要です。

## ビルドと確認

Android Studioでリポジトリのルートを開き、`pollution-study` を起動します。コマンドラインではJDK 17以上とAndroid SDK Platform 36、Build-Tools 36.0.0を用意して実行します。

```sh
./gradlew :pollution-study:assembleDebug
./gradlew :pollution-study:installDebug
```

1. 水質概論を選び、最初の問題で「3 kg/日」を選択して回答する。正解と計算の解説が表示される。
2. 次の問題で「1 倍」を選択して回答する。不正解、正答の「10 倍」、解説が表示される。
3. 科目一覧から学習履歴を開く。2件の提出と2設問中1問正解が表示され、アプリを終了して開き直しても履歴が残る。

## 自動テストと CI

リポジトリのルートで `./gradlew testDebugUnitTest` を実行すると、エミュレーターなしで JVM 単体テストを実行できます。

計装テストは、エミュレーターを起動してリポジトリのルートから `./gradlew :qualification-learning:connectedDebugAndroidTest` で実行します。CI では計装テストを実行しません。

GitHub Actions は全ブランチへの push で `./gradlew lintDebug` を実行します。`./gradlew testDebugUnitTest assembleDebug` は PR の新規作成時（`opened`）にのみ実行します。

## リリース

ゲーム専用ファイルだけを変更した PR を除き、`main` に PR がマージされると、そのマージコミットから `pollution-study` の署名済み APK と AAB を用途別にビルドし、4ファイルを検証してから GitHub Releases の `v0.1.<実行番号>` で公開します。GitHub はフォークからの `pull_request` に署名用 Secrets を渡さないため、リリースには同じリポジトリ内のブランチからの PR を使います。

マージ前に、GitHub Actions に次の署名用 Secrets を登録してください。

- `ANDROID_KEYSTORE_BASE64`（必須） PKCS12 または JKS 形式のキーストアファイルを Base64 エンコードした値
- `ANDROID_KEYSTORE_PASSWORD`（必須） キーストアのパスワード
- `ANDROID_KEY_ALIAS`（必須） 署名鍵の別名
- `ANDROID_KEY_PASSWORD`（任意） 署名鍵のパスワード。未設定または空の場合は `ANDROID_KEYSTORE_PASSWORD` を使います。

同じ署名鍵は再発行できないため、キーストアとパスワードを安全にバックアップしてください。

- `pollution-study-<version>-play.aab` を Google Play に提出します。同じ収録範囲の `pollution-study-<version>-play.apk` は提出前の端末確認に使います。CI は両ファイルの署名と、同梱される問題が1問以上あり、すべて `verified` であることを検証します。
- `pollution-study-<version>-preview.apk` と `pollution-study-<version>-preview.aab` は全問を収録する動作確認用です。今後追加する未確認（`draft`）の問題も収録します。現在の27問はすべて確認済みです。

手元で Play 用のビルドを作る場合は、リリース署名とバージョンを設定した環境で次のコマンドを実行します。

```sh
./gradlew -PquestionScope=verified :pollution-study:bundleRelease :pollution-study:assembleRelease
```

`verified` の問題と、その問題がある科目・資格だけが同梱されます。確認済みの問題が1問もない場合はビルドが失敗します。

プライバシーポリシーはアプリの科目一覧から開けます。公開 URL と提出手順は[提出メモ](docs/google-play/submission-notes.md)を、ストア掲載用の日本語画像は[スクリーンショット](docs/google-play/graphics/screenshots/)を参照してください。[公開プライバシーポリシー](https://kmr-gks.github.io/android-indie-lab/pollution-study/privacy/)

## 資格とアプリの追加

- [共通の学習基盤](shared/qualification-learning)に出題・採点・履歴・画面を置きます。
- [資格データ](content/qualifications)に資格ID、科目、問題と解説を置きます。ファイル名は資格IDに合わせ、五択の `correctAnswer` は0始まりで指定します。公開用の問題は人による確認後に `reviewStatus` を `verified` に更新します。現在の27問（公害防止管理者は五択6問、エネルギー管理士は五択14問と空欄大問7問）は本アプリ用に独自に作成した問題です。
- [アプリ設定](apps/pollution-study)でアプリID、表示名、同梱する資格と利用する資格IDを指定します。資格を追加する場合は対象のデータフォルダをアプリのアセットに登録し、`study_app.json` に資格IDを追記します。別の資格学習アプリは別のアプリIDを持つアプリモジュールとして同じ学習基盤に依存させます。

科目名は各試験の実施団体の資料を参照しました。[産業環境管理協会の国家試験案内](https://www.jemai.or.jp/polconman/examination/past.html)・[省エネルギーセンターの受験の手引](https://www.eccj.or.jp/mgr1/test_guide/test_guide.pdf)

## Color Sort Factory

3〜7色のボールを、容器ごとに同じ色4個ずつに仕分けるパズルです。一番上のボールを1個ずつ、空の容器か、一番上が同じ色で空きがある容器に移せます。固定の30ステージがあり、クリアすると次が解放されます。遊びかけの盤面と「元に戻す」の履歴、クリア状況と自己最少手数は端末内に保存されます。「ヒント」ではクリアにつながる移動元と移動先が分かります。

```sh
./gradlew :color-sort-factory:assembleDebug
./gradlew :color-sort-factory:installDebug
```

ステージを再生成するには、リポジトリのルートで `python3 apps/color-sort-factory/tools/generate_stages.py` を実行します。固定シードで候補を作り、最短手数を調べて `Stages.kt` 用のデータを標準出力に出します。アップデートでは、公開済みの番号と容器の並びを維持します。

ゲーム本体、ゲーム用のリリース workflow、共通の Gradle 設定の変更を含む PR が `main` にマージされると、マージコミットから資格アプリと同じ鍵で APK と AAB を署名し、検証後に `color-sort-factory-v0.1.<実行番号>` で公開します。添付は `color-sort-factory-<version>.apk` と `color-sort-factory-<version>.aab` です。GitHub Releases の Latest は資格アプリのリリースを指します。
