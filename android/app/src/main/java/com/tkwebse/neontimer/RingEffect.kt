package com.tkwebse.neontimer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/** Presentation only; changing a mode never changes timer/alarms or persistence. */
internal data class RingLayers(val beam: Boolean, val aurora: Boolean)
internal fun ringLayers(fx: RingFx, done: Boolean): RingLayers =
    RingLayers(!done && fx.beam, !done && fx.aurora)

/** Respect both Android's reduced motion setting and battery saver, live while visible. */
@Composable
internal fun rememberReducedRingMotion(): Boolean {
    val ctx = LocalContext.current
    val reduced = remember(ctx) { mutableStateOf(Beam.reduceMotion(ctx)) }
    DisposableEffect(ctx) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { reduced.value = Beam.reduceMotion(ctx) }
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) { reduced.value = Beam.reduceMotion(ctx) }
        }
        ctx.contentResolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer,
        )
        ContextCompat.registerReceiver(
            ctx, receiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        reduced.value = Beam.reduceMotion(ctx)
        onDispose {
            ctx.contentResolver.unregisterContentObserver(observer)
            ctx.unregisterReceiver(receiver)
        }
    }
    return reduced.value
}

/** No infinite transition in static mode. Only active FX create moving values. */
internal data class RingMotion(val phase: State<Float>?, val turn: State<Float>?, val breath: State<Float>?) {
    val beamPhase: Float? get() = phase?.value
    val auroraTurn: Float get() = turn?.value ?: 0f
    val auroraBreath: Float get() = breath?.value ?: 0.8f
}

