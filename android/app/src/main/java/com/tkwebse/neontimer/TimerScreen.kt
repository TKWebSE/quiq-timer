package com.tkwebse.neontimer

import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/** 残り時間を m:ss(1 時間以上は h:mm:ss)で表す。 */
private fun clock(ms: Long): String {
    val s = ((ms + 999) / 1000).coerceAtLeast(0)
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

/** assets/fonts に置いたフォントがあれば使い、なければ等幅フォントにする。 */
@Composable
private fun rememberFont(file: String): FontFamily {
    val ctx = LocalContext.current
    return remember(file) {
        try {
            FontFamily(Typeface.createFromAsset(ctx.assets, "fonts/$file"))
        } catch (e: Exception) {
            FontFamily.Monospace
        }
    }
}

/** タイマーの画面全体。ページ版と同じく、上に HUD、まんなかにリング、下に「− START +」と RESET。 */
@Composable
fun TimerScreen(data: TimerData, now: Long, update: (TimerData) -> Unit, onList: () -> Unit) {
    val ctx = LocalContext.current
    val full = data.totalMin * 60_000L
    val running = data.endAt > now
    val done = data.endAt in 1..now
    val paused = !running && !done && data.pausedLeft > 0
    val left = when {
        running -> data.endAt - now
        done -> 0L
        paused -> data.pausedLeft
        else -> full
    }
    val frac = if (done) 1f else (left.toFloat() / full).coerceIn(0f, 1f)
    val skinIndex = data.skin.mod(SKINS.size)
    val skin = SKINS[skinIndex]
    val digits = rememberFont(if (skin.bit) "PressStart2P-Regular.ttf" else "Orbitron-Bold.ttf")

    // スタート / 一時停止 / 再開 / もう一度
    val onGo = {
        val t = System.currentTimeMillis()
        val d = data
        Notifier.cancel(ctx)
        if (d.endAt > t) {
            Alarm.cancel(ctx)
            update(d.copy(endAt = 0L, pausedLeft = d.endAt - t))
        } else {
            val e = t + if (d.endAt == 0L && d.pausedLeft > 0) d.pausedLeft else d.totalMin * 60_000L
            Alarm.schedule(ctx, e)
            update(d.copy(endAt = e, pausedLeft = 0L))
        }
    }
    val onReset = {
        Alarm.cancel(ctx)
        Notifier.cancel(ctx)
        update(data.copy(endAt = 0L, pausedLeft = 0L))
    }
    // 1 分ずつ増減(動いている間は変えられない)
    val onAdd: (Int) -> Unit = { by ->
        if (data.endAt <= System.currentTimeMillis()) {
            Notifier.cancel(ctx)
            update(data.copy(totalMin = (data.totalMin + by).coerceIn(1, 600), endAt = 0L, pausedLeft = 0L))
        }
    }
    val onSkin = { update(data.copy(skin = (data.skin + 1).mod(SKINS.size))) }

    val led = when {
        running -> "RUN"
        done -> "ALERT"
        paused -> "HOLD"
        else -> "STBY"
    }
    val goLabel = when {
        running -> "❚❚ PAUSE"
        done -> "↻ AGAIN"
        paused -> "▶ RESUME"
        else -> "▶ START"
    }

    Box(Modifier.neonBackground(skin), contentAlignment = Alignment.Center) {
        Column(
            Modifier.neonPanel(skin).padding(horizontal = 22.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Hud(skin, led, skinIndex, onSkin, onList)
            Dial(skin, frac, done, clock(left), digits)
            Controls(
                skin = skin,
                goLabel = goLabel,
                canMinus = !running && data.totalMin > 1,
                canPlus = !running && data.totalMin < 600,
                onMinus = { onAdd(-1) },
                onGo = onGo,
                onPlus = { onAdd(1) },
                onReset = onReset,
            )
        }
    }
}

/** 上の帯。「‹」で時間のリストへ戻る。ひし形を押すとデザインが切り替わる。 */
@Composable
private fun Hud(skin: Skin, led: String, index: Int, onSkin: () -> Unit, onList: () -> Unit) {
    val small = TextStyle(color = skin.soft, fontSize = 11.sp, letterSpacing = 3.sp, fontFamily = FontFamily.Monospace)
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        BasicText("‹ ${skin.name}", Modifier.clickable(onClick = onList).padding(vertical = 10.dp, horizontal = 4.dp), style = small.copy(color = skin.a1))
        Row(Modifier.clickable(onClick = onSkin).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            SKINS.indices.forEach { i ->
                Box(
                    Modifier
                        .size(7.dp)
                        .graphicsLayer { rotationZ = if (skin.bit) 0f else 45f }
                        .background(if (i == index) skin.a2 else skin.track),
                )
            }
        }
        BasicText("● $led", style = small.copy(color = skin.a1, shadow = Shadow(skin.a1, Offset.Zero, 12f)))
    }
}

/** リング: 時間が減るとグラデーションの弧が欠けていく。光のにじみ、目盛り、ゆっくり回る点線つき。 */
@Composable
private fun Dial(skin: Skin, frac: Float, done: Boolean, time: String, font: FontFamily) {
    val inf = rememberInfiniteTransition(label = "dial")
    val spin by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(12_000, easing = LinearEasing)), label = "spin")
    val blink by inf.animateFloat(1f, 0.25f, infiniteRepeatable(tween(400), RepeatMode.Reverse), label = "blink")
    val shown by animateFloatAsState(frac, tween(250), label = "frac")

    Box(Modifier.size(270.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val c = center
            if (skin.bit) {
                // 8BIT: 28 個の四角いブロックが、時間とともにひとつずつ消える
                val n = 28
                val q = 14.dp.toPx()
                val r = size.minDimension / 2 - q
                val lit = ceil(shown * n - 1e-4f).toInt()
                for (i in 0 until n) {
                    val a = Math.toRadians(i * 360.0 / n - 90.0)
                    val col = if (i < lit) (if (done) skin.alert else lerp(skin.a1, skin.a2, i / (n - 1f))) else skin.track
                    drawRect(col, Offset(c.x + r * cos(a).toFloat() - q / 2, c.y + r * sin(a).toFloat() - q / 2), Size(q, q))
                }
                // カクカク回る内側の点線
                rotate((spin / 30f).toInt() * 30f, c) {
                    drawCircle(
                        skin.a3.copy(alpha = 0.7f), r - q * 1.6f, c,
                        style = Stroke(3.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 8.dp.toPx()))),
                    )
                }
                return@Canvas
            }
            val outer = size.minDimension / 2
            val stroke = 12.dp.toPx()
            // 目盛り(60 本、5 本ごとに長く)
            for (i in 0 until 60) {
                val a = Math.toRadians(i * 6.0 - 90.0)
                val r1 = outer - 2.dp.toPx()
                val r0 = r1 - (if (i % 5 == 0) 9.dp else 4.dp).toPx()
                drawLine(
                    skin.soft.copy(alpha = 0.55f),
                    Offset(c.x + r0 * cos(a).toFloat(), c.y + r0 * sin(a).toFloat()),
                    Offset(c.x + r1 * cos(a).toFloat(), c.y + r1 * sin(a).toFloat()),
                    1.5.dp.toPx(),
                )
            }
            val r = outer - 24.dp.toPx()
            drawCircle(skin.track, r, c, style = Stroke(stroke))
            val brush: Brush = if (done) SolidColor(skin.alert) else Brush.linearGradient(listOf(skin.a1, skin.a2, skin.a3))
            if (shown > 0.001f) {
                // 太く薄い弧を重ねて、ネオンの光のにじみにする
                listOf(stroke * 3f to 0.10f, stroke * 2f to 0.22f, stroke to 1f).forEach { (w, al) ->
                    drawArc(
                        brush = brush,
                        startAngle = -90f,
                        sweepAngle = 360f * shown,
                        useCenter = false,
                        topLeft = Offset(c.x - r, c.y - r),
                        size = Size(r * 2, r * 2),
                        alpha = if (done) al * blink else al,
                        style = Stroke(w, cap = StrokeCap.Round),
                    )
                }
            }
            // ゆっくり回る内側の点線
            rotate(spin, c) {
                drawCircle(
                    skin.a2.copy(alpha = 0.6f), r - stroke - 10.dp.toPx(), c,
                    style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14.dp.toPx(), 6.dp.toPx()))),
                )
            }
        }
        BasicText(
            time,
            Modifier.alpha(if (done) blink else 1f),
            style = TextStyle(
                color = if (done) skin.alert else skin.ink,
                fontSize = when {
                    skin.bit -> if (time.length > 5) 20.sp else 28.sp
                    else -> if (time.length > 5) 32.sp else 44.sp
                },
                fontFamily = font,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                shadow = if (skin.bit) Shadow(Color.Black, Offset(6f, 6f), 0f) else Shadow(skin.a1.copy(alpha = 0.8f), Offset.Zero, 30f),
            ),
        )
    }
}

