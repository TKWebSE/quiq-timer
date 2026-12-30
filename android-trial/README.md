# Neon Timer • Android 試用版

既存の Kotlin / Jetpack Compose 版を、端末内で本体と区別して試すためのビルドです。アプリ一覧の名前は **Neon Timer 試用版** です。Android 8.0 以上が対象です。

## 最初の操作

1. 試用 APK の SHA-256 を受取記録と照合し、Android 標準インストーラで開きます。提供元の許可が必要な場合は必要なアプリだけ一時的に許可し、導入後に戻してください。
2. 通知の許可は任意です。タイマー終了時はアラーム音や振動が発生します。通知を拒否しても無音になる保証はありません。
3. 一覧で「3 MIN」を押すと3分の計測が始まります。PAUSE で止め、RESUME で再開します。RESET で3分に戻し、端末の戻る操作で一覧に戻れます。

## Android 15 の実画面

| 時間を選択 | 計測中 | 一時停止 |
|---|---|---|
| ![時間一覧](home.webp) | ![計測中のリング](running.webp) | ![再開ボタン](paused.webp) |

| 再開後 | リセット後 |
|---|---|
| ![再開後](resumed.webp) | ![3分に戻った状態](reset.webp) |

エミュレーターでは通知を拒否し、音声出力を無効にして試験しました。実機での音・振動、消灯中の発火精度、通知からの操作、メーカー固有の省電力制限は未検証です。

## 隔離と検証

- 試用 ID は `com.tkwebse.neontimer.trial`、バージョンは `1.0-trial`（1）。既存 ID `com.tkwebse.neontimer` の更新には使えません。アプリデータは別領域でバックアップ無効。ネットワーク権限なし。アラーム、通知、振動などの権限は既存のタイマー機能に従います。
- 毎回別の使い捨て鍵で署名します。試用版同士でも署名の違う APK は上書きできません。既存アプリや記録を削除する操作は行いません。
- [ビルド](build.sh) はコミット済みの Android ソースと Gradle 設定を一時フォルダへ取り出し、リリース署名設定を取り除いて試用版を作ります。秘密の登録やリリース鍵の読み込みは不要です。署名証明書をそのビルドで生成した鍵の証明書と照合します。
- JDK 17、Android SDK 34、Build Tools 34.0.0 / 35.0.0、Python 3、OpenSSL、Git を用意し、ANDROID_HOME を指定してリポジトリ直下で `bash android-trial/build.sh` を実行します。出力は `NeonTimer-1.0-trial.apk`。ソースが同じでも署名と APK ハッシュは毎回変わります。
- [試用 CI](../.github/workflows/android-trial.yml) は対象 PR で単体テスト、debug ビルド、署名・ID・版検査、DeployDock #28 の [固定契約](https://github.com/TKWebSE/DeployDock/tree/80aa01557404ed36aa1b9f9cdba100a32f72efd3)、[操作テスト](smoke.py) を実行します。契約の正式証明書欄は合成ゼロ列で、正式鍵の照合や配布承認を意味しません。通常の CI が保存する成果物は画面のみです。
- 既存の [Android ビルド](../.github/workflows/build-apk.yml) と `apk-latest` は変更しません。正式配布には本人承認済みの固定鍵、実際の既存署名との一致、versionCode 上昇、データを維持した更新試験、本人限定認証と承認台帳の検証が別途必要です。