@Composable
internal fun ringMotion(layers: RingLayers, reduced: Boolean): RingMotion {
    if (reduced || (!layers.beam && !layers.aurora)) return RingMotion(null, null, null)
    val transition = rememberInfiniteTransition(label = "ringFX")
    val phase = if (layers.beam) transition.animateFloat(
        0f, 1f, infiniteRepeatable(tween(Beam.LAP_MS, easing = LinearEasing)), label = "beam",
    ) else null
    val turn = if (layers.aurora) transition.animateFloat(
        0f, 360f, infiniteRepeatable(tween(Aurora.TURN_MS, easing = LinearEasing)), label = "aurora",
    ) else null
    val breath = if (layers.aurora) transition.animateFloat(
        0.3f, 1f, infiniteRepeatable(tween(Aurora.BREATH_MS, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breath",
    ) else null
    return RingMotion(phase, turn, breath)
}

/**
 * オーロラ(参考動画の Voice から)。虹色のやわらかい光を、外ほど太く薄く 3 重に重ねる。
 * turn は色の回転(度)、breath は光の強さ(0.3〜1)。
 */
internal fun DrawScope.drawAurora(c: Offset, r: Float, stroke: Float, sweep: Float, turn: Float, breath: Float) {
    rotate(turn, c) {
        val rb = Brush.sweepGradient(Aurora.HUES, c)
        for ((w, al) in Aurora.HALO) {
            drawArc(rb, -90f - turn, sweep, false, Offset(c.x - r, c.y - r), Size(r * 2, r * 2), alpha = al * breath, style = Stroke(stroke * w, cap = StrokeCap.Round))
        }
    }
}

/**
 * 流れる光(参考動画の Border beam)。残りの弧の上を、白い頭と色のにじむ尾が走る。
 * phase が null(動きを減らす設定)のときは、光を弧の先端に止めて置く。
 */
internal fun DrawScope.drawBeam(c: Offset, r: Float, stroke: Float, sweep: Float, phase: Float?, glow: Color) {
    val start = -90f
    val head = if (phase == null) start + sweep else Beam.head(start, sweep, phase)
    val topLeft = Offset(c.x - r, c.y - r)
    val box = Size(r * 2, r * 2)
    for (s in Beam.tail(start, sweep, head)) {
        val p = sqrt(s.strength)
        drawArc(glow, s.start, s.sweep, false, topLeft, box, alpha = 0.30f * p, style = Stroke(stroke * 2.4f))
        drawArc(Color.White, s.start, s.sweep, false, topLeft, box, alpha = 0.85f * s.strength, style = Stroke(stroke * 0.55f))
    }
    val a = Math.toRadians(head.toDouble())
    val hp = Offset(c.x + r * cos(a).toFloat(), c.y + r * sin(a).toFloat())
    val hr = stroke * 2.2f
    drawCircle(
        Brush.radialGradient(0f to Color.White.copy(alpha = 0.95f), 0.35f to glow.copy(alpha = 0.55f), 1f to Color.Transparent, center = hp, radius = hr),
        hr, hp,
    )
}


/** Same active arc (and same effect layers) in selector and timer. */
internal fun DrawScope.drawActiveRing(
    skin: Skin, fx: RingFx, layers: RingLayers, c: Offset, r: Float,
    stroke: Float, sweep: Float, motion: RingMotion, done: Boolean = false, blink: Float = 1f,
) {
    if (r <= 0f || sweep <= 0.3f) return
    val turn = motion.auroraTurn
    val topLeft = Offset(c.x - r, c.y - r)
    val box = Size(r * 2, r * 2)
    // BOTH keeps the selected theme's core, with a visible rainbow halo and white moving head.
    if (layers.aurora) drawAurora(c, r + stroke * 0.3f, stroke, sweep, turn, motion.auroraBreath)
    if (fx == RingFx.BOTH && layers.aurora) {
        // A thin rainbow accent stays distinguishable even in the compact/static preview.
        val accent = r + stroke * 1.12f
        rotate(turn, c) {
            drawArc(
                Brush.sweepGradient(Aurora.HUES, c), -90f - turn, sweep, false,
                Offset(c.x - accent, c.y - accent), Size(accent * 2, accent * 2),
                alpha = 0.70f, style = Stroke(stroke * 0.28f, cap = StrokeCap.Round),
            )
        }
    }
    if (fx == RingFx.AURORA && !done) {
        rotate(turn, c) {
            val rb = Brush.sweepGradient(Aurora.HUES, c)
            listOf(stroke * 2f to 0.22f, stroke to 1f).forEach { (w, al) ->
                drawArc(rb, -90f - turn, sweep, false, topLeft, box, alpha = al, style = Stroke(w, cap = StrokeCap.Round))
            }
        }
        drawArc(Color.White, -90f, sweep, false, topLeft, box, alpha = 0.55f, style = Stroke(stroke * 0.12f, cap = StrokeCap.Round))
    } else {
        val brush: Brush = if (done) SolidColor(skin.alert) else Brush.linearGradient(listOf(skin.a1, skin.a2, skin.a3))
        listOf(stroke * 3f to 0.10f, stroke * 2f to 0.22f, stroke to 1f).forEach { (w, al) ->
            drawArc(brush, -90f, sweep, false, topLeft, box, alpha = if (done) al * blink else al, style = Stroke(w, cap = StrokeCap.Round))
        }
    }
    if (layers.beam && sweep >= Beam.MIN_SWEEP) drawBeam(c, r, stroke, sweep, motion.beamPhase, skin.a1)
}

/** The pixel theme uses equally spaced blocks without changing its square aesthetic. */
internal fun DrawScope.drawRingBlocks(
    skin: Skin, layers: RingLayers, c: Offset, r: Float, q: Float,
    lit: Int, motion: RingMotion, done: Boolean = false, n: Int = 28,
) {
    val shift = floor(motion.auroraTurn / 360f * n) / n
    fun block(i: Int, color: Color) {
        val a = Math.toRadians(i * 360.0 / n - 90.0)
        drawRect(color, Offset(c.x + r * cos(a).toFloat() - q / 2, c.y + r * sin(a).toFloat() - q / 2), Size(q, q))
    }
    for (i in 0 until n) {
        val lin = if (layers.aurora) Aurora.blockHue(i, n, shift) else lerp(skin.a1, skin.a2, i / (n - 1f))
        block(i, if (i < lit) (if (done) skin.alert else lin) else skin.track)
    }
    if (layers.beam && lit > 0) {
        val h = motion.beamPhase?.let { Beam.block(lit, it) } ?: (lit - 1)
        for ((i, al) in listOf(h to 0.9f, h - 1 to 0.45f)) if (i >= 0) block(i, Color.White.copy(alpha = al))
    }
}

@Composable
internal fun RingEffectPreview(skin: Skin, fx: RingFx, reduced: Boolean, modifier: Modifier) {
    val layers = ringLayers(fx, false)
    val motion = ringMotion(layers, reduced)
    Canvas(modifier) {
        val d = size.minDimension
        if (d <= 0f) return@Canvas
        if (skin.bit) {
            val q = d * 0.055f
            drawRingBlocks(skin, layers, center, d / 2 - q, q, 23, motion)
        } else {
            val stroke = d * 0.047f
            val r = d * 0.32f
            drawCircle(skin.track, r, center, style = Stroke(stroke))
            drawActiveRing(skin, fx, layers, center, r, stroke, 300f, motion)
        }
    }
}
