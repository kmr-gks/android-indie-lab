# Androidアプリ開発プロジェクト総合メモ

最終更新：2026年12月23日

------------------------------------------------------------------------

## 1. プロジェクトの目的

ChatGPTとClaudeを活用して複数のAndroidアプリを開発し、Google Playでの公開と収益化を目指す。まずは各アプリの主要な機能を実機で試せるMVPを作る。

### 開発方針

-   開発時間の配分：資格学習アプリ50%、カジュアルゲーム50%。
-   収益化を重視する。ニッチ市場も積極的に狙う。
-   資格アプリは複数資格を一つのアプリに統合する。
-   ゲームはタイトルごとに個別アプリとして公開する。
-   資格アプリは買い切り課金、ゲームは広告収益を基本案とする。
-   開発はAIを最大限活用するが、生成されたコード・問題・仕様は人間が検証する。

## 2. 開発対象

### A. 統合資格学習アプリ（仮称：資格マスター 環境・エネルギー）

一つのアプリに以下の資格を収録する。 1. 公害防止管理者 2.
エネルギー管理士

#### 想定機能

-   資格・試験区分・科目の選択
-   一問一答（5択）
-   正誤判定と詳細解説
-   模擬試験
-   苦手問題・誤答の復習
-   学習履歴、正答率、進捗表示
-   科目免除設定
-   エネルギー管理士の熱分野・電気分野への対応
-   計算問題の途中式・公式表示
-   オフライン学習
-   プレミアム機能の買い切り課金

#### 技術構成案

-   Kotlin
-   Jetpack Compose
-   MVVM
-   Room（問題・学習履歴のローカル保存）
-   DataStore（設定・購入状態等）
-   Kotlin Coroutines
-   Google Play Billing
-   ローカルDB中心。初期版ではサーバーを持たず、オフラインで動作させる。

#### データ設計方針

問題文を画面やロジックに直書きせず、JSONで管理してRoomへ取り込む。問題データには少なくとも次の情報を持たせる。

``` json
{
  "id": "EM-E-0001",
  "qualification": "energy_manager",
  "field": "electrical",
  "subject": "basic",
  "category": "electricity",
  "difficulty": 2,
  "type": "single_choice",
  "question": "問題文",
  "choices": ["選択肢A", "選択肢B", "選択肢C", "選択肢D", "選択肢E"],
  "correctAnswer": 2,
  "explanation": "解説",
  "formula": "必要な公式",
  "sourceType": "original",
  "reviewStatus": "verified"
}
```

追加を推奨する管理項目： - `reviewedBy`：確認者 - `reviewedAt`：確認日 -
`lawVersion`：法令・規格の適用時点 - `tags`：検索・分類用タグ

#### 問題制作と著作権上の注意

-   公式資料、試験範囲、法令、技術資料を参考にしつつ、AI独自生成問題も組み合わせる。
-   過去問の文章・選択肢・解説を無断で転載・改変・再配信しない。
-   公式サイトで過去問が公開されていても、アプリへの転載許諾があるとは限らない。
-   単なる言い換えによる実質的な複製も避ける。
-   初期版では独自問題を中心にし、AI生成後に人間が正確性・一意性・解説・法令の現行性を確認する。
-   未検証問題は正式な模擬試験に含めない。
-   法改正や規格改定の影響を受ける問題は、適用時点を管理する。

参考先： -
公害防止管理者の過去問案内（JEMAI）：https://www.jemai.or.jp/polconman/examination/past.html -
エネルギー管理士の過去問案内（ECCJ）：https://smartlife.eccj.or.jp/mgr1/test_past/index.html -
著作権関連Q&A：https://www.ua-book.or.jp/wp-content/uploads/2025/09/copyright-law_QA-20251001.pdf

#### 価格・収益化の仮案

-   買い切り価格：980円を初期検討価格とする。
-   無料範囲と有料範囲は、問題数・模擬試験・分析機能などを見て決める。
-   価格、無料範囲、購入復元、返金時の挙動は実装前に確定する。

### B. ゲーム1：Roll & Escape（仮称）

#### コンセプト

ボールを転がして障害物を避け、ゴールへ導く2D物理パズル。広告でよく見かけるカジュアルゲームの遊びを参考にしつつ、操作感やステージ構成を改良する。

#### MVP機能

-   まず1ステージを完成させる。
-   ボール操作
-   壁・障害物との衝突
-   ゴール判定
-   クリア表示
-   リトライ
-   スコアまたは星評価
-   進捗保存
-   効果音

初期目標は10ステージ。動作確認後に30ステージ程度へ拡張する。追加候補は、動く障害物、落下床、バネ、加速床、一方通行など。

#### 広告方針

