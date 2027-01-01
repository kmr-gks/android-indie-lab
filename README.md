# Android Indie Lab

## 最新版のAPKとAAB

| アプリ | 通常 | Preview | AAB | 履歴 |
| --- | --- | --- | --- | --- |
| 公害防止（水質） | [APK](https://kmr-gks.github.io/android-indie-lab/download/?file=pollution-study.apk) | [APK](https://kmr-gks.github.io/android-indie-lab/download/?file=pollution-study-preview.apk) | [AAB](https://kmr-gks.github.io/android-indie-lab/download/?file=pollution-study.aab) | [一覧](https://github.com/kmr-gks/android-indie-lab/releases?q=%22pollution-study-v0%22&expanded=true) |
| エネルギー管理士 | [APK](https://kmr-gks.github.io/android-indie-lab/download/?file=energy-manager.apk) | [APK](https://kmr-gks.github.io/android-indie-lab/download/?file=energy-manager-preview.apk) | [AAB](https://kmr-gks.github.io/android-indie-lab/download/?file=energy-manager.aab) | [一覧](https://github.com/kmr-gks/android-indie-lab/releases?q=%22energy-manager-v0%22&expanded=true) |
| Color Sort Factory | [APK](https://kmr-gks.github.io/android-indie-lab/download/?file=color-sort-factory.apk) | [APK](https://kmr-gks.github.io/android-indie-lab/download/?file=color-sort-factory-preview.apk) | [AAB](https://kmr-gks.github.io/android-indie-lab/download/?file=color-sort-factory.aab) | [一覧](https://github.com/kmr-gks/android-indie-lab/releases?q=%22color-sort-factory-v0%22&expanded=true) |
| Roll & Escape | [APK](https://kmr-gks.github.io/android-indie-lab/download/?file=roll-escape.apk) | [APK](https://kmr-gks.github.io/android-indie-lab/download/?file=roll-escape-preview.apk) | [AAB](https://kmr-gks.github.io/android-indie-lab/download/?file=roll-escape.aab) | [一覧](https://github.com/kmr-gks/android-indie-lab/releases?q=%22roll-escape-v0%22&expanded=true) |
| 水質・排水計算 | [APK](https://kmr-gks.github.io/android-indie-lab/download/?file=water-calculator.apk) | [APK](https://kmr-gks.github.io/android-indie-lab/download/?file=water-calculator-preview.apk) | [AAB](https://kmr-gks.github.io/android-indie-lab/download/?file=water-calculator.aab) | [一覧](https://github.com/kmr-gks/android-indie-lab/releases?q=%22water-calculator-v0%22&expanded=true) |
| 折り本・コピー本 | [APK](https://kmr-gks.github.io/android-indie-lab/download/?file=booklet-maker.apk) | [APK](https://kmr-gks.github.io/android-indie-lab/download/?file=booklet-maker-preview.apk) | [AAB](https://kmr-gks.github.io/android-indie-lab/download/?file=booklet-maker.aab) | [一覧](https://github.com/kmr-gks/android-indie-lab/releases?q=%22booklet-maker-v0%22&expanded=true) |
| 電験三種 計算ドリル | [APK](https://kmr-gks.github.io/android-indie-lab/download/?file=denken3-calculation.apk) | [APK](https://kmr-gks.github.io/android-indie-lab/download/?file=denken3-calculation-preview.apk) | [AAB](https://kmr-gks.github.io/android-indie-lab/download/?file=denken3-calculation.aab) | [一覧](https://github.com/kmr-gks/android-indie-lab/releases?q=%22denken3-calculation-v0%22&expanded=true) |

AAB は Google Play への提出用で、端末には直接インストールできません。

- 公害防止（水質）とエネルギー管理士の通常版は確認済みの問題を収録し、preview 版は未確認の問題も収録します。両版のアプリ ID と署名は同じで、インストールすると上書きになります。
- ほかの5アプリの preview 版は動作確認用です。アプリ ID に `.preview` が付き、通常版と並べてインストールできます。2つのゲームは全ステージを最初から選べ、電験三種は未確認の問題も出題します。

## 資格学習アプリ

| アプリ | 収録内容 | Google Play | プライバシーポリシー |
| --- | --- | --- | --- |
| 公害防止管理者 水質 問題演習（`:pollution-study`） | 水質関係の五択6問 | [提出素材](apps/pollution-study/google-play/) | [公開ページ](https://kmr-gks.github.io/android-indie-lab/pollution-study/privacy/) |
| エネルギー管理士 問題演習（`:energy-manager`） | 必須基礎・熱分野・電気分野の五択14問と空欄7問 | [提出素材](apps/energy-manager/google-play/) | [公開ページ](https://kmr-gks.github.io/android-indie-lab/energy-manager/privacy/) |

どちらも科目一覧から出題・採点・解説・学習履歴を利用できます。問題は各アプリに同梱し、履歴はアプリごとの SQLite に保存します。学習時のネット接続は不要です。旧版から更新した公害防止管理者アプリでは水質関係の履歴を引き続き参照できます。旧版のエネルギー管理士の履歴は新アプリに引き継がれません。

## ビルドと確認

Android Studio でリポジトリのルートを開き、使用するアプリのモジュールを起動します。コマンドラインでのビルドには、JDK 17 以上、Android SDK Platform 37.0、Build-Tools 36.0.0 が必要です。

```sh
./gradlew :pollution-study:assembleDebug :energy-manager:assembleDebug
./gradlew :pollution-study:installDebug :energy-manager:installDebug
```

1. 公害防止管理者アプリで水質概論を選び、最初の問題で「3 kg/日」を選んで提出する。正解と計算の解説が表示される。
2. 科目一覧から学習履歴を開き、1件の提出が表示されることを確認する。
3. エネルギー管理士アプリに切り替え、必須基礎・熱分野・電気分野の科目が表示され、学習履歴が空であることを確認する。

## 自動テストと CI

リポジトリのルートで `./gradlew testDebugUnitTest` を実行すると、エミュレーターなしで JVM 単体テストを実行できます。

計装テストは、エミュレーターを起動してリポジトリのルートから `./gradlew :qualification-learning:connectedDebugAndroidTest` で実行します。CI では計装テストを実行しません。

GitHub Actions は全ブランチへの push で `./gradlew lintDebug` を実行します。`./gradlew testDebugUnitTest assembleDebug` は PR の新規作成時（`opened`）にのみ実行します。

## リリース

`main` にマージした PR に、各ワークフローの `paths` に該当する変更があるとリリースが実行されます。全アプリのワークフローは `settings.gradle` などの共通ビルド設定とリリース用スクリプトを対象にし、モジュール一覧の `modules.gradle`、文書、Google Play の掲載素材を対象外にしています。資格学習アプリ以外のワークフローでは、資格アプリ専用の Gradle 設定も対象外です。

資格学習アプリのワークフローは、資格データ、共通の学習基盤、いずれかの資格アプリ、共通ビルド設定、リリース用スクリプト、またはワークフロー自身の変更を対象にします。共通の学習基盤の単体テストと計装テストは対象外です。マージコミットから両資格学習アプリの署名済み APK と AAB を用途別にビルドし、両アプリの8ファイルの検証がすべて成功してから、アプリ別の GitHub Release に4ファイルずつ公開します。

| アプリ | Release の名前 | タグ |
| --- | --- | --- |
| 公害防止管理者（水質関係） | 公害防止管理者 水質 問題演習 `<version>` | `pollution-study-v<version>` |
| エネルギー管理士 | エネルギー管理士 問題演習 `<version>` | `energy-manager-v<version>` |

`<version>` は `0.1.<実行番号>` です。リリースノートの比較元は同じアプリの直前のバージョンのタグです。初回は比較リンクなしのリリースノートを掲載します。再実行時は、対象コミット・名前・ファイルが一致する公開済み Release を飛ばします。

アプリのリリース用ワークフローが成功すると、各アプリの公開済み Release からバージョン番号が最大のものを選び、署名済みの通常版 APK・AAB と preview 版 APK を固定タグ `latest-apk` の「最新版のAPKとAAB」にまとめます。ファイル名には元の Release と同じバージョン番号が入ります。冒頭の表の APK・AAB リンクは転送ページを経由して最新版をダウンロードします。GitHub Releases の Latest はこの Release を指します。

GitHub はフォークからの `pull_request` に署名用 Secrets を渡さないため、リリースには同じリポジトリ内のブランチからの PR を使います。

マージ前に、GitHub Actions に次の署名用 Secrets を登録してください。

- `ANDROID_KEYSTORE_BASE64`（必須） PKCS12 または JKS 形式のキーストアファイルを Base64 エンコードした値
- `ANDROID_KEYSTORE_PASSWORD`（必須） キーストアのパスワード
- `ANDROID_KEY_ALIAS`（必須） 署名鍵の別名
- `ANDROID_KEY_PASSWORD`（任意） 署名鍵のパスワード。未設定または空の場合は `ANDROID_KEYSTORE_PASSWORD` を使います。

同じ署名鍵は再発行できないため、キーストアとパスワードを安全にバックアップしてください。

- 各アプリの `<module>-<version>-play.aab` を Google Play に提出します。同じ収録範囲の `<module>-<version>-play.apk` は提出前の端末確認に使います。CI は Play 成果物に確認済みの問題が1問以上あり、すべて `verified` であることを検証します。
- `<module>-<version>-preview.apk` と `<module>-<version>-preview.aab` は全問を収録する動作確認用です。今後追加する未確認（`draft`）の問題も収録します。CI は全成果物の署名、アプリ ID、収録資格を検証します。

手元で Play 用のビルドを作る場合は、リリース署名とバージョンを設定した環境で次のコマンドを実行します。

```sh
./gradlew -PquestionScope=verified \
  :pollution-study:assembleRelease :pollution-study:bundleRelease \
  :energy-manager:assembleRelease :energy-manager:bundleRelease
```

`verified` の問題と、その問題がある科目・資格だけが同梱されます。確認済みの問題が1問もない場合はビルドが失敗します。

各アプリの科目一覧から対応するプライバシーポリシーを開けます。Play Console の申告と手順は[共通の提出ガイド](docs/google-play/README.md)を参照してください。

## 資格とアプリの追加

新しいアプリの公開情報は [Google Play の公開資料](docs/google-play/README.md) に示す構成で置きます。

- [共通の学習基盤](shared/qualification-learning)に出題・採点・履歴・画面を置きます。
- [資格データ](content/qualifications)に資格ID、科目、問題と解説を置きます。ファイル名は資格IDに合わせ、五択の `correctAnswer` は0始まりで指定します。公開用の問題は人による確認後に `reviewStatus` を `verified` に更新します。現在の27問（公害防止管理者は五択6問、エネルギー管理士は五択14問と空欄大問7問）は本アプリ用に独自に作成した問題です。
- 新しいアプリのモジュール名とディレクトリは [modules.gradle](modules.gradle) の `include` と `projectDir` に追加します。モジュールを追加する最初の PR にリリース用のワークフロー設定も含めます。
- 新しいアプリは [最新版の更新スクリプト](.github/scripts/update-latest-apks.sh)の一覧と、この README の「最新版のAPKとAAB」の表に追加します。転送ページの `?file=` には `<module>.apk`、`<module>-preview.apk`、`<module>.aab` を指定します。「履歴」の検索語は `"<module>-v0"` とし、バージョンが 1.0 以上になったら変更します。新しいリリース用ワークフローは [最新版の更新ワークフロー](.github/workflows/update-latest-apks.yml)の `workflow_run` にも追加します。
- 各アプリの `build.gradle` にアプリ ID とデータフォルダを指定し、`study_app.json` に収録資格 ID とポリシー URL を指定します。別アプリも [Gradle 共通設定](gradle/qualification-app.gradle)、共通マニフェスト、ランチャー定義と学習基盤を利用できます。表示名・アイコンの色と図柄・収録データをアプリに置き、リリースするアプリは [ワークフロー](.github/workflows/release-on-merge.yml)の `paths` と `QUALIFICATION_APPS` に追加します。共通基盤は複数資格の収録にも対応しています。

科目名は各試験の実施団体の資料を参照しました。[産業環境管理協会の国家試験案内](https://www.jemai.or.jp/polconman/examination/past.html)・[省エネルギーセンターの受験の手引](https://www.eccj.or.jp/mgr1/test_guide/test_guide.pdf)

## Color Sort Factory

工場でボールを色ごとに仕分ける全60ステージのパズルです。遊び方や開発手順は [Color Sort Factory の README](apps/color-sort-factory/README.md) を参照してください。

## Roll & Escape

盤面を指で傾け、ボールを出口へ運ぶ全30ステージのパズルです。穴、往復する壁、加速床、バネで越える坂、一方通行の扉が登場します。遊び方、ビルド、ステージ追加、リリース手順は [Roll & Escape の README](apps/roll-escape/README.md) を参照してください。

## 水質・排水計算

排水処理で使う汚濁負荷量、SVI、薬品注入量など8種類の計算を扱うアプリ（`:water-calculator`）です。8種類の計算を一覧から選べます。結果と途中式を表示し、テキストで共有できます。計算の根拠と注意もアプリ内で確認できます。計算仕様とリリース手順は[設計書](docs/water-calculator/design.md)を参照してください。

- [アプリ紹介](https://kmr-gks.github.io/android-indie-lab/water-calculator/)と[プライバシーポリシー](https://kmr-gks.github.io/android-indie-lab/water-calculator/privacy/)
- [Google Play 提出素材](apps/water-calculator/google-play/)

## 電験三種 計算ドリル

理論・電力・機械・法規の計算問題を、数値を変えて解くAndroidアプリ（`:denken3-calculation`）です。2026年12月25日に表示名とGoogle Play掲載名「電験三種 計算ドリル」、アプリID `jp.androidindielab.denken3calc` を確定しました。同日にユーザーが例題52問の内容を確認し、通常版（release）で52種類すべてを出題できるようにしました。設計と例題は[設計書](docs/denken3-calculation/design.md)と[例題一覧](docs/denken3-calculation/question-review.md)を参照してください。

- [アプリ紹介](https://kmr-gks.github.io/android-indie-lab/denken3-calculation/)と[プライバシーポリシー](https://kmr-gks.github.io/android-indie-lab/denken3-calculation/privacy/)
- [Google Play 提出素材](apps/denken3-calculation/google-play/)

## 折り本・コピー本メーカー

同人誌やZINEのPDF・PNG・JPEGから、中綴じと8ページ折り本の印刷用PDFを作るアプリ（`:booklet-maker`）です。画像は1枚を1ページとして並べ替えられます。端末内で原稿を面付けし、本の順と用紙の順で確認してから保存・共有できます。ホームの見本は試し刷りにも使えます。配布の第1段階は無料です。

面付けの根拠、検証結果、リリース手順は[設計書](docs/booklet-maker/design.md)を参照してください。

- [アプリ紹介](https://kmr-gks.github.io/android-indie-lab/booklet-maker/)と[プライバシーポリシー](https://kmr-gks.github.io/android-indie-lab/booklet-maker/privacy/)
- [Google Play 提出素材](apps/booklet-maker/google-play/)

アプリIDは `jp.androidindielab.booklet`。配信対象は日本のみです。2027年1月1日に [Google Play](https://play.google.com/store/apps/details?id=jp.androidindielab.booklet) で v0.1.10 の公開を確認しました。

2026年12月26日にユーザーから試し刷りに問題はなかったとの報告がありました。2027年1月1日に、中綴じと8ページ折り本の両方を試したとの回答と、v0.1.10 通常版APKの実機確認4項目にも問題はなかったとの報告がありました。印刷に使った機種は未記録です。
