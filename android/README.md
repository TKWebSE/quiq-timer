# Neon Timer (Android)

ページ版のネオンタイマーを、そのままの動きで Android アプリにしたもの。

## できること

- **時間を選ぶリスト**: 「1分ごと」「5分ごと」「30分ごと」のタブ。タブを押すか左右にスワイプで切り替え。行を押すとタイマー画面へ
  - 1分ごと: 1〜60分 / 5分ごと: 5〜120分 / 30分ごと: 30分〜10時間
- **タイマー画面**: ページ版と同じ並び(上に HUD、まんなかにリング、下に「− START +」と RESET)
  - グラデーションのリングが減っていく、光のにじみ、目盛り、ゆっくり回る点線
  - 時間切れでリングと数字が点滅
  - ボタンは押すと沈んで弾み、光って、軽く震える
  - −/+ で 1 分ずつ調整(1分〜10時間)
  - 「‹」か端末の戻るでリストへ
- **デザイン 5 種**: NEON / SYNTH / STORM / VOID / 8BIT(ひし形を押すと切り替え)
- **時間切れのお知らせ**: アプリを閉じていても、その時刻にアラーム音と振動つきの通知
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
- 正確なアラーム(`USE_EXACT_ALARM`): 閉じていてもぴったりの時刻に鳴らす

## ファイル

| ファイル | 中身 |
| --- | --- |
| `App.kt` | 画面の切り替え(リスト ⇄ タイマー)と状態 |
| `PickerScreen.kt` | 時間を選ぶリストとタブ |
| `TimerScreen.kt` | リング、ボタン、HUD |
| `Neon.kt` | 背景の横線模様とネオンのパネル |
| `Skins.kt` | 5 種類のデザインの色 |
| `Alarm.kt` | アラームの予約と時間切れの通知 |
| `TimerStore.kt` | 状態の保存 |