-   ステージクリア後など、自然な区切りでインタースティシャル広告を表示する。
-   ヒントやコンティニューに、ユーザーが選択するリワード広告を使う。
-   バナー広告は画面設計と収益性を見て判断する。
-   プレイ中に不意に全画面広告を出す設計は避ける。

### C. ゲーム2：Color Sort Factory（仮称）

#### コンセプト

色付きボールを容器に分類するソートパズル。工場・生産ラインをテーマにし、一般的なWater
Sort系ゲームとの差別化を図る。

#### MVP機能

-   まず固定ステージ1つを完成させる。
-   ボール選択
-   移動先選択
-   移動可能条件の判定
-   ボール移動
-   完成判定
-   Undo
-   ヒント
-   進捗保存

初期目標は30ステージだが、最初から大量に作らず、ゲームルールと操作感を先に検証する。

#### ステージ生成上の注意

ランダムに容器へボールを詰めるだけでは、解けないステージが生成される可能性がある。完成状態から合法的な逆操作を行う方式など、解けることを保証できる生成方法を採用する。

## 3. ゲームエンジンの選定

Unity 6系 +
C#を暫定候補とする。ただし、最終決定前にClaudeにも同じ条件で比較させる。

### Unity

-   Google Mobile
    Adsの公式Unityプラグインがあり、広告導入・保守面で有利。
-   2D物理演算、UI、アセット、開発情報が充実。
-   Personalライセンスの利用条件を確認する。
-   公式：https://unity.com/ja/products/unity-personal
-   Google Mobile Ads Unity
    Plugin：https://developers.google.com/admob/unity/quick-start

### Godot

-   軽量でMITライセンス。商用利用可能。
-   Android向けエクスポートに対応。
-   AdMobはサードパーティ製プラグインへの依存があり、保守状況を確認する必要がある。
-   Godot
    C#のAndroid対応は公式資料上experimentalとされているため、採用時は注意。
-   ライセンス：https://godotengine.org/license/
-   Android
    export：https://docs.godotengine.org/en/latest/tutorials/export/exporting_for_android.html
-   AdMobプラグイン例：https://poingstudios.github.io/godot-admob-plugin/stable/

### 選定時の比較軸

1.  Android向け広告SDKの導入・更新のしやすさ
2.  2Dゲームの実装速度
3.  ChatGPT・Claudeが生成するコードの品質と情報量
4.  ビルド・署名・Google Play公開の容易さ
5.  ライセンスと将来の運用コスト
6.  開発者本人が保守しやすいか

Claudeの比較結果を取得したら、ChatGPT側の評価と並べて最終決定する。

## 4. GitHubリポジトリ構成案

リポジトリ名：`android-indie-lab`\
形式：複数アプリをまとめるMonorepo

``` text
android-indie-lab/
├── README.md
├── LICENSE
├── .gitignore
├── .editorconfig
├── docs/
│   ├── project-overview.md
│   ├── development-schedule.md
│   ├── monetization.md
│   ├── release-checklist.md
│   ├── qualification-app/
│   │   ├── specification.md
│   │   ├── database-schema.md
│   │   ├── question-authoring.md
│   │   └── test-plan.md
│   ├── roll-escape/
│   │   ├── specification.md
│   │   ├── game-design.md
│   │   └── test-plan.md
│   └── color-sort-factory/
│       ├── specification.md
│       ├── game-design.md
│       └── test-plan.md
├── apps/
│   ├── qualification-app/
│   ├── roll-escape/
│   └── color-sort-factory/
├── shared/
│   ├── unity-common/
│   └── question-schema/
├── tools/
│   ├── question-validator/
│   ├── stage-generator/
│   └── build-scripts/
└── .github/
    └── workflows/
        ├── android-build.yml
        ├── question-validation.yml
        └── unity-test.yml
```

運用ルール案： - `main`：安定版 - `develop`：開発統合 -
`feature/...`：機能ごとの作業ブランチ - Conventional Commitsを採用 -
問題データはJSONで管理 -
Unityの`Library/`など再生成可能なファイルはGit管理対象外 -
大きなアセットが増えたらGit LFSを検討 - GitHub
ActionsでAndroidビルド、問題JSON検証、Unityテストを自動化する -
共通Unityコードは、必要になった段階でUPMローカルパッケージ化する

## 5. AIを使った開発ルール

ChatGPTとClaudeを、設計・実装・レビュー・テストの各段階で使う。

### AIへの基本指示

