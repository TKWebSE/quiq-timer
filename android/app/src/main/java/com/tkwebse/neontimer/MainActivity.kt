package com.tkwebse.neontimer

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {
    // 通知から開かれた回数。増えるたびにタイマー画面を出す
    private var openTimerKey by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Notifier.ensureChannel(this)
        Running.ensureChannel(this)
        if (intent?.getBooleanExtra(Running.EXTRA_OPEN_TIMER, false) == true) openTimerKey++
        setContent {
            AskNotificationPermission()
            App(openTimerKey)
        }
    }

    override fun onStart() {
        super.onStart()
        Foreground.visible = true
    }

    override fun onStop() {
        Foreground.visible = false
        super.onStop()
    }

    // アプリが開いたまま(裏に回っていた)ときに、通知をタップされた
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(Running.EXTRA_OPEN_TIMER, false)) openTimerKey++
    }
}

/** Android 13 以降は、最初に一度だけ通知の許可をたずねる(時間切れの音と振動のため)。 */
@Composable
private fun AskNotificationPermission() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }
}
