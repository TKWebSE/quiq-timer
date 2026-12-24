# 画面遷移

```mermaid
flowchart LR
  open([アプリを開く])
  list[時間リスト<br/>1・5・30分ごとのタブ]
  timer[タイマー画面<br/>リングと − START + / RESET]
  note[時間切れの通知<br/>アラーム音と振動]

  open -- 止まっているとき --> list
  open -- 動作中・一時停止中 --> timer
  list -- 行を押す(すぐスタート) --> timer
  timer -- ‹ か戻る --> list
  timer -- 時間になる --> note
  note -- 通知を押す --> timer
```

- どちらの画面でも、ひし形(◆)を押すとデザインが切り替わる
- タイマー画面のボタン表示: START → PAUSE → RESUME、時間切れの後は AGAIN
- 時間切れで鳴っている間は、リングに触れると止まる