1.  まず仕様と既存コードを確認する。
2.  実装方針と変更対象ファイルを先に示す。
3.  一度に大量のファイルを変更しない。
4.  既存仕様を勝手に変更しない。
5.  実装後にテスト方法と実行結果を報告する。
6.  実際にテストしていないものを「成功」と報告しない。
7.  APIキー、署名鍵、パスワードなどをコードやGitへ含めない。
8.  不明点や仕様の矛盾は、推測で進めず確認する。
9.  変更内容、残課題、次に行う作業を最後にまとめる。

### 役割分担の例

-   ChatGPT：全体設計、仕様整理、実装タスク分割、コード生成、レビュー
-   Claude：別視点での設計レビュー、エンジン比較、コードレビュー、テスト観点の洗い出し
-   両者の提案が食い違う場合：公式ドキュメント・実機テスト・保守性を基準に判断する。

## 6. MVPの到達目標

1.  資格アプリ：1問を表示し、回答・採点・解説・履歴保存まで動く。
2.  Roll & Escape：1ステージをクリアできる。
3.  Color Sort Factory：固定ステージ1つを解ける。

## 7. Google Play公開に関する注意

新規の個人用Google Play
Consoleアカウントのうち、2023年11月13日以降に作成されたものでは、製品版へのアクセス申請前に、12人以上のテスターが連続14日間クローズドテストにオプトインしていることが必要となる場合がある。自身のアカウント条件と最新の公式要件を確認する。

公式案内：https://support.google.com/googleplay/android-developer/answer/14151465

この要件が適用される場合は、早めにテスターを確保し、クローズドテストを計画する。

公開前に確認する項目： - アプリの署名とAAB生成 - Google
Playのデータセーフティ申告 - プライバシーポリシー -
広告ID・広告SDKの申告 - 年齢・対象ユーザー・コンテンツレーティング -
課金テストと購入復元 - クラッシュ・ANR・端末互換性 -
ストア画像、アイコン、説明文 - 問題データ・画像・音声等の権利確認

## 8. 直近で行うこと

以下の順で着手する。

-   [ ] ClaudeにUnityとGodotの比較を依頼する。
-   [ ] Claudeの回答をChatGPTに共有し、最終エンジンを決める。
-   [ ] GitHubに`android-indie-lab`リポジトリを作成する。
-   [ ] この文書をリポジトリの`docs/project-overview.md`などに保存する。
-   [ ] Android Studioで資格アプリの空プロジェクトを作る。
-   [ ] 選定したゲームエンジンとAndroidビルド環境を導入する。
-   [ ] Roll & Escapeの空プロジェクトを作り、Android実機で起動する。
-   [ ] 資格アプリのJSON問題形式を確定する。
-   [ ] 独自問題をまず10問作り、内容・正答・解説を検証する。
-   [ ] Roll & Escapeの1ステージを完成させる。
-   [ ] Color Sort Factoryの固定ステージを完成させる。

## 9. 未決定事項・後で決めること

-   UnityとGodotの最終選定（Claudeの比較結果待ち）
-   資格アプリの無料範囲と有料範囲
-   買い切り価格（980円は仮案）
-   各資格の収録科目・問題数・難易度構成
-   公式資料・過去問の利用許諾の確認
-   各ゲームの正式名称、アイコン、デザイン
-   広告表示頻度と広告配置
-   最低対応Androidバージョン
-   ストア公開時期とクローズドテストの段取り

## 10. 開発時の重要な判断原則

-   最初に動くものを作り、後から機能を増やす。
-   収益化機能は基本ゲーム・学習機能が安定してから追加する。
-   資格アプリでは問題数よりも、正確性・解説品質・更新可能性を重視する。
-   ゲームではステージ数よりも、最初の数ステージの操作感と面白さを重視する。
-   AIが生成したコードや問題を無検証で公開しない。
-   実機で動くMVP、再利用可能な開発基盤、次のリリースにつながる状態を開発の成果とする。

------------------------------------------------------------------------

## 参考リンク一覧

-   Unity Personal：https://unity.com/ja/products/unity-personal
-   Google Mobile Ads Unity
    Plugin：https://developers.google.com/admob/unity/quick-start
-   Godotライセンス：https://godotengine.org/license/
-   Godot Android
    export：https://docs.godotengine.org/en/latest/tutorials/export/exporting_for_android.html
-   Godot
    AdMobプラグイン例：https://poingstudios.github.io/godot-admob-plugin/stable/
-   公害防止管理者過去問案内：https://www.jemai.or.jp/polconman/examination/past.html
-   エネルギー管理士過去問案内：https://smartlife.eccj.or.jp/mgr1/test_past/index.html
-   著作権関連Q&A：https://www.ua-book.or.jp/wp-content/uploads/2025/09/copyright-law_QA-20251001.pdf
-   Google
    Playクローズドテスト要件：https://support.google.com/googleplay/android-developer/answer/14151465
