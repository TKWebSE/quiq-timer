package com.tkwebse.neontimer

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
 */
@Composable
fun App() {
    val ctx = LocalContext.current
    var data by remember { mutableStateOf(TimerStore.load(ctx)) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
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
    var onTimer by rememberSaveable { mutableStateOf(data.endAt > 0 || data.pausedLeft > 0) }

    BackHandler(enabled = onTimer) { onTimer = false }

    if (onTimer) {
        TimerScreen(data, now, update, onList = { onTimer = false })
    } else {
        PickerScreen(data, onSkin = { update(data.copy(skin = (data.skin + 1).mod(SKINS.size))) }) { min ->
            // 新しい時間を選んだら、前のタイマーは止めてから切り替える
            Alarm.cancel(ctx)
            Notifier.cancel(ctx)
            update(data.copy(totalMin = min, endAt = 0L, pausedLeft = 0L))
            onTimer = true
        }
    }
}
