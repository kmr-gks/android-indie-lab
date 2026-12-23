# 資格学習アプリ MVP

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

`main` に PR がマージされると、そのマージコミットから `pollution-study` の署名済み APK と AAB をビルドし、両方を検証してから GitHub Releases の `v0.1.<実行番号>` で公開します。GitHub はフォークからの `pull_request` に署名用 Secrets を渡さないため、リリースには同じリポジトリ内のブランチからの PR を使います。

マージ前に、GitHub Actions に次の署名用 Secrets を登録してください。

- `ANDROID_KEYSTORE_BASE64`（必須） PKCS12 または JKS 形式のキーストアファイルを Base64 エンコードした値
- `ANDROID_KEYSTORE_PASSWORD`（必須） キーストアのパスワード
- `ANDROID_KEY_ALIAS`（必須） 署名鍵の別名
- `ANDROID_KEY_PASSWORD`（任意） 署名鍵のパスワード。未設定または空の場合は `ANDROID_KEYSTORE_PASSWORD` を使います。

同じ署名鍵は再発行できないため、キーストアとパスワードを安全にバックアップしてください。

通常のビルドと GitHub Releases の `-preview.apk`・`-preview.aab` は、未確認（`draft`）を含む全問を収録する動作確認用です。Google Play 提出用は、リリース署名とバージョンを設定した環境で次のコマンドを実行します。

```sh
./gradlew -PquestionScope=verified :pollution-study:bundleRelease
```

`verified` の問題と、その問題がある科目・資格だけが同梱されます。確認済みの問題が1問もない場合はビルドが失敗します。確認用の APK も作る場合は、同じ指定で `:pollution-study:assembleRelease` を実行します。

## 資格とアプリの追加

- [共通の学習基盤](shared/qualification-learning)に出題・採点・履歴・画面を置きます。
- [資格データ](content/qualifications)に資格ID、科目、問題と解説を置きます。ファイル名は資格IDに合わせ、五択の `correctAnswer` は0始まりで指定します。公開用の問題は人による確認後に `reviewStatus` を `verified` に更新します。現在の27問（公害防止管理者は五択6問、エネルギー管理士は五択14問と空欄大問7問）は独自作成のMVP検証用です。
- [アプリ設定](apps/pollution-study)でアプリID、表示名、同梱する資格と利用する資格IDを指定します。資格を追加する場合は対象のデータフォルダをアプリのアセットに登録し、`study_app.json` に資格IDを追記します。別アプリは別のアプリIDを持つアプリモジュールとして同じ学習基盤に依存させます。

科目名は各試験の実施団体の資料を参照しました。[産業環境管理協会の国家試験案内](https://www.jemai.or.jp/polconman/examination/past.html)・[省エネルギーセンターの受験の手引](https://www.eccj.or.jp/mgr1/test_guide/test_guide.pdf)
