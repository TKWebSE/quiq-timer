package com.tkwebse.neontimer

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay

/**
 * アプリ全体。
 * 1. 時間を選ぶリスト(1 分ごと / 5 分ごと / 30 分ごと のタブ)
 * 2. 選んだらタイマー画面へ。戻るボタンか「‹」でリストに戻る
 * タイマーが動いている・一時停止中のときは、開いたらすぐタイマー画面を出す。
 * 画面を開いている間に 0 になったら、止めるまで(最長 1 分)アラームを鳴らす。
 */
@Composable
fun App(openTimerKey: Int = 0) {
    val ctx = LocalContext.current
    var data by remember { mutableStateOf(TimerStore.load(ctx)) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var ringing by remember { mutableStateOf(false) }
    var alarmKey by remember { mutableIntStateOf(0) }
    // 画面を開いている間は、0.1 秒ごとに時刻を進めて表示を更新する
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(100)
        }
    }
    val update: (TimerData) -> Unit = { d ->
        data = d
        TimerStore.save(ctx, d)
    }
    // 一覧から選んですぐスタートしたとき、タイマー画面で起動エフェクトを 1 回だけ見せる
    var bootOnOpen by remember { mutableStateOf(false) }
    var onTimer by rememberSaveable { mutableStateOf(data.endAt > 0 || data.pausedLeft > 0) }

    // 通知欄の表示を、今の状態に合わせる(動作中・一時停止中だけ出す)
    LaunchedEffect(data.endAt, data.pausedLeft, data.totalMin) { Running.sync(ctx, data) }
    // 通知のボタンで一時停止・停止されたら、開いている画面にもすぐ反映する
    val listener = remember {
        android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            val d = TimerStore.load(ctx)
            if (d != data) data = d
        }
    }
    DisposableEffect(Unit) {
        val p = TimerStore.prefs(ctx)
        p.registerOnSharedPreferenceChangeListener(listener)
        onDispose { p.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    // 通知をタップして開いたときは、タイマー画面を出す
    LaunchedEffect(openTimerKey) { if (openTimerKey > 0) onTimer = true }

    val stopRing: () -> Unit = {
        Ringer.stop()
        Notifier.cancel(ctx)
        ringing = false
    }
    // 0 になった瞬間だけ鳴らす(開き直したときに、終わったタイマーをもう一度鳴らさない)
    val done = data.endAt in 1..now
    LaunchedEffect(done, data.endAt) {
        // 画面に出ているときだけアプリが鳴らす。裏にいるときは通知が鳴らす(二重に鳴らさない)
        if (done && Foreground.visible && System.currentTimeMillis() - data.endAt < 5_000) {
            Notifier.cancel(ctx)
            Ringer.start(ctx)
            ringing = true
            alarmKey++
            onTimer = true
            delay(60_000)
            if (ringing) stopRing()
        }
    }
    DisposableEffect(Unit) { onDispose { Ringer.stop() } }

    BackHandler(enabled = onTimer) { onTimer = false }

    if (onTimer) {
        TimerScreen(
            data, now, update, onList = { onTimer = false }, ringing = ringing, stopRing = stopRing, alarmKey = alarmKey,
            bootOnOpen = bootOnOpen, onBootShown = { bootOnOpen = false },
        )
    } else {
        PickerScreen(data, onSkin = { update(data.copy(skin = (data.skin + 1).mod(SKINS.size))) }) { min ->
            // 新しい時間を選んだら、前のタイマーは止めて、その時間ですぐスタートする
            stopRing()
            val e = System.currentTimeMillis() + min * 60_000L
            Alarm.schedule(ctx, e)
            update(data.copy(totalMin = min, endAt = e, pausedLeft = 0L))
            bootOnOpen = true
            onTimer = true
        }
    }
}
