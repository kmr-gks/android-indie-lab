# 7アプリの不具合・改善点の記録

調査対象は `main` のコミット `7a277f0`（2026-12-29）。Codex と Claude が別々に調べた結果を1つにまとめ、同じ日のエミュレーターでの動作確認の結果を加えた。調査時点の記録で、修正は未実施。

- **Codex**　コードとテストを読み、Android 7.0（API 24）と Android 17（API 37）のエミュレーターでデバッグ版を動かした。
- **Claude**　アプリに加えて、共通部、リリースの設定、公開サイト、提出メモ、設計書を読んだ。その後、同じ2つの版のエミュレーターで7アプリのデバッグ版を操作した（`1401eba`。アプリのコードは `7a277f0` と同じ）。

| 重大度 | 件数 | 目安 |
| --- | ---: | --- |
| 高 | 1 | 利用者のファイルが失われる。最優先で直す |
| 中 | 21 | 誤った結果、作業の消失、強制終了、使えない操作など |
| 低 | 127 | 影響が小さいか、条件が限られる。改善案、テスト、文書を含む |

## 読み方

- **【再現】** は、Codex か Claude がエミュレーターで症状を確かめたもの。「両端末」は API 24 と 37 を指す。Claude が確かめた版と結果は[末尾の表](#既知の項目を端末で確かめた結果)に示す。項目の一部だけを確かめたものもある。この印がないものは、直す前に端末で再現させる。
- **（推定）** は、Android や他社アプリの動作など、このリポジトリのコードだけでは確定できない前提を含む。
- 番号はアプリごとの通し番号で、重大度の順ではない。Codex の元の番号との対応は[末尾の表](#codex-の元の番号との対応)に示す。
- リンクは調査時点のコミットの行を指すので、修正後もずれない。
- 決定済みの事項（ゲームの漢字の字形、広告なし、サーバーなし、日本のみの配信など）は載せていない。

## 直す順の案

1. **電験三種（公開中）**　電験1と電験4は、既にある説明を画面に出すだけの小さな修正で、出題や学習記録に影響しない。電験2と電験3も同じ版に入れる。
2. **水質・排水計算、折り本・コピー本メーカー（提出前）**　「高」と「中」を提出前に直す。折り本1を最優先とし、続いて折り本2〜4と10、水質1〜4を直す。
3. **Roll & Escape（審査中）**　審査は止めず、次の版でRoll1〜3を直す。
4. **Color Sort Factory、資格2アプリ（公開中）**　次の版でCSF1と資格1を直す。
5. **電験の問題文と解説の文言**　本人の再確認が必要になるので、1回にまとめる。

---

## 電験三種 計算ドリル（公開中 v0.1.6）

フォルダー：`apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/`

### 中

**電験1　公式一覧の単位のまま計算すると、約半分の式で答えが合わない【再現】【修正済み】**

公式一覧は、式のすぐ下に問題で使う単位（μC、cm、mm、% など）を並べるが、単位換算の説明を出さない。表示どおりの単位で数値を代入すると、52種類のうち25種類で正しい答えにならない。例えば、風圧荷重 F = 980d に d = 15 mm を入れると14,700になる（正しくは14.7 N/m）。解答後の解説には換算が出るので、影響は公式一覧だけ。Codex の評価は「低」。約半分の式で答えが合わなくなるため「中」とした。

- 場所：[MainActivity.kt:235](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/MainActivity.kt#L235)
- 直し方：問題ごとに用意してある換算の説明（`conversion`）を、公式一覧にも「単位換算」として出す。25種類すべてに説明があり、出題、学習記録、確認済みの扱いには影響しない。掲載画像 `04-formulas.png` は撮り直す。

**電験2　「正解」「不正解」が TalkBack で読み上げられない【修正済み】**

「解答する」を押すと画面全体が作り直される。自動読み上げの指定を付けた文字もそのとき新しく作られるため、指定が働かない。押したボタンも消えるので、利用者は結果を自分で探すことになる。「次の問題」や電卓の開閉でも読み上げ位置が失われる。

API 37 で TalkBack を有効にして「解答する」を押すと、読み上げ位置は判定ではなく正答の選択肢に移った。音声と、本来のダブルタップ操作は未確認。電卓を開いたときは、外付けキーボードの選択位置も失われ、次の Tab で画面の先頭の「戻る」に移る（API 37 で再現）。これは判定へ読み上げ位置を移すだけでは直らず、開閉後にボタンか電卓へ選択位置を戻す処理が要る。

- 場所：[MainActivity.kt:356](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/MainActivity.kt#L356)
- 直し方：判定の文字へ読み上げ位置を移す。続けて解説も読める。

**電験3　スマートフォンの横画面で、電卓の「0 . = +」の行が隠れる【再現】【修正済み】**

電卓のキー欄に全6行が収まらず、一番下の行はスクロールしないと見えない。「次の問題」や「数値を変えてもう一度」を押すたびに、キー欄は先頭に戻る。高さの低い縦画面（320×533 dp など）や分割画面でも起きる。

- 場所：[MainActivity.kt:283](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/MainActivity.kt#L283)、[MainActivity.kt:386](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/MainActivity.kt#L386)、[MainActivity.kt:396](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/MainActivity.kt#L396)（位置が先頭に戻る処理）
- 直し方：まずスクロール位置を引き継ぐ。最初から「=」を見せるには、キーの並べ方か左右の幅の比率を変える。

### 低：表示と操作

- **電験4　解答後の解説に、考え方の注意と条文番号が出ない【再現】【修正済み】**　乙種風圧荷重で0.012 mを足す理由や、法規の根拠条文は、公式一覧を開かないと分からない。[MainActivity.kt:366](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/MainActivity.kt#L366)　直し方：解説の最後に `note` を1段落足す。表示だけの変更で、手間に対する効果が最も大きい。
- **電験5　公式一覧に、式の途中で使う記号の説明がない【再現】【修正済み】**　52種類のうち27種類で、ε₀、c、g、ミルマンの定理の Iₙ と G などの意味が載っていない。D3-L52 は式が α、記号一覧が a₁・a₂ で、対応も分からない。[Questions.kt:65](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/drill/Questions.kt#L65)、[Law.kt:261](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/drill/Law.kt#L261)　直し方：途中の値と定数の名前を公式一覧に出す。
- **電験6　「数値を変えてもう一度」を途中でやめて次へ進めない【再現】【修正済み】**　10問や復習の途中で押すと、追加の問題に答えるまで次へ進めない。戻ると練習全体が終わる。[MainActivity.kt:391](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/MainActivity.kt#L391)　直し方：追加の問題に答える前でも「次の問題へ」を出す。
- **電験7　結果画面から解説を見直せない【再現】【修正済み】**　10問の結果には「正解」「不正解」だけが並ぶ。[MainActivity.kt:402](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/MainActivity.kt#L402)　直し方：問題の番号と乱数の種は残っているので、解説は再表示できる。選んだ答えも見せるなら、保存する項目を1つ足す。
- **電験8　一覧から問題を開いて戻ると、いつも先頭に戻る【再現】【修正済み】**　公式、問題一覧、復習一覧のどれでも起きる（端末で確かめたのは公式一覧だけ）。[MainActivity.kt:122](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/MainActivity.kt#L122)　直し方：一覧のスクロール位置を覚えておく。
- **電験9　学習記録の保存に失敗すると、画面と記録が食い違うことがある【再現】【修正済み】**　空き容量不足などで保存できないと、1回目はエラーだけが出る。選択肢を変えてもう一度押すと、画面は変更後、記録は変更前の答えになる。[ProgressStore.kt:14](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/ProgressStore.kt#L14)　直し方：保存に失敗しても結果は表示し、記録できなかったことだけを知らせる。　API 37 で保存先を書き込めなくして、再提出後の食い違いを確かめた。再起動後の状態は未確認。関連：[MainActivity.kt:307](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/MainActivity.kt#L307)。Codex の評価は「中」。保存の失敗が前提なので「低」とした。
- **電験10　電卓の長い数値が2行に折り返す【再現】【修正済み】**　横幅の狭い横画面や、Android 13以前で文字を1.3倍にした横画面で起きる。[MainActivity.kt:418](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/MainActivity.kt#L418)　直し方：幅に合わせて文字を小さくする。　API 24 では、縦画面でも文字2.0倍なら折り返した。
- **電験11　電卓で演算子の直後に「=」を押したときの動きが、市販の電卓と違う【再現】【修正済み】**　「8 ÷ =」は1になる（シャープの電卓では逆数の0.125）。カシオ式の「8 ÷ ÷ = =」なら0.125になる。[Calculator.kt:110](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/drill/Calculator.kt#L110)　直し方：どちらの方式に合わせるかを決める。変えない場合は、逆数の求め方を画面で案内する。
- **電験28　「結果を見る」を素早く2回押すと、結果を見ないまま間違い直しが始まる【再現】【修正済み】**　2回目が、同じ位置に現れた「間違えた問題をもう一度」に当たる。10問の結果には戻れない。各問の学習記録は残る。API 37 で確認。[MainActivity.kt:379](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/MainActivity.kt#L379)、[MainActivity.kt:408](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/MainActivity.kt#L408)　直し方：画面の切り替え直後のタップを無視する。CSF2、Roll6、資格3と同じ種類なので、まとめて直すとよい。

### 低：問題の内容

問題文や解説の文言を変えると、`AGENTS.md` の規則で本人の再確認が必要になる。入力値や選択肢の作り方を変えると、同じ番号の問題の中身が変わるため、設計書の方針では新しい問題IDが必要になる。

- **電験12　「3.375」の次に「答え 3.37」と出ることがある【修正済み】**　正しくは3.38。出題全体の約0.3%、クーロン力では約8%で起きる。採点には影響しない。[Questions.kt:252](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/drill/Questions.kt#L252)　直し方：表示の前に、計算誤差を消す丸めを1段入れる。例題集の作り直しが必要。
- **電験13　誤った計算でも「正解」になる数値の組がある【修正済み】**　よくある誤りの答えが正答のすぐ近くにあり、近い選択肢を選ぶと正解になる。D3-L52 と D3-M42 で約35%、D3-P21 で約23%。[Questions.kt:102](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/drill/Questions.kt#L102)　直し方：該当する数値の組を選ばれにくくする（新しいIDが必要）。
- **電験14　正答の番号が、問題の種類によって大きく偏る【修正済み】**　D3-P23 と D3-M31 は2番が約64%で、4番と5番は正答にならない。[Questions.kt:207](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/drill/Questions.kt#L207)　直し方：反対側にも誤答を用意する（新しいIDが必要）。まず種類ごとの分布をテストで表示させると安全。
- **電験15　物理的にあり得ない選択肢が混ざる【再現】【修正済み】**　D3-T03 では約56%の出題に、電源電圧を超える分担電圧が並ぶ。D3-P28 では約25%で合計負荷を超える。[Questions.kt:182](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/drill/Questions.kt#L182)　直し方：補助の選択肢に上限を付ける（新しいIDが必要）。
- **電験16　D3-T16 は、問題文に答えの公式が書かれている【再現】【修正済み】**　√3(W₁ − W₂) が示されているので、数値を入れるだけで解ける。[Theory.kt:362](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/drill/Theory.kt#L362)　直し方：「遅れ力率で W₁ の指示が大きくなる向きに接続し」のように書き、公式を伏せる。
- **電験17　D3-L50（支線）は、条件と補足が足りない【修正済み】**　電線と支線が同じ高さに付くという前提が書かれていない。また、出題の約24%で、解釈第61条が別に定める10.7 kNを下回るが、その注意がない。計算の答えは正しい。[Law.kt:188](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/drill/Law.kt#L188)、[Law.kt:207](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/drill/Law.kt#L207)　直し方：前提と第61条の補足を足す。紹介ページと掲載文の参照条文にも第61条を加える。
- **電験18　D3-L47 で、実際には成り立たない条件が約3%出る【再現】【修正済み】**　不等率1.4で、2軒の最大需要の差が大きい（小さい方が大きい方の0.4倍未満の）とき、合成最大需要電力が1軒だけの最大需要より小さくなる。[Law.kt:110](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/drill/Law.kt#L110)　直し方：1.4を候補から外す（新しいIDが必要）。　Codex は両端末で乱数の種0〜199を試し、どちらも200回中5回で起きた。種19では、136.5 kW と 48 kW の2軒に対し、正答が132 kW になる。Codex の評価は「中」。計算式どおりの答えなので「低」とした。関連：[Questions.kt:109](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/drill/Questions.kt#L109)
- **電験19　読み違えやすい文言が8か所ある【修正済み】**　D3-T03「1に掛かる」、D3-T05「一方の導線1 m当たり」、D3-T04「1,000で割る」、D3-T13「I²R でも求められる」、D3-P28 の途中値の単位（以上、[Theory.kt:65](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/drill/Theory.kt#L65) ほか）。D3-M31「2と minへの換算の60の積」（[Machines.kt:74](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/drill/Machines.kt#L74)）。D3-P27 の補足に 2πf が抜けている（[Power.kt:280](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/drill/Power.kt#L280)）。D3-L44「試験電圧の1.5倍を掛けなかった」は「最大使用電圧に1.5を掛けなかった」が正しい（[Law.kt:42](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/drill/Law.kt#L42)）。
- **電験20　D3-M33 の1,800 min⁻¹は、商用電源の誘導電動機としては不自然【修正済み】**　出題の約13%。計算は正しい。[Machines.kt:111](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/drill/Machines.kt#L111)
- **電験21　途中の4桁の値を見て丸めると、答えの3桁と1つずれることがある【再現】**　出題の約2%。どちらの丸めも正しい。[Questions.kt:172](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/drill/Questions.kt#L172)　対応しない。途中値と答えは元の値を異なる桁数で丸めており、どちらも正しい。
- **電験22　2つの誤りが同じ値になると、説明が片方しか出ない【修正済み】**　D3-L49 と D3-M39。[Questions.kt:199](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/drill/Questions.kt#L199)　直し方：両方の説明を「または」でつなぐ。
- **電験23　出題される数値や区分が偏る【修正済み】**　D3-M30 の8極は約2%、D3-L49 の丙種は約18%。[Questions.kt:97](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/drill/Questions.kt#L97)
- **電験24　一度も使われない誤答の規則が5件ある**　D3-T04、T12、P26、M32、M38。利用者への影響はない。[Theory.kt:282](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/main/kotlin/jp/androidindielab/denken3calc/drill/Theory.kt#L282)　対応しない。利用者への影響がなく、規則を消すと乱数の消費順が変わって既存の問題の中身が変わる。

### 低：テスト

- **電験25　公開版が保存した記録を読めるかを確かめるテストがない【修正済み】**　保存形式を変えたときに、利用者の記録が消えても気付けない。`apps/denken3-calculation/src/test/` の [StudyTest.kt:17](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/test/kotlin/jp/androidindielab/denken3calc/drill/StudyTest.kt#L17)
- **電験26　確認用の例題集に載っていない内容がある【修正済み】**　補足52件、誤答の説明13件、B種接地や直流試験などの区分ごとの例題。[QuestionsTest.kt:144](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/test/kotlin/jp/androidindielab/denken3calc/drill/QuestionsTest.kt#L144)
- **電験27　画面に出す代入式が、計算と一致するかを確かめるテストがない【修正済み】**　今回は52種類を各300問で計算し直し、食い違いは0件だった。[QuestionsTest.kt:130](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/denken3-calculation/src/test/kotlin/jp/androidindielab/denken3calc/drill/QuestionsTest.kt#L130)

---

## Color Sort Factory（公開中 v0.1.20）

フォルダー：`apps/color-sort-factory/src/main/kotlin/jp/androidindielab/colorsortfactory/`

### 中

**CSF1　Android 7〜10 で画面が二重になり、記録が古い内容に戻ることがある【再現】【修正済み】**

インストール直後の「開く」から遊び始め、後でホーム画面のアイコンから開くと、同じアプリの画面がもう1組重なる。「戻る」で古い方の盤面が現れ、そこを操作すると、後から進めた同じステージの盤面と、後から更新した自己最少手数（別のステージの分も含む）が、古い内容で上書きされる。解放済みのステージは減らない。Android 11 以降では起きない見込み。

Codex は API 24 で、同じアプリを別タスクとして重ねて起動し（`NEW_TASK` と `MULTIPLE_TASK`）、記録が戻ることを確かめた。新しい画面でステージ2の記録を8手から6手に縮めた後、古い画面でステージ3の容器を1つ選ぶだけで、ステージ2の記録が8手に戻った。Claude も API 24 で、ストアの「開く」に近い形で起動し、ホームへ移ってからアイコンで開くと、同じタスクに画面が2組並ぶことを確かめた。4手に縮めたステージ1の記録は、古い画面でステージ2の容器を1つ選ぶだけで5手に戻った。実際の Google Play からの起動は未確認。

- 場所：[FactoryActivity.kt:26](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/color-sort-factory/src/main/kotlin/jp/androidindielab/colorsortfactory/FactoryActivity.kt#L26)、[GameActivity.kt:55](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/color-sort-factory/src/main/kotlin/jp/androidindielab/colorsortfactory/GameActivity.kt#L55)、[GameActivity.kt:267](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/color-sort-factory/src/main/kotlin/jp/androidindielab/colorsortfactory/GameActivity.kt#L267)、[FactoryProgress.kt:49](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/color-sort-factory/src/main/kotlin/jp/androidindielab/colorsortfactory/FactoryProgress.kt#L49)
- 直し方：Roll & Escape の [RollActivity.kt:83-88](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/RollActivity.kt#L83-L88) と同じ判定を、起動処理の先頭に入れる。`launchMode` の指定では直らない。ただし、この判定では Codex が再現した別タスクの起動は防げない。保存の前に最新の記録を読み直し、更新済みの自己最少手数を古い値で上書きしないようにする。

### 低

- **CSF2　「次のステージ」を素早く2回押すと、次の面のヒントが出る【再現】【修正済み】**　2回目が、同じ位置に現れた「ヒント」に当たる。[GameActivity.kt:155](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/color-sort-factory/src/main/kotlin/jp/androidindielab/colorsortfactory/GameActivity.kt#L155)　直し方：切り替え直後の短い間はヒントを受け付けない。
- **CSF3　「やり直し」に確認がなく、押し間違えると戻せない【再現】【修正済み】**　「元に戻す」と「ヒント」の間に同じ大きさで並んでいる。[GameActivity.kt:153](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/color-sort-factory/src/main/kotlin/jp/androidindielab/colorsortfactory/GameActivity.kt#L153)　直し方：1手以上進めていて、クリア前のときだけ確認を出す。
- **CSF4　基本のルールと操作が、アプリの中に書かれていない【再現】【修正済み】**　[strings.xml:3](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/color-sort-factory/src/main/res/values/strings.xml#L3)　直し方：ステージ1の説明を「容器をタップして一番上の球を選び、同じ色の上か空の容器へ」のように変える。
- **CSF5　行き止まりのとき、何手戻せばよいか分からない【再現】【修正済み】**　[GameActivity.kt:297](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/color-sort-factory/src/main/kotlin/jp/androidindielab/colorsortfactory/GameActivity.kt#L297)　直し方：1手ずつ戻しながら計算し、「あと3手戻すと解けます」と出す。
- **CSF6　続けてクリアした後に一覧へ戻ると、次の面が画面の外にある【再現】【修正済み】**　[FactoryActivity.kt:71](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/color-sort-factory/src/main/kotlin/jp/androidindielab/colorsortfactory/FactoryActivity.kt#L71)　直し方：次の面が変わったときだけ、そこまで動かす。
- **CSF7　文字を大きくすると、ボタンの文字の末尾が切れる【再現】【修正済み】**　計算では、「次のステージ」は幅360 dpで1.3倍から、幅320 dpではほかのボタンも切れる（この2つは端末では未確認）。端末では文字2.0倍で確かめ、幅411 dpでも「次のステージ」が切れた。API 24 の幅360 dpでは「元に戻す」「やり直し」も切れた。[GameActivity.kt:169](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/color-sort-factory/src/main/kotlin/jp/androidindielab/colorsortfactory/GameActivity.kt#L169)
- **CSF8　文字2.0倍の分割画面などで、ステージ16と26の盤面の高さが0になる【再現】【修正済み】**　容器が表示されず、遊べない。[GameActivity.kt:99](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/color-sort-factory/src/main/kotlin/jp/androidindielab/colorsortfactory/GameActivity.kt#L99)　直し方：高さが足りないときは説明文を省く。　API 37 の上下分割では、幅360 dpで高さがほぼ0になり、幅411 dpでは約60 dpに縮んで残った。API 24 の上下分割でも、ステージ26の盤面が約10 dpにつぶれて遊べなかった（ステージ16は未確認）。
- **CSF9　ボールを動かすたびに、「ヒント」が約0.23秒押せなくなる【再現】【修正済み】**　[GameActivity.kt:344](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/color-sort-factory/src/main/kotlin/jp/androidindielab/colorsortfactory/GameActivity.kt#L344)
- **CSF10　容器を選ぶだけでも、ヒントを押すだけでも、毎回ファイルへの書き込みを待つ（推定）【修正済み】**　書き込みの遅い端末では、反応が遅れる可能性がある。[GameActivity.kt:252](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/color-sort-factory/src/main/kotlin/jp/androidindielab/colorsortfactory/GameActivity.kt#L252)　直し方：選択やヒントだけのときは、待たない保存（`apply()`）にする。関連：[GameActivity.kt:267](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/color-sort-factory/src/main/kotlin/jp/androidindielab/colorsortfactory/GameActivity.kt#L267)。　手数が増えるほど書き込む量も増える。Codex の評価は「中」。遅れは測っていないため「低」とした。
- **CSF11　次の面に進んでも、面の番号と説明が TalkBack で読まれない（推定）【修正済み】**　[GameActivity.kt:217](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/color-sort-factory/src/main/kotlin/jp/androidindielab/colorsortfactory/GameActivity.kt#L217)
- **CSF12　キーボードで操作すると、どの容器を選んでいるか見分けにくい【再現】【修正済み】**　フォーカスの塗りと背景の明るさの差が小さい（1.40対1）。[FactoryBoard.kt:189](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/color-sort-factory/src/main/kotlin/jp/androidindielab/colorsortfactory/FactoryBoard.kt#L189)　API 24 では、コンベアと出荷順の枠は選んでも見た目が変わらない（CSF16）。
- **CSF13　公開済みの60面が変わっていないことを確かめるテストがない【修正済み】**　面を変えると、利用者のクリア記録が消えるおそれがある。`apps/color-sort-factory/src/test/` の [StagesTest.kt:10](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/color-sort-factory/src/test/kotlin/jp/androidindielab/colorsortfactory/StagesTest.kt#L10)
- **CSF14　ステージ一覧を縦から横に回転すると、「次」のステージが画面の外に出る【再現】【修正済み】**　列の数が違う横画面に、縦画面のスクロール位置をそのまま使うため。少し動かせば見える。API 37 で確認。[FactoryActivity.kt:69-77](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/color-sort-factory/src/main/kotlin/jp/androidindielab/colorsortfactory/FactoryActivity.kt#L69-L77)、[FactoryActivity.kt:155](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/color-sort-factory/src/main/kotlin/jp/androidindielab/colorsortfactory/FactoryActivity.kt#L155)　直し方：先頭に見えるステージの番号を基準に戻す。CSF6の直し方だけでは直らない。
- **CSF15　キーボード操作で「ヒント」などを押すと、選択位置が「ステージ選択」へ飛ぶ【再現】【修正済み】**　続けて Enter を押すと一覧へ戻る。手は失われない。「次のステージ」と、手数が0に戻ったときの「元に戻す」でも起きる。API 37 で確認。[GameActivity.kt:341-345](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/color-sort-factory/src/main/kotlin/jp/androidindielab/colorsortfactory/GameActivity.kt#L341-L345)　直し方：押したボタンが使えなくなるときは、選択位置を盤面などへ移す。
- **CSF16　Android 7.0 では、キーボードでコンベアや出荷順を選んでも、見た目が変わらない【再現】【修正済み】**　枠を太くする処理が、選択位置が移っただけでは動かない。API 37 では全体が明るくなり、見分けられた。[FactoryLane.kt:54](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/color-sort-factory/src/main/kotlin/jp/androidindielab/colorsortfactory/FactoryLane.kt#L54)　直し方：選択位置が変わったときにも枠を更新する。

---

## Roll & Escape（v0.1.15 が審査中）

フォルダー：`apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/`

審査を取り下げるほどの問題はなかった。次の版で直せばよい。

### 中

**Roll1　ステージ20の壁に、見えない引っかかりがある【再現】【修正済み】**

スタートのすぐ右にある縦の壁に触れたまま下へ転がると、壁の途中で止まる。右下へ傾け続ける限り抜けられず、その間もタイムは進む。左か、ほぼ真下へ動かせば抜けるので、クリアはできる。下の扉を狙う普通の操作でほぼ必ず当たり、計算では平均約0.9秒を失う。壁の端の判定に、計算誤差の余裕がないことが原因。

Claude が両端末で確かめた。API 24 では、指を離して同じ右下へのドラッグを12回やり直しても動かず、タイムは約3秒から44.8秒まで進んだ。左へ動かすと抜け、55.1秒でクリアできた。

- 場所：[RollRun.kt:315](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/RollRun.kt#L315)
- 直し方：判定に1e-9の余裕を持たせる。処理を移植して計算した範囲では、停止がなくなり、ステージ1〜10の基準の記録は変わらなかった。同じ誤差のあるステージ14と15（順路の外）も直る。

**Roll2　盤面の枠の外から始めたドラッグが効かず、ほかの指も効かなくなる【再現】【修正済み】**

横画面では、盤面の左右に約54〜112 dpの余白がある。そこから指を動かしても反応せず、その指が触れている間は、別の指で盤面やボタンを触っても反応しない。

- 場所：[RollBoard.kt:279](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/RollBoard.kt#L279)、[RollBoard.kt:282](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/RollBoard.kt#L282)
- 直し方：`false` ではなく `true` を返す。余白からの操作も受け付けるなら、枠の中かどうかの判定も外す。

**Roll3　アプリを離れている間に終了させられると、途中経過がないのに「再開」と出る【再現】【修正済み】**

「一時停止中」「再開」と表示されるが、ボールは開始位置に戻り、タイムは0.0秒になる。Codex が両端末のステージ1で確かめた。元のタイムは API 24 で7.0秒、API 37 で7.3秒だった。

- 場所：[RollActivity.kt:98](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/RollActivity.kt#L98)、[RollActivity.kt:103](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/RollActivity.kt#L103)、[RollActivity.kt:123](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/RollActivity.kt#L123)、[RollActivity.kt:307](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/RollActivity.kt#L307)
- 直し方：途中経過を復元する。復元しない場合は、一時停止ではなく開始前の画面を出す。

### 低

- **Roll4　通知を開いても一時停止しない【再現】【修正済み】**　通知シェードや、分割画面で隣のアプリを操作している間もタイムが進む（分割画面は端末では未確認）。[RollActivity.kt:141](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/RollActivity.kt#L141)
- **Roll5　分割画面や、文字と表示を最大にした画面で、主なボタンが隠れる【再現】【修正済み】**　「一時停止」「再開」「次のステージ」が、下のパネルをスクロールしないと見えない。[RollActivity.kt:395](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/RollActivity.kt#L395)　直し方：この行をスクロールの外に固定する。
- **Roll6　「次のステージ」や「再開」を素早く2回押すと、一時停止になる【再現】【修正済み】**　2回目が、同じ位置に現れた「一時停止」に当たる。[RollActivity.kt:376](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/RollActivity.kt#L376)
- **Roll7　ステージ28の動く壁のすき間が、ボールより0.01マスだけ狭い【再現】【修正済み】**　収まって見えるのに、挟まれてスタートに戻る。5秒ごとに一瞬だけ起きる。[AdvancedCourses.kt:148](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/AdvancedCourses.kt#L148)　直し方：壁の移動量を3.05に減らす。ステージ7でも上側の動く壁と右枠のすき間を0.40マスから0.50マスに広げた。
- **Roll8　遊んでいる途中で放置すると、画面が消えない【修正済み】**　[RollActivity.kt:317](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/RollActivity.kt#L317)　直し方：1〜2分触れていなければ一時停止する。　API 24 で、20秒触れなくても画面を点灯させ続ける指定が残ることを確かめた。実際に消灯しないことまでは比べていない。
- **Roll9　最短タイムの保存に失敗しても知らせない【修正済み】**　空き容量がないときなどに、次の起動で記録と次の面の解放が消えていることがある。[RollActivity.kt:456](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/RollActivity.kt#L456)　クリアしたときに設定の読み込みに失敗した場合も、「次のステージ」には進めるが、一覧では未解放のままになる可能性がある（[RollActivity.kt:440](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/RollActivity.kt#L440)、[RollActivity.kt:453](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/RollActivity.kt#L453)）。
- **Roll10　Android 7.0〜8.1 では、効果音が鳴っていないときの音量キーが着信音の音量を変える【再現】【修正済み】**　[RollActivity.kt:89](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/RollActivity.kt#L89)　直し方：`volumeControlStream` を1行で指定する。
- **Roll11　盤面の端からのドラッグが、「戻る」のジェスチャーと重なることがある【再現】**　API 29 以上ではプレイ中に左右の中央を除外した。Android の上限は片側200dpで、それを超える部分では「戻る」と重なることがある。　[RollBoard.kt:42](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/RollBoard.kt#L42)　API 37 で、枠の内側の左端から右へ引くと「戻る」と判定され、一時停止になった（2回中2回）。右端でも1回起きた。
- **Roll12　小さい画面の縦向きでは、ボールの直径が約1.2 mmしかない【再現】【修正済み】**　[RollActivity.kt:339](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/RollActivity.kt#L339)
- **Roll13　90 Hzや144 Hzの画面では、ボールの動きがわずかにがたつく【修正済み】**　タイムと判定には影響しない。[RollActivity.kt:73](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/RollActivity.kt#L73)
- **Roll14　「長く引くと強く傾き、落下中も計時します。」という説明が分かりにくい【再現】【修正済み】**　関係のない2つの説明を1文につないでいる。23面で表示される。[strings.xml:36](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/roll-escape/src/main/res/values/strings.xml#L36)
- **Roll15　壁に押し付けたまま転がす動きのテストがない【修正済み】**　Roll1を見つけられなかった理由。`apps/roll-escape/src/test/` の [CourseTest.kt:126](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/roll-escape/src/test/kotlin/jp/androidindielab/rollescape/CourseTest.kt#L126)　直し方：Roll1の修正と同じPRで足す。
- **Roll16　横画面で「ステージ選択」を素早く2回押すと、別のステージが始まることがある【再現】【修正済み】**　2回目が、一覧の同じ位置にあるステージに当たる。確認した画面ではステージ23で、解放済みのときだけ起きる。API 24 で確認。[RollActivity.kt:380](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/RollActivity.kt#L380)　直し方：Roll6と一緒に、画面の切り替え直後のタップを無視する。

---

## 公害防止管理者 水質、エネルギー管理士（公開中 v0.1.29）

フォルダー：`shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/`

### 中

**資格1　画面が切り替わったことが、TalkBack で伝わらない（推定）【修正済み】**

科目を開く、次の問題へ進む、履歴を開くといった操作で画面全体が差し替わるが、新しい画面の名前を知らせる処理も、読み上げ位置を移す処理もない。見出しの指定もない。

API 37 の公害防止管理者で TalkBack を有効にすると、科目を開いたときと一覧に戻ったときは、読み上げ位置が見出しへ自動で移った。五択の採点後は科目名に移り、「正解」には移らなかった。音声と API 24 は未確認。

- 場所：[StudyActivity.kt:414](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/StudyActivity.kt#L414)
- 直し方：画面ごとに名前（`accessibilityPaneTitle`）と見出しを設定する。五択の結果でも、空欄問題と同じように読み上げ位置を移す。

### 低

- **資格2　空欄問題の途中で戻ると、選んだ解答が確認なしで消える（エネ管のみ）【再現】【修正済み】**　「科目一覧へ」でも同じ。空欄は1問に4〜5か所ある。[StudyActivity.kt:152](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/StudyActivity.kt#L152)　直し方：1つ以上選んでいるときだけ確認を出す。
- **資格3　「次の問題」を素早く2回押すと、科目一覧に戻ることがある【再現】【修正済み】**　2回目が「科目一覧へ」に当たる。[StudyActivity.kt:244](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/StudyActivity.kt#L244)　直し方：採点の直後に使っている「短い間タップを無視する処理」を、画面の切り替え直後にも使う。　API 24 と 37 のエネルギー管理士で再現した。公害防止管理者では、2つのボタンの位置が重ならず起きなかった。
- **資格4　回転すると、五択の画面（解答前と結果）と学習履歴が先頭に戻る【再現】【修正済み】**　履歴は、「さらに表示」で開いた分も閉じる。[StudyActivity.kt:130](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/StudyActivity.kt#L130)　確かめたのは、114件の学習履歴と五択の解答前（API 37）、履歴の先頭への戻り（API 24）。五択の結果画面は未確認。関連：[StudyActivity.kt:122](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/StudyActivity.kt#L122)、[StudyActivity.kt:357](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/StudyActivity.kt#L357)
- **資格5　空欄の選択肢を開いたまま回転すると、閉じる【再現】【修正済み】**　選んだ解答は残る。[BlankQuestionView.kt:82](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/BlankQuestionView.kt#L82)
- **資格6　学習履歴に問題文が全文で並び、見渡しにくい【再現】【修正済み】**　空欄問題は1件で画面の半分以上を占める。[StudyActivity.kt:389](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/StudyActivity.kt#L389)　直し方：2〜3行で省略し、タップで開く。
- **資格7　科目を開くと、いつも1問目から始まる【再現】**　今は各科目3問なので影響は小さい。[StudyActivity.kt:186](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/StudyActivity.kt#L186)　直し方：問題を増やすときに、続きから始める処理を足す。
- **資格8　EM-BL-006 の選択肢を入れると、「接続前より変わらない」という不自然な文になる【修正済み】**　[energy_manager.json:461](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/content/qualifications/energy-manager/energy_manager.json#L461)　問題文の変更なので、本人の再確認が必要。
- **資格9　ボタンの影が、左右の端で切れて見える【修正済み】**　[StudyActivity.kt:409](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/StudyActivity.kt#L409)
- **資格10　使われていない「複数問を進める処理」が残っている【修正済み】**　[Study.kt:187](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/Study.kt#L187)
- **資格11　学習履歴を開くたびに、全件を画面と同じ処理で読み込む【修正済み】**　表示は50件ずつだが、読み込みと空欄の回答の解析は全件に対して行う。件数が増えると待ち時間が延びる可能性がある。[StudyHistory.kt:53](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/StudyHistory.kt#L53)、[StudyActivity.kt:333](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/StudyActivity.kt#L333)　直し方：集計と分割した読み込みに分ける。Codex の評価は「中」。今は6問と21問で、問題になる件数に達しにくいため「低」とした。　履歴を11,400件に増やしても停止や強制終了はなく、3秒後には一覧が出ていた（API 37。正確な時間は測っていない）。
- **資格12　未確認の問題を含むプレビュー版から通常版に戻すと、対象外の問題も集計され、問題文の代わりに内部のIDが出ることがある【修正済み】**　今の27問はすべて確認済みなので、公開版では起きない。[StudyActivity.kt:344](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/StudyActivity.kt#L344)、[StudyActivity.kt:390](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/StudyActivity.kt#L390)
- **資格13　エネ管の科目一覧で、「3問」が「3」と「問」に分かれて改行される【再現】【修正済み】**　標準の文字サイズの先頭のボタンで、2行目が「問」だけになる。両端末で確認。[StudyActivity.kt:184-185](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/StudyActivity.kt#L184-L185)　直し方：問題数の前で改行する。
- **資格14　EM-BL-002 の「C2H6」が、下付き文字になっていない【再現】【修正済み】**　ほかの問題では「Cu²⁺」と上付き文字を使っている。意味は通じ、解答にも影響しない。API 37 で確認。[energy_manager.json:174](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/content/qualifications/energy-manager/energy_manager.json#L174)　問題文の変更なので、本人の再確認が必要。資格8と一緒に直すとよい。

---

## 折り本・コピー本メーカー（提出前 v0.1.7）

フォルダー：`apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/`

### 高

**折り本1　作業用のファイルが消えた状態で上書き保存すると、保存先にあったPDFが空になる【再現】【修正済み】**

保存では、保存先のファイルを空にしてから、書き出すPDFを開く。書き出すPDFがなくなっていると、エラーが出たときには保存先の以前の内容も失われている。Codex が両端末で、出力用の一時ファイルを退避してからテスト用の既存PDFに上書きし、4,577バイトから0バイトになることを確かめた。

作業用のファイルが消える原因は、保存場所がキャッシュであること。Claude が API 24 で、キャッシュを消した後に既存のPDFへ上書きし、3回とも0バイトになることを確かめた。取り込んだ画像、原稿PDF、面付け後のPDFはすべてキャッシュに置かれる。Android は空き容量が少なくなるとキャッシュを自動で消し、設定の「キャッシュを削除」でも消える。消えた後も画面は残るが、先へ進むことも保存もできず、案内も原因と違う内容になる。

起きる条件は限られるが、利用者のファイルが元に戻せない形で失われるため「高」とした。

- 場所：[PdfDestination.kt:28](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/PdfDestination.kt#L28)、[BookletSession.kt:28](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/BookletSession.kt#L28)、[BookletSession.kt:312](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/BookletSession.kt#L312)
- 直し方：保存では、書き出すPDFを先に開き、開けなければ保存先に触れずにエラーを出す。作業フォルダーはキャッシュの外（`filesDir` か `noBackupFilesDir`）へ移す。直した後は、既存の内容がバイト単位で変わらないことを確かめる。

### 中

**折り本2　確認なしで、取り込んだ画像と並べ替えがすべて消える【再現】【修正済み】**

「ページの順番」で戻る操作をするか、「ホームに戻る」を押すと、確認なしで最初からになる。設定画面の「ホームに戻る」でも同じ。用紙1枚の本では、仕上がりの確認で「設定に戻る」を素早く2回押したときに、2回目が「ホームに戻る」に当たることもある。API 24 では、用紙1枚の折り本で外側の余白を5 mmにすると2回中2回起き、余白0 mmでは起きなかった（1回）。API 37 では、16ページの本で1回試し、起きなかった。端末にある元の画像は消えない。

- 場所：[MainActivity.kt:178](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L178)、[MainActivity.kt:449](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L449)、[MainActivity.kt:535](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L535)、[MainActivity.kt:647](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L647)
- 直し方：画像を取り込んでいるときだけ、確認を出す。

**折り本3　見本の「BINDING」の矢印が、綴じ側と反対を指すことがある【再現】【修正済み】**

「見本で試す」を開いた後に綴じ方向を変えると、見本の色帯と矢印が、8ページすべてで綴じ側の反対を指す。面付けは正しいが、試し刷りで向きを確かめる人が混乱する。Codex が API 24 で、右綴じから左綴じに変えて確かめた。見本を開き直すと正しい向きになる。

- 場所：[BookletSession.kt:98](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/BookletSession.kt#L98)、[BookletSession.kt:224](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/BookletSession.kt#L224)、[PdfFiles.kt:246](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/PdfFiles.kt#L246)
- 直し方：見本を開いていることを覚えておき、綴じ方向が変わったら見本を作り直す。`open(null)` をそのまま呼ぶと、ホームに戻ってしまう。

**折り本4　Photoshop で保存したプログレッシブ JPEG の多くを取り込めない【再現】【修正済み】**

正常なファイルでも「データが壊れているか、読み込めません。書き出し直してください。」と表示される。同じ設定で書き出し直しても直らない。Adobe の情報が12バイトちょうどでない画像を拒否しているため。

Photoshop で作った実物は使わず、プログレッシブ JPEG に Adobe の情報を加えたファイルで確かめた。

- 場所：[JpegImage.kt:96](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/JpegImage.kt#L96)
- 直し方：12バイト以上なら受け付け、PDFに書き出すときは先頭の12バイトだけを使う。

**折り本5　画像の並べ替えに手間がかかり、続けて押すと元に戻る【再現】【修正済み】**

移動は1ページずつで、追加した画像は必ず末尾に入る。100枚の原稿に足した1枚を3ページ目へ入れるには、98回押すことになる。しかも、同じ位置で続けて押すと、2回目は入れ替わって来た別の画像に効き、元の並びに戻る。

- 場所：[MainActivity.kt:432](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L432)
- 直し方：「○ページ目へ移動」を加える。

**折り本6　読み込みを中止しても裏で止まらず、次の原稿を開けないことがある（推定）【修正済み】**

クラウドの原稿の読み込み中に提供元のアプリが応答しなくなると、「中止」を押しても裏の処理が続く。次に選んだ原稿や見本も、前の読み込みが終わるまで始まらない。アプリを開き直せば使える。

- 場所：[BookletSession.kt:102](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/BookletSession.kt#L102)
- 直し方：提供元に中止を伝え、前の処理が残っていれば新しい処理用スレッドに切り替える。

**折り本7　エラー、中止、処理の開始が TalkBack で読み上げられない【修正済み】**

ホーム、設定、「ページの順番」で起きる。電験2と同じ原因で、文字を毎回新しく作っているため、自動読み上げの指定が働かない。

- 場所：[MainActivity.kt:303](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L303)
- 直し方：作り直しで消えない通知用の文字を1つ置き、中身だけを差し替える。

**折り本10　記録上のページ数が実際と違うPDFで、強制終了するか、ページが抜ける【再現】【修正済み】**

Codex が両端末で、記録上は1ページ、実際に読めるページは0件のPDFを渡し、設定画面の描画中に `IllegalArgumentException: Failed requirement.` で終了することを確かめた。コードの上では、201ページ以上読める場合も、作り方が「中綴じ」（初期値）なら終了し、一部のページだけが読めない場合は知らせなしに抜ける。Claude が API 24 で両方を確かめた。後者は、10ページのPDFを途中で切ったファイルが、警告なしに「原稿 6ページ」として開いた。ダウンロードが途中で切れたPDFでも起こりうる。

Codex の評価は「高」、Claude は「低」。強制終了を再現できた一方、正常なPDFでは起きないため「中」とした。

- 場所：[PdfFiles.kt:88](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/PdfFiles.kt#L88)、[MainActivity.kt:502](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L502)、[BookletSession.kt:252](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/BookletSession.kt#L252)、[Imposition.kt:86](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/Imposition.kt#L86)
- 直し方：実際に読めたページの数も調べ、記録との不一致や1〜200ページの範囲外を、読み込み時に断る。

### 低：作業が失われる、止まる

- **折り本8　「削除」を素早く2回押すと、次の画像まで消える【再現】【修正済み】**　元に戻す操作はなく、入れ直すと末尾に付く。気付かなければ、ページの抜けた本になる。[MainActivity.kt:435](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L435)　直し方：「元に戻す」を付けるか、削除の直後は短い間受け付けない。
- **折り本9　「別の原稿を選ぶ」で開けないPDFを選ぶと、元の原稿も閉じる【再現】【修正済み】**　読み込みを中止しても同じ。[BookletSession.kt:90](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/BookletSession.kt#L90)　直し方：新しい原稿を開けてから、古い原稿を片付ける。
- **折り本11　保存先のアプリが応答しないと、画面から抜けられない（推定）【修正済み】**　「保存しています…」のまま、中止も戻る操作もできない。[MainActivity.kt:174](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L174)　直し方：保存が長引いたら「中止」を出す。
- **折り本12　「この順番で進む」と「中止」が同じ位置で入れ替わり、素早く2回押すともう一方に当たる【修正済み】**　どちらの向きでも起きる。[MainActivity.kt:445](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L445)　動作確認では処理がすぐに終わり、「中止」には当たらなかった。API 24 では、代わりに次の画面の「仕上がりを確認」が押され、設定を見ないまま進んだ（4回中4回）。API 37 では3回とも設定画面で止まった。
- **折り本13　画像の選択画面が2枚重なったとき、下の画面で選んだ画像が無視される（推定）【修正済み】**　「画像を選ぶ」を素早く2回押し、上の画面を戻る操作で閉じたときに起きる。[BookletSession.kt:130](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/BookletSession.kt#L130)
- **折り本14　プレビューの描画中に戻る操作をすると、設定に戻らず、空のプレビューが残る【再現】【修正済み】**　[MainActivity.kt:175](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L175)
- **折り本15　「共有」の準備中に別のアプリへ移ると、戻っても共有画面が出ない【修正済み】**　大きなPDFのときに限られる。[BookletSession.kt:80](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/BookletSession.kt#L80)
- **折り本16　原稿名の60文字目に絵文字があると、保存名の末尾が壊れ、保存に失敗する【再現】【修正済み】**　[BookletSession.kt:303](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/BookletSession.kt#L303)　API 24 で、名前を変えずに保存すると失敗し、0バイトのファイルが残ることを2回確かめた。共有は、共有先のアプリの起動までは進んだ。
- **折り本43　上書き保存に失敗したとき、保存先が壊れた可能性の案内が別のエラーで消えることがある【再現】【修正済み】**　キャッシュが消えた後、「次へ」を押してから上書き保存すると起きる。保存の後に自動で描画をやり直し、その失敗の案内で上書きされる。API 24 で確認。[BookletSession.kt:361](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/BookletSession.kt#L361)　直し方：折り本1と一緒に、保存失敗の案内を残す。

### 低：画像の取り込み

- **折り本17　向きの情報を持つPNGが、横倒しのまま取り込まれる【再現】【修正済み】**　スマートフォンの写真をパソコンでPNGに変換した場合など。JPEGは自動で直る。[PngImage.kt:131](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/PngImage.kt#L131)　直し方：PNGの `eXIf` からも向きを読む。
- **折り本18　ファイル名の全角数字が、数の順に並ばない【再現】【修正済み】**　「原稿１０.png」が「原稿２.png」より前になる。[ImageData.kt:83](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/ImageData.kt#L83)
- **折り本40　画像の名前に、ファイルのサイズが入ることがある【再現】【修正済み】**　名前を列名ではなく「最初の列」として読んでいる。Codex が両端末で、サイズ、名前の順に列を返すテスト用の提供元を使い、`image.png` が `0` として取り込まれることを確かめた。名前順の並びにも影響しうる。[BookletSession.kt:118](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/BookletSession.kt#L118)、[BookletSession.kt:148](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/BookletSession.kt#L148)　直し方：列名で探し、なければ代わりの名前を使う。Codex の評価は「中」。頼んだ列だけを返す通常の提供元では起きないため「低」とした。
- **折り本41　画像の一覧で行を使い回さず、表示のたびに縮小画像を画面と同じ処理で読む**　縮小画像は長辺192 px以下と小さく、引っかかりが出るかは測っていない。[MainActivity.kt:384](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L384)　直し方：200ページ相当で測ってから決める。　API 37で200枚を連続スクロール。241フレーム中、遅延1件、UIスレッドの遅延0件。行生成や画像読み込みによる引っかかりを確認できず変更なし。

### 低：案内と表示

- **折り本19　通信や権限のエラーでも、「ファイルが壊れていないか確認し」と案内する【修正済み】**　[BookletSession.kt:404](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/BookletSession.kt#L404)
- **折り本20　原因に合わない案内がほかにもある【修正済み】**　読み込みや面付けの途中で空き容量が足りないときにも「別の保存先を選んでください」と出る（[BookletSession.kt:454](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/BookletSession.kt#L454)）。画像の選択画面を開けないときにも「PDFを扱えるアプリが端末にあるか」と出る（[MainActivity.kt:211](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L211)）。
- **折り本21　書き出すPDFの容量が、どこにも表示されない【修正済み】**　セブン-イレブンの netprint は、[法人向けの仕様](https://www.fujifilm.com/fb/ja/solutions/wide-variety/multicopy/print/netprint/business/spec)では1ファイル10 MBまでで、3 MBの写真を8枚使うと超える（一般向けの上限は未確認）。[MainActivity.kt:637](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L637)　直し方：仕上がりの確認に容量を出す。
- **折り本22　「読み込めなかった画像」の警告を消せない【再現】【修正済み】**　直した画像を追加しても残る。[BookletSession.kt:180](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/BookletSession.kt#L180)
- **折り本23　アプリを離れている間に終了させられると、説明なしでホームに戻る【再現】【修正済み】**　[MainActivity.kt:82](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L82)　直し方：「作業中の内容は失われました」と1行出す。
- **折り本24　仕上がりのプレビューを拡大できず、全体の何番目かも出ない【再現】【修正済み】**　枠の高さも固定で、横画面のスマートフォンでは1枚が収まらず、タブレットでは小さい。[MainActivity.kt:623](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L623)　拡大機能は今回の対象外。
- **折り本25　押せない「仕上がりを確認」が、押せるときとほとんど同じ見た目【再現】【修正済み】**　[MainActivity.kt:830](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L830)
- **折り本26　仕上がりの確認から戻ると、設定画面がいつも先頭になる【再現】【修正済み】**　[MainActivity.kt:279](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L279)
- **折り本27　「印刷と折り方」が、画面を回転すると閉じる【再現】【修正済み】**　折る作業中に見る画面なので、開き直しと読み直しが必要になる。[MainActivity.kt:737](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L737)
- **折り本28　折り図の線が、画面の細かい端末ほど細くなる【再現】【修正済み】**　「破線で折り、実線を切る」と案内しているが、見分けにくい。[FoldDiagram.kt:13](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/FoldDiagram.kt#L13)　直し方：線の太さと間隔に画面密度を掛ける。　API 24 では、破線にもならない（折り本42）。
- **折り本42　Android 7.0 で、「印刷と折り方」の図の折り線が破線にならない【再現】【修正済み】**　すべて実線になり、「図の破線で折り目を付け」という案内と合わない。切り込みは太い赤線なので見分けられる。古い Android だけの問題とみられる（推定）。[FoldDiagram.kt:42](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/FoldDiagram.kt#L42)　直し方：`drawLine` ではなく `drawPath` で描く。
- **折り本29　切り欠きのある Android 9 と 10 の端末で、上に余分な空白が出る（推定）【修正済み】**　[MainActivity.kt:128](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L128)　API 28・29はコード確認のみ。
- **折り本30　画面下のナビゲーションバーが濃い紺色になる【再現】【修正済み】**　Android 14以前と、Android 15の3ボタン操作。見た目だけの問題。[styles.xml:8](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/res/values/styles.xml#L8)
- **折り本44　余白のスライダーの押せる高さが、約18 dpしかない【再現】【修正済み】**　設計書は48 dp以上。高さの指定が効いていない。両端末で確認。[MainActivity.kt:745](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L745)　直し方：高さを48 dpに固定する。
- **折り本31　端末の言語に日本語がないと、ダイアログの漢字が中国語の字形になることがある【修正済み】**　[MainActivity.kt:792](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L792)、[PrivacyPolicy.kt:25](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/shared/game-ui/src/main/kotlin/jp/androidindielab/gameui/PrivacyPolicy.kt#L25)　共通の PrivacyPolicy は未修正。
- **折り本32　TalkBack の細かい点【修正済み】**　余白のスライダーが mm ではなく割合で読まれる（[MainActivity.kt:747](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L747)）。最初のページの「前へ」が「この先のページはありません」と読まれる（[MainActivity.kt:687](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L687)）。選択画面を閉じた後、読み上げ位置が前の項目へ移る（[MainActivity.kt:791](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L791)）。

### 低：内部の作りと今後の機能

- **折り本33　保存先によっては、成功した保存が「壊れた可能性」と表示される（推定）**　該当する実在のサービスは確認できていない。[PdfDestination.kt:35](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/PdfDestination.kt#L35)　実際に該当する保存先が未確認のため見送り。
- **折り本34　印刷の既定値（100%、両面のとじ方）がPDFに入っていない**　[PdfFiles.kt:137](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/PdfFiles.kt#L137)　印刷設定の埋め込みは出力仕様の追加になるため見送り。
- **折り本35　ほかのアプリの「共有」や「アプリで開く」から原稿を受け取れない**　[AndroidManifest.xml:14](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/AndroidManifest.xml#L14)　外部からの受け取りは新機能のため見送り。
- **折り本36　処理の種類を、画面の文言で見分けている【修正済み】**　文言だけを直すと、保存中の保護などが外れる。[MainActivity.kt:174](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L174)
- **折り本37　戻る操作のコメントが、実際の動作と違う【修正済み】**　[MainActivity.kt:167](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/MainActivity.kt#L167)
- **折り本38　PDFの書き込みがまとめられていない【修正済み】**　内容は正しい。[PdfFiles.kt:274](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/main/kotlin/jp/androidindielab/booklet/PdfFiles.kt#L274)
- **折り本39　104ページのテストが、名前にあるメモリの使い方を検査していない【修正済み】**　測った値をログに出すだけ。`apps/booklet-maker/src/androidTest/` の [PdfImpositionTest.kt:364](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/booklet-maker/src/androidTest/kotlin/jp/androidindielab/booklet/PdfImpositionTest.kt#L364)

---

## 水質・排水計算（提出前 v0.1.11）

フォルダー：`apps/water-calculator/src/main/kotlin/jp/androidindielab/watercalc/`

### 中

**水質1　薬品注入量の説明どおりに入れると、必要量の約8分の1になることがある【再現】【修正済み】**

「製品（薬液）として」を選ぶと、濃度の欄がないのに「薄めた後の濃度と比重を使ってください」と案内する。原液や粉末の製品量で決めた注入率のまま、薄めた液の比重だけを入れると、薄めた分だけ少ない注入量が警告なしで出る。確かめた例では、必要な277.8 mL/minに対して32.68 mL/minになった。API 37 で32.68 mL/minになることを、API 24 では別の値で同じ案内と警告なしの結果を確かめた。

- 場所：[CalculationContent.kt:70](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/water-calculator/src/main/kotlin/jp/androidindielab/watercalc/CalculationContent.kt#L70)
- 直し方：計算式は変えず、説明を基準ごとに分ける。製品基準では「薄めた液は『有効成分として』を選び、液に含まれる製品の質量%と液の比重を入れる」と案内する。

**水質2　「0,125」が125として計算される【再現】【修正済み】**

小数点のつもりでカンマを打ち、整数部が0で小数部がちょうど3桁のとき（「0,125」「0,500」など）、エラーにならず値が1,000倍になる。Codex が両端末の汚濁負荷量で、水量100 m³/日のとき、「0,125」は12.5 kg/日、「0.125」は0.0125 kg/日になることを確かめた。

- 場所：[NumberInput.kt:6](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/water-calculator/src/main/kotlin/jp/androidindielab/watercalc/calc/NumberInput.kt#L6)
- 直し方：桁区切りの先頭の組を、1〜9で始まる形に限る。「1,234.5」は今までどおり使える。

**水質3　Android 11 以降で、下のほうの入力欄がキーボードに隠れる【再現】【修正済み】**

数字を打ち始めても自動ではスクロールしない。薬品注入量の「注入率」「薬液の濃度」「比重」は、標準の文字サイズでも隠れやすい。

- 場所：[CalculatorActivity.kt:145](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/water-calculator/src/main/kotlin/jp/androidindielab/watercalc/CalculatorActivity.kt#L145)
- 直し方：キーボードの分の余白を、スクロール画面ではなく外側の枠に付ける。水質4も同時に直る。

**水質4　Android 11 以降で、エラー文がステータスバーの裏に入る【再現】【修正済み】**

画面の上に外れた欄に間違いがあると、「計算する」を押してもエラー文の1行目が見えない。1行だけの「値を入力してください。」は全部隠れることが多く、ボタンが効いていないように見える。

- 場所：[CalculatorActivity.kt:343](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/water-calculator/src/main/kotlin/jp/androidindielab/watercalc/CalculatorActivity.kt#L343)
- 直し方：水質3の修正で直る。欄名まで見せるには、エラー文ではなく欄全体を表示範囲に入れる。

**水質5　計算結果が TalkBack で読み上げられない【修正済み】**

電験2と同じ原因で、結果の文字を毎回新しく作っているため、自動読み上げの指定が働かない。

- 場所：[CalculatorActivity.kt:380](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/water-calculator/src/main/kotlin/jp/androidindielab/watercalc/CalculatorActivity.kt#L380)
- 直し方：結果の文字を常に画面に置いて中身だけを差し替えるか、計算後に読み上げ位置を結果へ移す。

**水質6　TalkBack で、計算画面の見出しと欄名が1つの項目にまとまる【修正済み】**

「結果」「途中式」「注意」へ、見出し単位で移動できない。

- 場所：[CalculatorActivity.kt:99](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/water-calculator/src/main/kotlin/jp/androidindielab/watercalc/CalculatorActivity.kt#L99)
- 直し方：画面全体が受けているフォーカスを、読み上げ対象外の小さな部品に移す。

### 低

- **水質7　「入力値と単位を確認してください」が一番下に出て、気付きにくい【再現】【修正済み】**　大きな文字で1,000分の1の結果が出ても、警告は途中式や参考範囲より下にある。[CalculatorActivity.kt:393](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/water-calculator/src/main/kotlin/jp/androidindielab/watercalc/CalculatorActivity.kt#L393)　直し方：警告があるときだけ、結果のすぐ下に出す。
- **水質8　希釈で、あり得ない原液の濃さを入れても警告が出ない【再現】【修正済み】**　前回の単位 g/L が残ったまま、mg/L のつもりで120,000を入れると、答えが1,000分の1になる。[Calculators.kt:126](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/water-calculator/src/main/kotlin/jp/androidindielab/watercalc/calc/Calculators.kt#L126)　直し方：物理的にあり得ない濃さなら、同じ警告を出す。
- **水質9　根拠の画面に薬品注入量の式が2つ並び、どちらがどの基準か分からない【再現】【修正済み】**　[strings.xml:132](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/water-calculator/src/main/res/values/strings.xml#L132)
- **水質10　単位を m³/h にしても、欄名が「1日の水量」のまま【再現】【修正済み】**　[strings.xml:41](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/water-calculator/src/main/res/values/strings.xml#L41)
- **水質11　キーボードのキーがどの欄でも「完了」で、次の欄へ進めない【再現】【修正済み】**　[CalculatorActivity.kt:164](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/water-calculator/src/main/kotlin/jp/androidindielab/watercalc/CalculatorActivity.kt#L164)　水質3を先に直す。
- **水質12　横画面で、キーボードによっては入力中に欄名と単位が見えなくなる【再現】【修正済み】**　[CalculatorActivity.kt:164](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/water-calculator/src/main/kotlin/jp/androidindielab/watercalc/CalculatorActivity.kt#L164)
- **水質19　入力中に欄の下の説明文を押すと、続けて打った数字が入らない【再現】【修正済み】**　選択位置が説明文に移り、キーボードも数字用から英字用に変わる。外付けキーボードの Enter でも、次の欄ではなく説明文に移る。API 24 で確認。[CalculatorViews.kt:15](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/water-calculator/src/main/kotlin/jp/androidindielab/watercalc/CalculatorViews.kt#L15)　直し方：欄の説明文とエラーの文を選択できないようにする。
- **水質13　一覧の項目を素早く2回押すと、計算画面が2枚開くことがある（推定）【修正済み】**　[MainActivity.kt:37](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/water-calculator/src/main/kotlin/jp/androidindielab/watercalc/MainActivity.kt#L37)　両端末で連打したが、開いた画面は毎回1枚だった。処理の遅い端末では未確認。
- **水質14　回転すると、一覧と根拠の画面が先頭に戻る【再現】【修正済み】**　[ReadingViews.kt:34](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/shared/game-ui/src/main/kotlin/jp/androidindielab/gameui/ReadingViews.kt#L34)　確かめたのは根拠の画面だけで、一覧は未確認。
- **水質15　2つ目以降の結果の文字が、設計書より小さい【修正済み】**　設計書は24 sp以上、実際は22 sp。[CalculatorActivity.kt:373](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/water-calculator/src/main/kotlin/jp/androidindielab/watercalc/CalculatorActivity.kt#L373)
- **水質16　計算画面の動作を確かめる自動テストがない【修正済み】**　[build.gradle:28](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/water-calculator/build.gradle#L28)
- **水質17　アプリを離れている間に終了させられると、入力値と結果が消える【再現】**　Codex が両端末の汚濁負荷量で確かめた。回転では消えない。履歴を保存しない設計の範囲内なので、不具合ではなく改善の候補。[CalculatorActivity.kt:90](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/water-calculator/src/main/kotlin/jp/androidindielab/watercalc/CalculatorActivity.kt#L90)　直し方：作業中の値だけを一時的に復元するかを決める。
- **水質18　希釈で原液と目標の濃度が非常に近いと、原液の量と作る量が同じ表示になる【再現】【修正済み】**　原液1 g/L、目標999.96 mg/L、作る量1 L など。結果を、1,000未満は有効数字4桁、1,000以上は整数に丸めて表示するため。[NumberFormat.kt:10](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/water-calculator/src/main/kotlin/jp/androidindielab/watercalc/calc/NumberFormat.kt#L10)　直し方：表示の桁数か注記を検討する。　API 37 では、原液50 g/L、目標49,999 mg/L、作る量2 m³で、どちらも2,000 Lと出た。mL の行では差が分かる。

---

## 複数アプリ、リリース、文書

リリース用の設定と `gradle/` の変更は、複数アプリの新しい版を出すことになる。予定済みの `org.gradle.jvmargs` の変更と、同じPRにまとめるとよい。

### 低

- **共通1　Android 7〜10 で、アプリの画面が二重に重なる【再現】**　CSF1と同じ原因で、電験、水質、資格2アプリ、折り本でも起きる見込み。途中の問題や入力が消えたように見えるが、記録は失われない。[RollActivity.kt:83-88](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/roll-escape/src/main/kotlin/jp/androidindielab/rollescape/RollActivity.kt#L83-L88) と同じ判定で直る。資格は `onDestroy` の `history.close()`、折り本は `session` が作られる前に終了しないよう、判定を置く位置に注意する。　API 24 の電験、水質、資格2アプリで再現した。折り本は未確認。　対象の全5アプリ（電験、水質、折り本、資格2アプリ）で【修正済み】。
- **共通2　Android 16 以降で、アプリを閉じるときの「戻る」の予告アニメーションが出ない【再現】**　折り本、Roll & Escape、資格2アプリ。閉じる動作は正しい。　確かめたのは公害防止管理者だけ。　対象の全4アプリ（折り本、Roll & Escape、資格2アプリ）で【修正済み】。
- **共通3　折り本以外の6アプリに、Kotlin のライブラリ（Apache License 2.0）の表示がない**　利用者への害はないが、ライセンスの条件への形式的な対応が漏れている。
- **共通4　実用アプリ5本は、端末をダークテーマにしても明るいまま【再現】**　未対応の機能で、不具合ではない。　確かめたのは電験とエネルギー管理士。読めない色はなかった。
- **共通5　実用アプリ5本は、横向きのタブレットで1行が約77文字になり、読みにくい**　直し方：本文の幅に640〜720 dp程度の上限を付ける。
- **共通6　テストだけを変えた場合も、新しい版が公開される**　ゲーム2本、水質、折り本、電験。[release-booklet-maker.yml:8](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/.github/workflows/release-booklet-maker.yml#L8) など。
- **共通7　Gradle の配布ファイルを照合する値がなく、通信エラーでの再試行もしない**　[gradle-wrapper.properties:3](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/gradle/wrapper/gradle-wrapper.properties#L3)
- **共通8　署名を行うジョブで、外部の部品をタグで指定している**　タグが悪意のある内容に付け替えられると、署名鍵を盗まれるおそれがある。[release-game.yml:51](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/.github/workflows/release-game.yml#L51)、[release-on-merge.yml:70](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/.github/workflows/release-on-merge.yml#L70)　直し方：コミットの番号で固定する。
- **共通9　`.gitignore` に `.DS_Store` がない**　また、Git に入っていない `gradle/gradle-daemon-jvm.properties` を誤ってコミットすると、7アプリすべての新しい版が公開される。[.gitignore:1](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/.gitignore#L1)
- **共通10　公開サイトをスマートフォンで大きく拡大すると、紹介文の端が切れる【修正済み】**　標準の拡大率では起きない。[styles.css:75](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/site/styles.css#L75)
- **共通11　文書に古い記述や誤りが残っている**
  - 公害防止とエネ管の提出メモに、初回公開前の確認項目が残っている（[submission.md:124](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/pollution-study/google-play/submission.md#L124) など）【修正済み】。
  - 同じ2つの提出メモの「端末での表示名」が、実際にアイコンの下に出る「公害防止水質」「エネ管演習」と違う（[submission.md:99](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/pollution-study/google-play/submission.md#L99)、[submission.md:101](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/energy-manager/google-play/submission.md#L101)）【修正済み】。
  - Roll & Escape の提出メモに、まだない v0.1.16 が「次に提出する版」と書かれている（[submission.md:107](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/apps/roll-escape/google-play/submission.md#L107)）。
  - 水質計算の薬品の資料確認は済んでいるのに、計画書では公開前の作業のまま（[android_app_development_project_master_plan.md:168](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/android_app_development_project_master_plan.md#L168)）【修正済み】。
  - 折り本の試し刷りの結果が、計画書、README、設計書、提出メモの4か所に反映されていない（[android_app_development_project_master_plan.md:132](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/android_app_development_project_master_plan.md#L132) など）【修正済み】。2027年1月1日にユーザーが中綴じと8ページ折り本の両方を試したと回答。印刷に使った機種は未記録。
  - 空欄問題の設計書が、実装前の説明のまま（[blank-question-design.md:11](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/docs/qualification-learning/blank-question-design.md#L11)）【修正済み】。
- **共通12　PRに追加で push したとき、テストとビルドが自動で動かない**　今は手元で確かめる決まりにしている。[pr-checks.yml:5](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/.github/workflows/pr-checks.yml#L5)　直し方：更新時の自動実行を検討する。

---

## 対応しないと判断した指摘

**更新で選択肢の順序が変わると、五択の正誤がずれる（Codex 17）**　五択の回答を番号だけで保存している点は事実（[StudyActivity.kt:129](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/StudyActivity.kt#L129)、[StudyActivity.kt:270](https://github.com/kmr-gks/android-indie-lab/blob/7a277f0/shared/qualification-learning/src/main/kotlin/jp/androidindielab/learning/StudyActivity.kt#L270)）。ただし、Google Play での通常の更新では、Android が開いていた画面と途中の状態を破棄するため、ずれた状態で復元されることはないと考えられる（Android のソースからの判断で、端末では未確認）。保存済みの履歴には、選択肢の番号ではなく正誤が記録されている。

---

## 確認できたことと限界

### Codex がエミュレーターで確かめたこと

- 7アプリすべてが両端末で起動した。
- 公害防止管理者の水質概論3問と、エネルギー管理士の必須基礎3問を両端末で操作し、五択の選択保持、空欄の未回答警告、採点、履歴表示を確かめた。
- 電験三種の縦画面と横画面での演習・電卓・復元・復習、資格の学習履歴、折り本の既存の端末テストは、両端末で失敗がなかった。折り本1、折り本10、折り本40は専用の追加テストで再現した。
- 水質・排水計算は、8機能・9通りの通常の入力で、両端末の結果が一致した。
- Color Sort Factory は両端末でステージ1を4手でクリアした。Roll & Escape は API 24 でステージ1の星3クリアとステージ2の解放を確かめた。

### Claude がエミュレーターで確かめたこと

- 既知の91件を対象にし、74件が再現した。残りは、一部が記録と違ったか、再現しなかったか、確かめられなかった。新しい指摘11件は、別の担当が最初から操作し直して再現した。
- 強制終了は、折り本10の壊れたPDFだけだった。ANR はなかった。
- 折り本と電験の既存の端末テストは、両端末で成功した（折り本の大容量画像のテストは任意のため未実施）。
- 電験は API 24 で全52種類を含む69問を解き、正答と採点が独立の計算と一致した。資格2アプリの全27問の採点と集計も一致した。
- 水質は API 37 で8機能の計算結果が、ホストでの計算と一致した。
- 折り本は、保存したPDFのページの並びが正しいことを確かめた。
- Color Sort Factory は API 24 でステージ1〜11、26、55、60をクリアした。Roll & Escape は API 24 でステージ1〜5、10、14、15、20、28、30をクリアした。

### Claude がコードと計算で確かめたこと

- 折り本の面付け（折り本と中綴じ、右綴じと左綴じ、短辺とじと長辺とじ）と、折り方・印刷の説明が一致する。
- Color Sort Factory の60面は、すべて表示どおりの最短手数で解ける。
- Roll & Escape の30ステージは、すべてクリアできる。タイムと星の判定も正しい。
- 電験三種の52種類は、各300問を計算し直して、正答と代入式に食い違いがなかった。
- 水質・排水計算の8つの計算式と単位の換算は正しい。
- 資格2アプリの27問は、正答と解説に誤りがなかった。
- 端末の新旧の違いで強制終了する呼び出しは見つからなかった。
- リリース処理の版番号と署名鍵の扱い、公開サイトのリンクとプライバシーポリシーに問題はなかった。

### 確かめていないこと

- 実機、配布用の署名版、TalkBack の実際の読み上げ、紙への印刷。
- Google Play からの実際の起動、応答しない保存先やクラウド。
- 全ステージと全入力条件での操作、外部の保存先ごとの互換性、大容量の画像専用のテスト。

## 既知の項目を端末で確かめた結果

Claude が2026-12-29に操作した結果。○は再現、△は一部が記録と違う、×は再現せず、？は試したか検討したが確かめられず、空欄は対象外。△と×の内容は各項目に書いた。Codex の再現結果と、新しい11件は含まない。

| 項目 | API 24 | API 37 |
| --- | :---: | :---: |
| 電験1 | ○ | ○ |
| 電験2 | ？ | △ |
| 電験3 | ○ | ○ |
| 電験4 | ○ | ○ |
| 電験5 | ○ | ○ |
| 電験6 | ○ | ○ |
| 電験7 | ○ | ○ |
| 電験8 | ○ | ○ |
| 電験9 | ？ | ○ |
| 電験10 | △ | ○ |
| 電験11 | ○ | ○ |
| 電験12 | ？ |  |
| 電験15 | ○ |  |
| 電験16 | ○ |  |
| 電験21 | ○ |  |
| CSF1 | ○ |  |
| CSF2 | ○ | ○ |
| CSF3 | ○ |  |
| CSF4 | ○ |  |
| CSF5 | ○ |  |
| CSF6 | ○ |  |
| CSF7 | ○ | ○ |
| CSF8 | ○ | ○ |
| CSF9 | ○ |  |
| CSF10 | ？ |  |
| CSF11 | ？ |  |
| CSF12 | ○ | ○ |
| Roll1 | ○ | ○ |
| Roll2 | ○ | ○ |
| Roll4 | ○ | ○ |
| Roll5 | ○ | ○ |
| Roll6 | ○ | ○ |
| Roll7 | ○ |  |
| Roll8 | △ |  |
| Roll10 | ○ |  |
| Roll11 |  | ○ |
| Roll12 |  | ○ |
| Roll14 | ○ |  |
| 資格1 | ？ | △ |
| 資格2 | ○ | ○ |
| 資格3 | ○ | ○ |
| 資格4 | ○ | ○ |
| 資格5 | ○ | ○ |
| 資格6 | ○ | ○ |
| 資格7 | ○ | ○ |
| 資格8 | ？ | ？ |
| 資格9 |  | ？ |
| 資格11 |  | △ |
| 折り本1 | ○ |  |
| 折り本2 | ○ | △ |
| 折り本3 |  | ○ |
| 折り本4 | ○ | ○ |
| 折り本5 | ○ | ○ |
| 折り本8 | ○ | ○ |
| 折り本9 | ○ | ○ |
| 折り本10 | ○ |  |
| 折り本12 | △ | × |
| 折り本13 | ？ |  |
| 折り本14 | ○ |  |
| 折り本16 | △ |  |
| 折り本17 | ○ | ○ |
| 折り本18 | ○ | ○ |
| 折り本22 | ○ | ○ |
| 折り本23 | ○ | ○ |
| 折り本24 | ○ | ○ |
| 折り本25 | ○ | ○ |
| 折り本26 | ○ | ○ |
| 折り本27 | ○ | ○ |
| 折り本28 | ○ |  |
| 折り本30 | ○ |  |
| 折り本41 | ？ |  |
| 水質1 | △ | ○ |
| 水質2 | ○ |  |
| 水質3 | ？ | ○ |
| 水質4 | ？ | ○ |
| 水質5 | ？ |  |
| 水質6 | ？ |  |
| 水質7 | ○ |  |
| 水質8 | ○ | ○ |
| 水質9 | ○ |  |
| 水質10 | ○ | ○ |
| 水質11 | ○ | ○ |
| 水質12 | ○ | ○ |
| 水質13 | × | × |
| 水質14 | △ | ○ |
| 水質15 | ？ |  |
| 水質17 | ○ |  |
| 水質18 | ○ | △ |
| 共通1 | ○ |  |
| 共通2 |  | ○ |
| 共通4 |  | ○ |

## Codex の元の番号との対応

| Codex | 内容 | この文書 |
| --- | --- | --- |
| 01 | 上書き失敗で既存のPDFが空になる | 折り本1 |
| 02 | ページ数が合わないPDFで強制終了 | 折り本10 |
| 03 | 合成最大需要電力の問題が成立しない | 電験18 |
| 04 | 復帰時に位置とタイムが初期化される | Roll3 |
| 05 | 自己最少手数が巻き戻る | CSF1 |
| 06 | 画像名にファイルサイズが入る | 折り本40 |
| 07 | 見本の矢印が更新されない | 折り本3 |
| 08 | プロセス終了後に入力値が消える | 水質17 |
| 09 | 小数のカンマを桁区切りと解釈する | 水質2 |
| 10 | 保存失敗後の再提出で表示と記録が食い違う | 電験9 |
| 11 | 公式一覧に単位換算がない | 電験1 |
| 12 | 選択のたびに同期保存する | CSF10 |
| 13 | 設定の読み込み失敗で未解放のままになる | Roll9 |
| 14 | 画像一覧の行を使い回さない | 折り本41 |
| 15 | 履歴を全件読み込む | 資格11 |
| 16 | 回転で履歴と五択の位置が戻る | 資格4 |
| 17 | 選択肢の順序変更で正誤がずれる | 対応しないと判断 |
| 18 | プレビュー版から戻したときの集計 | 資格12 |
| 19 | 濃度が近い希釈の丸め | 水質18 |
| 20 | 追加の push で CI が動かない | 共通12 |