/** 下のボタン。ページ版と同じく「− START +」の 1 列と、横長の RESET。 */
@Composable
private fun Controls(
    skin: Skin,
    goLabel: String,
    canMinus: Boolean,
    canPlus: Boolean,
    onMinus: () -> Unit,
    onGo: () -> Unit,
    onPlus: () -> Unit,
    onReset: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NeonKey(skin, Modifier.width(64.dp), enabled = canMinus, onClick = onMinus) { Label("−", skin.a1, 26.sp) }
            NeonKey(
                skin, Modifier.weight(1f),
                fill = if (skin.bit) null else Brush.horizontalGradient(listOf(skin.a1, skin.a2, skin.a3)),
                onClick = onGo,
            ) { Label(goLabel, if (skin.bit) Color.White else skin.goInk, 16.sp, 3.sp) }
            NeonKey(skin, Modifier.width(64.dp), enabled = canPlus, onClick = onPlus) { Label("+", skin.a1, 26.sp) }
        }
        NeonKey(skin, Modifier.fillMaxWidth(), height = 50.dp, onClick = onReset) { Label("RESET", skin.a3, 13.sp, 4.sp) }
    }
}

/** 角を切ったネオンボタン。押すと沈んで弾み、明るく光り、軽く震える。 */
@Composable
private fun NeonKey(
    skin: Skin,
    modifier: Modifier,
    height: Dp = 60.dp,
    enabled: Boolean = true,
    fill: Brush? = null,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.92f else 1f, spring(dampingRatio = 0.4f, stiffness = 700f), label = "press")
    val view = LocalView.current
    val shape = if (skin.bit) RectangleShape else CutCornerShape(10.dp)
    Box(
        modifier
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.35f
                if (skin.bit && pressed) {
                    translationX = 3.dp.toPx()
                    translationY = 3.dp.toPx()
                }
            }
            .clip(shape)
            .background(fill ?: SolidColor(skin.key))
            .border(if (skin.bit) 3.dp else 1.dp, if (skin.bit) Color.White else skin.a1.copy(alpha = 0.35f), shape)
            .drawWithContent {
                drawContent()
                if (pressed) drawRect(Color.White.copy(alpha = 0.2f))
            }
            .clickable(interactionSource = src, indication = null, enabled = enabled) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** ボタンの文字(うっすら光る)。 */
@Composable
private fun Label(text: String, color: Color, size: TextUnit, spacing: TextUnit = 0.sp) {
    BasicText(
        text,
        style = TextStyle(
            color = color,
            fontSize = size,
            fontWeight = FontWeight.Bold,
            letterSpacing = spacing,
            fontFamily = FontFamily.Monospace,
            shadow = Shadow(color.copy(alpha = 0.6f), Offset.Zero, 14f),
        ),
    )
}
