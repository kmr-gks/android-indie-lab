# Android 7アプリの不具合・改善点の記録

調査対象はコミット `7a277f0`。全7本のコードとテストを読み、Android 7.0（API 24）と Android 17（API 37）のエミュレーターでデバッグ版を確認した。全アプリが両端末で起動した。以下は調査時点の記録で、修正は未実施。

| 区分 | 件数 | 対応の目安 |
| --- | ---: | --- |
| 再現した不具合 | 7 | 01・02のデータ消失と強制終了を最優先とする |
| 動作確認で見つけた改善候補 | 2 | 入力仕様と復元方針を確認する |
| コードから見つけた懸念・改善候補 | 11 | 条件を再現して影響を確認する。最後の1件は開発環境の設定 |

「両端末」はAPI 24と37を指す。API 24だけと記載した項目はAPI 37で未検証。コードへのリンクと行番号は調査時点のもの。保存失敗の検証には破棄できるテスト文書だけを使用した。

## 再現した不具合

### 01　高｜折り本・コピー本｜上書き失敗で既存のPDFが空になる

- **条件**　両端末。見本から印刷用PDFを作り、出力用の一時ファイルを退避して、アプリにファイルの参照だけが残る状態にする。テスト用の保存先に既存PDFを置き、上書き保存する。
- **結果**　保存エラーの後、既存PDFが **4,577バイトから0バイト** になった。保存先を開く際に内容を切り詰める方式で再現した。
- **期待**　少なくとも保存元が開けない場合は、保存先を変更せずにエラーを返す。再検証では既存の内容がバイト単位で一致することを確認する。
- **関連**　[PdfDestination.kt L28](../apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/PdfDestination.kt#L28)、[BookletSession.kt L312](../apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/BookletSession.kt#L312)

### 02　高｜折り本・コピー本｜ページ数が不整合なPDFを開くと強制終了する

- **条件**　両端末。記録上は1ページ、実際に列挙できるページは0件のPDFを用意し、ファイル選択結果としてアプリに渡す。
- **結果**　読み込み時の検査を通過し、設定画面の描画中に `IllegalArgumentException: Failed requirement.` で終了した。両端末のクラッシュログで確認した。
- **期待**　実際のページ数も調べ、記録との不一致や1〜200ページの範囲外を読み込み時に拒否する。201ページ以上や一部のページが欠けるケースは追加確認が必要。
- **関連**　[PdfFiles.kt L88](../apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/PdfFiles.kt#L88)、[MainActivity.kt L502](../apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L502)、[BookletSession.kt L252](../apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/BookletSession.kt#L252)、[Imposition.kt L86](../apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/Imposition.kt#L86)

### 03　中｜電験三種 計算ドリル｜合成最大需要電力の問題が成立しない

- **条件**　両端末。法規「合成最大需要電力」`D3-L47` の問題生成処理に乱数シード0〜199を順に渡す。
- **結果**　各端末で200回中5回、合成最大需要電力が単独の最大需要電力を下回った。シード19では、1軒目は210 kW × 65%で136.5 kW、2軒目は80 kW × 60%で48 kW。不等率1.4を使うと合成値が約131.79 kWになり、正答は132 kWと表示される。両端末で同じ条件を試したもので、実際の出題頻度は未測定。
- **期待**　合成値がどちらの単独ピークも下回らない組み合わせだけを出題する。
- **関連**　[Law.kt L106](../apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/drill/Law.kt#L106)、[Questions.kt L109](../apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/drill/Questions.kt#L109)

### 04　中｜Roll & Escape｜一時停止からの復帰時に位置とタイムが初期化される

- **条件**　両端末。ステージ1でボールを動かして一時停止し、別アプリへ移動する。ゲームのプロセスを終了させ、元のタスクに戻る。
- **結果**　「一時停止中」「再開」と表示されるが、ボールが開始位置に戻った。タイムはAPI 24で7.0秒、API 37で7.3秒から、それぞれ0.0秒になった。
- **期待**　プレイ状態を復元するか、途中から再開できないことを伝えて最初から開始する。
- **関連**　[RollActivity.kt L98](../apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/RollActivity.kt#L98)、[RollActivity.kt L123](../apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/RollActivity.kt#L123)、[RollActivity.kt L307](../apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/RollActivity.kt#L307)

### 05　中｜Color Sort Factory｜別タスクで更新した自己最少手数が巻き戻る

- **条件**　API 24。最初のタスクでステージ2を8手でクリアしてステージ3を開く。テストで同じアプリを別タスクとして起動し、ステージ2を6手でクリアする。ステージ一覧で6手を確認後、最初の画面に戻ってステージ3の容器を1つ選び、一覧に戻る。
- **結果**　ステージ2の記録が6手から8手に戻った。複数タスクの起動には `NEW_TASK` と `MULTIPLE_TASK` を使用した。通常の単一タスクでの発生は未確認。
- **期待**　別ステージの操作で更新済みの最少手数を上書きしない。
- **関連**　[GameActivity.kt L55](../apps/color-sort-factory/src/main/kotlin/jp/androidindielab/colorsortfactory/GameActivity.kt#L55)、[GameActivity.kt L267](../apps/color-sort-factory/src/main/kotlin/jp/androidindielab/colorsortfactory/GameActivity.kt#L267)、[FactoryProgress.kt L49](../apps/color-sort-factory/src/main/kotlin/jp/androidindielab/colorsortfactory/FactoryProgress.kt#L49)

### 06　中｜折り本・コピー本｜画像名にファイルサイズが入る

- **条件**　両端末。ファイル提供元がサイズ、表示名の順で列を返す条件で画像を取り込む。
- **結果**　名前が `image.png` の画像を `0` として取り込んだ。複数画像の名前順にも影響し得るが、並び順の誤りは未確認。
- **期待**　表示名を列名で特定し、列がない場合は代替名を使う。
- **関連**　[BookletSession.kt L118](../apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/BookletSession.kt#L118)、[BookletSession.kt L148](../apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/BookletSession.kt#L148)、[テスト用の提供元](../apps/booklet-maker/src/androidTest/java/jp/androidindielab/booklet/SaveTestProvider.java#L115)

### 07　中｜折り本・コピー本｜綴じ方向を変更しても見本の矢印が更新されない

- **条件**　API 24。右綴じで「見本で試す」を開き、左綴じに変更する。「仕上がりを確認」から「用紙の順」を開き、左綴じのまま見本を開き直した場合と比較する。
- **結果**　どちらも左に8ページ、右に1ページが配置されたが、変更直後だけ帯と `BINDING` の矢印が外側に残った。開き直すと中央を指した。
- **期待**　見本の綴じ位置を示す帯と矢印が現在の設定に一致する。
- **関連**　[BookletSession.kt L92](../apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/BookletSession.kt#L92)、[BookletSession.kt L224](../apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/BookletSession.kt#L224)、[PdfFiles.kt L246](../apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/PdfFiles.kt#L246)

## 動作確認で見つけた改善候補

### 08　水質・排水計算｜プロセス終了後に入力値と計算結果が消える

両端末の汚濁負荷量の画面で数値を入力して計算した。縦横の回転では保持されたが、別アプリへ移動して計算アプリのプロセスを終了させ、元のタスクに戻ると、同じ計算画面で入力欄と結果が空になった。今回の動作確認で新たに見つかった。履歴を保存しない仕様を踏まえ、作業中の値を一時復元するか検討する。[CalculatorActivity.kt L90](../apps/water-calculator/src/main/kotlin/jp/androidindielab/watercalc/CalculatorActivity.kt#L90)

### 09　水質・排水計算｜小数のカンマを桁区切りとして解釈する

両端末で汚濁負荷量の水量を100 m³/日に固定した。濃度が `0,125` の場合は125 mg/Lとして12.5 kg/日、`0.125` の場合は0.0125 kg/日となった。3桁区切りを許可する仕様だが、小数にカンマを使う表から転記すると1,000倍の差が生じる。先頭が `0,` の入力では警告や解釈後の数値表示を検討する。[NumberInput.kt L6](../apps/water-calculator/src/main/kotlin/jp/androidindielab/watercalc/calc/NumberInput.kt#L6)

## コードレビューでの追加指摘

以下のアプリの症状は今回の端末検証で再現を確認していない。性能への影響も未計測。公害防止管理者とエネルギー管理士に共通する指摘は1件ずつ数えた。

| 番号 | 優先度・対象 | 発生条件と影響 | 確認・改善の観点 |
| --- | --- | --- | --- |
| 10 | 中・電験三種 | 解答保存に失敗した後、別の選択肢で再提出すると、メモリに残った前回の回答を保存済みと判定し、採点表示と記録が食い違う可能性がある。 | 書き込み失敗を模擬し、再提出後と再起動後の回答・集計を比較する。[ProgressStore.kt L14](../apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/ProgressStore.kt#L14)、[MainActivity.kt L307](../apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/MainActivity.kt#L307) |
| 11 | 低・電験三種 | 公式一覧に解説の単位換算がなく、μCやcmの値をCやmが前提の公式にそのまま代入しやすい。 | 公式にも換算条件を併記する。[MainActivity.kt L234](../apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/MainActivity.kt#L234)、[Theory.kt L8](../apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/drill/Theory.kt#L8) |
| 12 | 中・Color Sort Factory | 容器の選択やヒントのたびに全手順と記録を画面処理と同じスレッドで同期保存し、長時間プレイ時に操作が遅れる可能性がある。 | 手数が増えた場合の応答時間を測り、書き込み量と頻度を見直す。[GameActivity.kt L267](../apps/color-sort-factory/src/main/kotlin/jp/androidindielab/colorsortfactory/GameActivity.kt#L267) |
| 13 | 低・Roll & Escape | 初クリア時に設定の読み込みが失敗すると「次のステージ」に進めても一覧では未解放のままになる可能性がある。 | 保存失敗時の案内と解放状態を照合する。[RollActivity.kt L440](../apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/RollActivity.kt#L440)、[RollActivity.kt L453](../apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/RollActivity.kt#L453) |
| 14 | 低・折り本 | 画像一覧で行を再利用せず、サムネイルを表示のたびに画面処理と同じスレッドで読み直す。 | 200ページ相当でスクロール時の負荷を測定する。[MainActivity.kt L384](../apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L384) |
| 15 | 中・資格学習2本 | 履歴表示は50件ずつだが、画面を開くたびに全件を読み、空欄の回答データも解析する。 | 長期利用時の待ち時間を測り、集計と分割取得を検討する。[StudyHistory.kt L53](../shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/StudyHistory.kt#L53)、[StudyActivity.kt L333](../shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/StudyActivity.kt#L333) |
| 16 | 低・資格学習2本 | 「さらに表示」の後に回転すると最初の50件の先頭に戻る可能性がある。五択のスクロール位置も保存していない。 | 51件以上の履歴と長い設問で表示件数・位置を比較する。[StudyActivity.kt L122](../shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/StudyActivity.kt#L122)、[StudyActivity.kt L357](../shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/StudyActivity.kt#L357) |
| 17 | 低・資格学習2本 | 五択の回答を位置だけで保存するため、教材更新で選択肢の順序が変わると復元時の正誤と保存済み履歴がずれ得る。 | 同じ問題IDで選択肢を並べ替えた場合の復元を確認する。[StudyActivity.kt L129](../shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/StudyActivity.kt#L129)、[StudyActivity.kt L270](../shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/StudyActivity.kt#L270) |
| 18 | 低・資格学習2本 | 将来、未確認問題を含むプレビュー版で解答後に通常版へ戻すと、対象外の問題も集計され、問題文の代わりに内部IDが表示され得る。現行27問はすべて確認済み。 | 版を切り替えた際の集計と表示方針を決める。[StudyActivity.kt L344](../shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/StudyActivity.kt#L344)、[StudyActivity.kt L390](../shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/StudyActivity.kt#L390) |
| 19 | 低・水質計算 | 希釈で原液と目標の濃度が非常に近い場合、丸めで必要な原液量と完成量が同じ表示になる。 | 原液1 g/L、目標999.96 mg/L、完成量1 Lなどで、表示桁数や注記を検討する。[NumberFormat.kt L10](../apps/water-calculator/src/main/kotlin/jp/androidindielab/watercalc/calc/NumberFormat.kt#L10) |
| 20 | 開発環境・CI | PR作成時に実行するテストとビルドが、追加push時には同じ構成で自動再実行されない。 | 現行の手動確認手順を踏まえ、更新時の自動実行を検討する。[pr-checks.yml](../.github/workflows/pr-checks.yml#L5) |

## 検証範囲と限界

- 両端末で公害防止管理者の水質概論3問とエネルギー管理士の必須基礎3問を操作した。五択の選択保持、空欄の未回答警告、採点、履歴表示を確認した。資格学習は確認済み問題を収録した構成を使用した。
- 電験三種の縦横画面での演習・電卓・復元・復習、資格学習の履歴、折り本の既存端末テストは両端末で失敗なし。01・02・06は専用の追加テストで再現した。
- 水質計算は8機能・9通りの通常入力で両端末の計算結果が一致した。Color Sort Factoryは両端末でステージ1の4手クリア、Roll & EscapeはAPI 24でステージ1の星3クリアとステージ2の解放を確認した。
- 実機、配布用署名版、全ステージ、全入力条件、外部の保存先ごとの互換性、大容量画像専用の任意テストは未検証。
