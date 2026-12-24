# Google Play 提出メモ

掲載名は「エネルギー管理士 問題演習」、アプリ ID は `jp.androidindielab.energymanager`。

Play Console にアプリを登録する前に、開発者がこのアプリ ID を最終確認する。

- 「エネルギー管理士 問題演習 <version>」（タグ `energy-manager-v<version>`）の `energy-manager-<version>-play.aab` を提出する。同じ Release の `energy-manager-<version>-play.apk` で端末確認を行う。[リリース手順](../../../README.md#リリース)
- 開発者が確認済みの五択14問と空欄問題7問（大問単位）を収録する。[問題確認一覧](question-review.md)
- 科目一覧のプライバシーポリシーと Play Console に登録する URL は共通。[公開プライバシーポリシー](https://kmr-gks.github.io/android-indie-lab/energy-manager/privacy/)
- [掲載文](store-listing.md)、[アイコン](graphics/icon-512.png)、[フィーチャー グラフィック](graphics/feature-graphic.png)、[スクリーンショット](graphics/screenshots/)を登録する。スクリーンショットは確認済み問題を収録するビルドをシステム言語 `ja-JP` に設定した端末で撮影した1080×1920 pxのアルファなし24ビット PNG。
- 各ストア画像の要件、申告の根拠と提出前の確認項目は[共通の提出ガイド](../../../docs/qualification-learning/google-play-submission.md)を参照する。アイコンとフィーチャー グラフィックはルートから `swift tools/qualification-play/generate_graphics.swift` で両アプリ分を再生成できる。
