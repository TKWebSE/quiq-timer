# Neon Timer ⏱️

ネオンの光と動きで「あと何分」を測る、近未来デザインの単発タイマー。
時間リストから選んでタイマー画面へ。光るリングが減っていき、時間になるとアラームでお知らせする。

デザインは NEON / SYNTH / STORM / VOID / 8BIT の 5 種類。

## 中身

| フォルダ | 中身 |
| --- | --- |
| [`android/`](android/) | Android アプリ(Kotlin + Jetpack Compose)。Android Studio で開いてビルドする |
| [`prototype/index.html`](prototype/index.html) | アプリの動きを確かめる試作(ブラウザで開く)。起動エフェクトなど最新の動きはここが基準 |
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

- 試作: 要件の機能と演出がひととおり動く
- Android アプリ: 試作の演出(起動・時間切れのエフェクト、リングに触れて止める、±のダイヤルと効果音、ネオン管ボタン)まで入れた([要件定義の「Android 版に残っていること」](docs/requirements.md#android-版に残っていること))
- Android アプリは、この環境ではビルドと実機確認ができていない
