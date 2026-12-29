# Neon Timer (Android)

ページ版のネオンタイマーを、そのままの動きで Android アプリにしたもの。

## できること

- **時間を選ぶリスト**: 「1分ごと」「5分ごと」「30分ごと」のタブ。タブを押すか左右にスワイプで切り替え。行を押すとタイマー画面へ
  - 1分ごと: 1〜60分 / 5分ごと: 5〜120分 / 30分ごと: 30分〜10時間
- **タイマー画面**: ページ版と同じ並び(上に HUD、まんなかにリング、下に「− START +」と RESET)
  - グラデーションのリングが減っていく、光のにじみ、目盛り、ゆっくり回る点線
  - 時間切れでリングと数字が点滅
  - Liquid Glass のボタン: 透けた暗いガラスに、上辺の光る縁と反射、下の影で厚み。押すと沈んで(影が縮み、反射が弱まる)弾み、軽く震える。まわりはうっすらネオン色に光り、ときどきジジッと瞬く
  - −/+ で 1 分ずつ調整(1分〜10時間)。目盛りがダイヤルのように回り、「ポン」と鳴る
  - スタート時: リングのチャージ、光の輪と火花、数字の弾み、揺れ、起動音、短い振動
  - 0 になったとき: 警告色の光の輪と点滅、止めるまでアラーム音と振動(最長 1 分)。リングに触れると止まる
  - 「‹」か端末の戻るでリストへ
- **デザイン 5 種**: NEON / SYNTH / STORM / VOID / 8BIT(ひし形を押すと切り替え)
- **時間切れのお知らせ**: アプリを閉じていても、画面が消えていても、その時刻にアラーム音と振動(止めるまで、最長 1 分)。「時間です」の通知の「止める」でも止まる。同じ終了は 1 回だけ鳴る
- 状態は端末内に保存。閉じても続きから

## ビルド

1. Android Studio(Koala 以降)で、このフォルダを開く
2. Gradle の同期が終わったら、ROG Phone を USB でつないで ▶ Run

コマンドなら `./gradlew assembleDebug` で `app/build/outputs/apk/debug/app-debug.apk` ができる。

- compileSdk / targetSdk 34、minSdk 26(Android 8.0 以降)
- Kotlin 2.0.20 / Jetpack Compose(BOM 2024.09.00)/ AGP 8.5.2 / Gradle 8.7

## フォント(任意)

ページ版と同じ書体にしたいときは、Google Fonts から次の ttf を入れる。無ければ等幅フォントで表示される。

```
app/src/main/assets/fonts/Orbitron-Bold.ttf        ← NEON / SYNTH / STORM / VOID の数字
app/src/main/assets/fonts/PressStart2P-Regular.ttf ← 8BIT の数字
```

## 権限

- 通知(Android 13 以降は初回に確認): 時間切れの音と振動
- 正確なアラーム(`USE_EXACT_ALARM`): 閉じていてもぴったりの時刻に鳴らす(目覚ましと同じ予約なので、動いている間はステータスバーに目覚ましの印が出る)
- 前面サービス(`FOREGROUND_SERVICE_MEDIA_PLAYBACK`)とスリープ防止(`WAKE_LOCK`): 画面が消えていても、鳴り終わるまで音を出し続ける
- 通知を許可しなくても音と振動は鳴る(「時間です」の通知が出ないだけ)。音はアラームの音量で鳴る

## ファイル

| ファイル | 中身 |
| --- | --- |
| `App.kt` | 画面の切り替え(リスト ⇄ タイマー)と状態 |
| `PickerScreen.kt` | 時間を選ぶリストとタブ |
| `TimerScreen.kt` | リング、ボタン、HUD |
| `Neon.kt` | 背景の横線模様とガラスのパネル |
| `Glass.kt` | Liquid Glass の部品(ガラスの描き方と数値、ガラスの上の文字を読みやすくする色の調整)。`app/src/test` に単体テスト |
| `Skins.kt` | 5 種類のデザインの色 |
| `Alarm.kt` | アラームの予約と時間切れの通知 |
| `AlarmService.kt` | 時間切れのアラームを鳴らす前面サービス(鳴らすのはここだけ) |
| `RingGate.kt` | 鳴らしてよいかの判断(同じ終了を二重に鳴らさない)。`app/src/test` に単体テスト |
| `Sound.kt` | 効果音(ポン・起動音)、振動、時間切れのアラーム |
| `TimerStore.kt` | 状態の保存 |

## リリース版と署名鍵

GitHub の Build APK は、非公開シークレット `NEON_KEYSTORE_BASE64`・`NEON_KEYSTORE_PASSWORD`・`NEON_KEY_ALIAS`・`NEON_KEY_PASSWORD` があれば、その固定の鍵で署名したリリース版を作り、main では Releases の apk-latest に置きます。鍵が同じなので、新しい版をそのまま上書きインストールできます。versionCode は CI の実行番号です。

シークレットが無いあいだは従来どおりデバッグ版(ビルドごとに鍵が変わり上書きできない)を作り、リリース版の組み立てだけを使い捨ての鍵で確かめます。

鍵の登録は一度だけ、`gh auth login` 済みのパソコンで `android/scripts/setup-release-key.sh` を実行します。鍵とパスワードの控えは `~/neon-timer-release-key/` に残り、画面には出ません。登録後に初めてリリース版を入れるときは、いまのデバッグ版を一度アンインストールしてください(鍵が違うため)。
