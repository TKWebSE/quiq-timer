# Neon Timer ⏱️

ネオンの光と動きで「あと何分」を測る、近未来デザインの単発タイマー。
時間リストから選んでタイマー画面へ。光るリングが減っていき、時間になるとアラームでお知らせする。

デザインは NEON / SYNTH / STORM / VOID / 8BIT の 5 種類。

## 中身

| フォルダ | 中身 |
| --- | --- |
| [`android/`](android/) | Android アプリ(Kotlin + Jetpack Compose)。Android Studio で開いてビルドする |
| [`prototype/index.html`](prototype/index.html) | アプリの動きを確かめる試作(ブラウザで開く)。見た目は Android 版にそろえてある(Liquid Glass の部品、大きなリング、流れる光・オーロラ、デザインの色) |
| [`prototype/timer-page.html`](prototype/timer-page.html) | 最初に作った 1 画面のタイマー(デザイン 5 種の元) |
| [`widgets/`](widgets/) | Claude アプリのホーム画面ウィジェット。Neon Timer 3 種(Neon Timer / 30 分 / プリセット付き、音は鳴らない)と、天気・次の予定・円の為替・筋トレカウンターの写し |
| [`docs/requirements.md`](docs/requirements.md) | 要件定義 |
| [`docs/screen-flow.md`](docs/screen-flow.md) | 画面遷移 |

## 試作を動かす

`prototype/index.html` をブラウザで開く。スマホなら Chrome の「ホーム画面に追加」でアイコンから開ける
(ページを閉じている間はアラームが鳴らない)。

## Android アプリをビルドする

[`android/README.md`](android/README.md) を参照。Android Studio(Koala 以降)で `android/` を開いて ▶ Run。

## 状態

- 試作: 要件の機能と演出がひととおり動く。Android 版と同じ Liquid Glass の見た目(ガラスの数値・文字の読みやすさの計算も同じ)。ガラスはぼかしを使わず塗りの重ね方で作り、見ていない画面は描かないので、前の試作より動きの負荷は軽い
- Android アプリ: 試作の演出(起動・時間切れのエフェクト、リングに触れて止める、±のダイヤルと効果音)と、Liquid Glass の部品・リングの光り方(流れる光・オーロラ)まで入れた([要件定義の「Android 版に残っていること」](docs/requirements.md#android-版に残っていること))
- Android アプリは、この環境ではビルドと実機確認ができていない

## ブラウザ試作：刻み一覧の切替操作

PCでは時間カードを左右にドラッグして1分・5分・30分のページを変更できます。離した位置を移動速度から投影し近いページ（最近傍）に寄せ、残距離を `exp(-t/72ms)` で減衰。最後はページ位置に正確に停止します。横ドラッグでは時間を選択しません。通常クリックは従来通り時間を選びます。

タッチ・タッチパッドの標準スクロールとスナップを上書きしません。OSのモーション軽減時はすぐ目的ページへ移動。タイマー計算・アラーム・保存・Android版の標準Pagerは変更していません。

![横ドラッグ後の刻み一覧](docs/mouse-page-picker.jpg)
![一覧から選んだタイマーの実画面](docs/timer-after-picker.jpg)

`python prototype/test_page_motion.py`（Python Playwright + Chromium）でページ切替・誤選択防止・モーション軽減を再現します。外部フォント未取得時の実スクリーンショットです。Android実機は未検証。
