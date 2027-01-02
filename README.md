# Neon Timer ⏱️

ネオンの光と動きで「あと何分」を測る、近未来デザインの単発タイマー。
時間リストから選んでタイマー画面へ。光るリングが減っていき、時間になるとアラームでお知らせする。

デザインは NEON / SYNTH / STORM / VOID / 8BIT の 5 種類。

### リング演出の選択

時間一覧の「現在のリング演出」で **流れる光 / オーロラ / 両方** を切り替えます。小さなリングはタイマーと同じ描画処理を使い、切り替えた演出の違いをその場で確認できます。タイマー画面にも現在値を表示し、開始前・開始後・一時停止中も同じ演出を使います。テーマの配色やタイマーの残り時間には影響しません。

Android のアニメーション無効設定・バッテリーセーバー有効時は静止表示になります。演出が静止してもタイマー計時、終了通知とアラームは従来通りです。

AndroidのUI回帰は隔離エミュレーターで行い、PRのActionsで実画面PNGを `neon-ring-ui-screenshots` に保存します。公開リポジトリではPRのdebug試験APK、mainのソース検証だけを行い、正式署名・公開リリースの更新は行いません。既存の公開APKは変更せず、正式更新は本人限定の非公開配布経路で行います。CIのversionCode計算は1000 + ワークフロー実行番号（新規実行で増加・同じ実行の再試行で同値）。正式更新は既存と同じ署名・アプリID・非デバッグ設定・1000を超える単調増加versionCodeが必要です。配布側から利用できる署名・versionCode検証スクリプトも含みます。

#### Android 実画面

PRの隔離 Android エミュレーターで取得した画面。動きを無効化して撮影した静止表示の比較です。

<table>
<tr><th>流れる光</th><th>オーロラ</th><th>両方</th></tr>
<tr><td><img src="docs/screenshots/neon-picker-beam.png" width="180" alt="流れる光"></td><td><img src="docs/screenshots/neon-picker-aurora.png" width="180" alt="オーロラ"></td><td><img src="docs/screenshots/neon-picker-both.png" width="180" alt="両方"></td></tr>
</table>
<table>
<tr><th>タイマー開始前（両方）</th><th>タイマー開始後（両方）</th></tr>
<tr><td><img src="docs/screenshots/neon-timer-idle.png" width="180" alt="開始前"></td><td><img src="docs/screenshots/neon-timer-running.png" width="180" alt="開始後"></td></tr>
</table>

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
- Android アプリはCIで単体試験・debug APKビルド・隔離エミュレーターで上記UI試験を実行済み。物理端末上での更新・見え方・動作の確認は未実施。
