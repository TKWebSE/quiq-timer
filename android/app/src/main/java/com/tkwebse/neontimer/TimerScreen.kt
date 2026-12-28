package com.tkwebse.neontimer

import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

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

/** パネルを左右に小さく揺らす。 */
private suspend fun Animatable<Float, AnimationVector1D>.shake() {
    for (x in listOf(-3f, 3f, -2f, 2f, 0f)) animateTo(x, tween(60))
}

/**
 * タイマーの画面全体。ページ版と同じく、上に HUD、まんなかにリング、下に「− START +」と RESET。
 * ringing: 0 になってアラームが鳴っている間。リングに触れるか、どのボタンを押しても止まる。
 * alarmKey: 0 になるたびに増える。時間切れのエフェクトの合図。
 */
@Composable
fun TimerScreen(
    data: TimerData,
    now: Long,
    update: (TimerData) -> Unit,
    onList: () -> Unit,
    ringing: Boolean,
    stopRing: () -> Unit,
    alarmKey: Int,
    bootOnOpen: Boolean = false,
    onBootShown: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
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

    // 演出の合図: スタート(bootKey)、± のダイヤル(knob は回った目盛りの数、nudgeKey は押した回数)
    var bootKey by remember { mutableIntStateOf(0) }
    var knob by remember { mutableIntStateOf(0) }
    var nudgeKey by remember { mutableIntStateOf(0) }
    val shake = remember { Animatable(0f) }
    val flash = remember { Animatable(0f) }

    // 時間切れ: 揺れと、警告色の点滅を 3 回
    LaunchedEffect(alarmKey) {
        if (alarmKey == 0) return@LaunchedEffect
        launch { repeat(3) { shake.shake() } }
        repeat(5) {
            flash.snapTo(1f)
            flash.animateTo(0f, tween(600))
        }
    }

    // 一覧から選んですぐスタートしたときも、START を押したときと同じ起動エフェクトを出す
    LaunchedEffect(Unit) {
        if (!bootOnOpen) return@LaunchedEffect
        onBootShown()
        bootKey++
        Sfx.boot()
        Haptics.pattern(ctx, longArrayOf(0, 20, 40, 35))
        launch { shake.shake() }
    }

    // スタート / 一時停止 / 再開 / もう一度
    val onGo: () -> Unit = {
        stopRing()
        val t = System.currentTimeMillis()
        val d = data
        if (d.endAt > t) {
            Alarm.cancel(ctx)
            update(d.copy(endAt = 0L, pausedLeft = d.endAt - t))
        } else {
            val e = t + if (d.endAt == 0L && d.pausedLeft > 0) d.pausedLeft else d.totalMin * 60_000L
            Alarm.schedule(ctx, e)
            update(d.copy(endAt = e, pausedLeft = 0L))
            // 起動エフェクト: リングのチャージ・光の輪・火花・数字の弾み・揺れ・起動音・短い振動
            bootKey++
            Sfx.boot()
            Haptics.pattern(ctx, longArrayOf(0, 20, 40, 35))
            scope.launch { shake.shake() }
        }
    }
    val onReset: () -> Unit = {
        stopRing()
        Alarm.cancel(ctx)
        update(data.copy(endAt = 0L, pausedLeft = 0L))
    }
    // 1 分ずつ増減(動いている間は変えられない)。目盛りがダイヤルのように回り、「ポン」と鳴る
    val onAdd: (Int) -> Unit = { by ->
        stopRing()
        if (data.endAt <= System.currentTimeMillis()) {
            val next = (data.totalMin + by).coerceIn(1, 600)
            if (next != data.totalMin) {
                knob += by
                nudgeKey++
                Sfx.pon(by > 0)
            }
            update(data.copy(totalMin = next, endAt = 0L, pausedLeft = 0L))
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
            Modifier
                .graphicsLayer { translationX = shake.value.dp.toPx() }
                .neonPanel(skin)
                .fillMaxHeight()
                .drawWithContent {
                    drawContent()
                    // 時間切れで画面が警告色に点滅する
                    if (flash.value > 0f) {
                        drawRect(Brush.radialGradient(listOf(skin.alert.copy(alpha = 0.35f * flash.value), Color.Transparent)))
                    }
                }
                .padding(horizontal = 22.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Hud(skin, led, skinIndex, onSkin, onList)
            // リングは、上の帯とボタンの間の空きいっぱいに大きくする(画面の大きさに合わせる)
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val d = minOf(maxWidth, maxHeight)
                Dial(skin, RingFx.of(data.ringFx), frac, done, running, clock(left), digits, bootKey, alarmKey, knob, nudgeKey, ringing, stopRing, dialSize = d)
            }
            Controls(
                skin = skin,
                goLabel = goLabel,
                running = running,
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
    val ctx = LocalContext.current
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        val pill = RoundedCornerShape(50)
        val chip = if (skin.bit) Modifier else Modifier.glass(skin, pill, lift = 2f).clip(pill)
        val chipInk = if (skin.bit) skin.a1 else onGlass(skin.a1, skin)
        BasicText(
            "‹ ${skin.name}",
            chip.clickable { Feedback.tap(ctx); onList() }.padding(vertical = 12.dp, horizontal = 14.dp),
            style = small.copy(color = chipInk),
        )
        Row(
            chip.clickable { Feedback.tap(ctx); onSkin() }.padding(horizontal = 14.dp, vertical = 15.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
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

/**
 * 光の輪が広がり、火花が飛ぶエフェクト。p は 0 から 1 へ進む。
 * c1 は 1 つ目の輪と偶数番の火花、c2 は少し遅れる 2 つ目の輪と奇数番の火花の色。
 */
private fun DrawScope.burst(p: Float, c1: Color, c2: Color, r: Float) {
    if (p <= 0f || p >= 1f) return
    val a = 1f - p
    drawCircle(Brush.radialGradient(listOf(c1.copy(alpha = 0.5f * a), Color.Transparent), center, r * 1.15f), r * 1.15f, center)
    val r1 = r * (0.5f + 1.25f * p)
    drawCircle(c1.copy(alpha = a * 0.25f), r1, center, style = Stroke(12.dp.toPx()))
    drawCircle(c1.copy(alpha = a), r1, center, style = Stroke(3.dp.toPx()))
    val p2 = ((p - 0.12f) / 0.88f).coerceIn(0f, 1f)
    if (p2 > 0f) drawCircle(c2.copy(alpha = 1f - p2), r * (0.5f + 1.25f * p2), center, style = Stroke(2.dp.toPx()))
    for (i in 0 until 16) {
        val ang = Math.toRadians(i * 22.5 - 90.0)
        val d0 = r * 0.45f + r * 0.95f * p
        val d1 = d0 + 18.dp.toPx() * (0.4f + p)
        drawLine(
            (if (i % 2 == 0) c1 else c2).copy(alpha = a),
            Offset(center.x + d0 * cos(ang).toFloat(), center.y + d0 * sin(ang).toFloat()),
            Offset(center.x + d1 * cos(ang).toFloat(), center.y + d1 * sin(ang).toFloat()),
            3.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

/**
 * オーロラ(参考動画の Voice から)。虹色のやわらかい光を、外ほど太く薄く 3 重に重ねる。
 * turn は色の回転(度)、breath は光の強さ(0.3〜1)。
 */
private fun DrawScope.drawAurora(c: Offset, r: Float, stroke: Float, sweep: Float, turn: Float, breath: Float) {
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
private fun DrawScope.drawBeam(c: Offset, r: Float, stroke: Float, sweep: Float, phase: Float?, glow: Color) {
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

/**
 * リング: 時間が減るとグラデーションの弧が欠けていく。光のにじみ、目盛り、ゆっくり回る点線つき。
 * 光り方(fx)は流れる光・オーロラ・両方の 3 つ。
 * 流れる光: 動いている間は、残りの弧の上を光の筋が走る(Beam)。8BIT では光るブロックが 1 つずつ白く光って進む。
 * オーロラ: 弧のまわりに虹色のやわらかい光が息をするように広がる(AURORA だけのときは弧も虹色)。8BIT ではブロックが虹色に移り変わる。
 */
@Composable
private fun Dial(
    skin: Skin,
    fx: RingFx,
    frac: Float,
    done: Boolean,
    running: Boolean,
    time: String,
    font: FontFamily,
    bootKey: Int,
    alarmKey: Int,
    knob: Int,
    nudgeKey: Int,
    ringing: Boolean,
    onTouch: () -> Unit,
    dialSize: Dp = 270.dp,
) {
    // 文字の大きさはリングの大きさに合わせる(270dp が基準)
    val k = (dialSize / 270.dp).coerceIn(0.8f, 1.8f)
    val inf = rememberInfiniteTransition(label = "dial")
    val spin by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(12_000, easing = LinearEasing)), label = "spin")
    val blink by inf.animateFloat(1f, 0.25f, infiniteRepeatable(tween(400), RepeatMode.Reverse), label = "blink")
    // 流れる光の進み具合(0→1 をくり返す)。動きを減らす設定なら光は止めて先端に置く
    val beamPhase by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(Beam.LAP_MS, easing = LinearEasing)), label = "beam")
    val ctx = LocalContext.current
    val still = remember { Beam.reduceMotion(ctx) }
    val beamOn = running && !done && fx.beam
    // オーロラの色の回転と、光のふくらみ。動きを減らす設定なら止める
    val auroraTurn by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(Aurora.TURN_MS, easing = LinearEasing)), label = "aurora")
    val auroraBreath by inf.animateFloat(0.3f, 1f, infiniteRepeatable(tween(Aurora.BREATH_MS, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breath")
    val auroraOn = !done && fx.aurora
    val shown by animateFloatAsState(frac, tween(250), label = "frac")
    // ± で目盛りが 1 目盛り(6 度)ずつ回る。行きすぎて戻る、ダイヤルらしい動き
    val tickRot by animateFloatAsState(knob * 6f, spring(dampingRatio = 0.35f, stiffness = 400f), label = "knob")

    val charge = remember { Animatable(1f) }   // スタート時、弧が 0 から満ちる
    val wave = remember { Animatable(0f) }     // スタート時の光の輪と火花
    val alarmWave = remember { Animatable(0f) } // 時間切れの光の輪と火花
    val pop = remember { Animatable(1f) }      // 数字の弾み

    LaunchedEffect(bootKey) {
        if (bootKey == 0) return@LaunchedEffect
        launch {
            charge.snapTo(0f)
            charge.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
        }
        launch {
            pop.snapTo(1.4f)
            pop.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 300f))
        }
        wave.snapTo(0f)
        wave.animateTo(1f, tween(900, easing = LinearOutSlowInEasing))
        wave.snapTo(0f)
    }
    LaunchedEffect(nudgeKey) {
        if (nudgeKey == 0) return@LaunchedEffect
        pop.snapTo(1.14f)
        pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 600f))
    }
    LaunchedEffect(alarmKey) {
        if (alarmKey == 0) return@LaunchedEffect
        repeat(3) {
            alarmWave.snapTo(0f)
            alarmWave.animateTo(1f, tween(1000, easing = LinearOutSlowInEasing))
        }
        alarmWave.snapTo(0f)
    }

    Box(
        Modifier
            .size(dialSize)
            .clickable(enabled = ringing, interactionSource = remember { MutableInteractionSource() }, indication = null) { onTouch() },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val c = center
            val outer = size.minDimension / 2
            if (skin.bit) {
                // 8BIT: 28 個の四角いブロックが、時間とともにひとつずつ消える
                val n = 28
                val q = 14.dp.toPx()
                val r = outer - q
                val lit = ceil(shown * charge.value * n - 1e-4f).toInt()
                for (i in 0 until n) {
                    val a = Math.toRadians(i * 360.0 / n - 90.0)
                    val shift = if (still) 0f else floor(auroraTurn / 360f * n) / n
                    val lin = if (auroraOn) Aurora.blockHue(i, n, shift) else lerp(skin.a1, skin.a2, i / (n - 1f))
                    val col = if (i < lit) (if (done) skin.alert else lin) else skin.track
                    drawRect(col, Offset(c.x + r * cos(a).toFloat() - q / 2, c.y + r * sin(a).toFloat() - q / 2), Size(q, q))
                }
                // 流れる光の 8BIT 版: 光っているブロックの上を、白いブロックがひとつずつ進む(すぐ後ろは半分の明るさ)
                if (beamOn) {
                    val h = if (still) lit - 1 else Beam.block(lit, beamPhase)
                    for ((i, al) in listOf(h to 0.9f, h - 1 to 0.45f)) {
                        if (i < 0) continue
                        val a = Math.toRadians(i * 360.0 / n - 90.0)
                        drawRect(Color.White.copy(alpha = al), Offset(c.x + r * cos(a).toFloat() - q / 2, c.y + r * sin(a).toFloat() - q / 2), Size(q, q))
                    }
                }
                rotate((spin / 30f).toInt() * 30f, c) {
                    drawCircle(
                        skin.a3.copy(alpha = 0.7f), r - q * 1.6f, c,
                        style = Stroke(3.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 8.dp.toPx()))),
                    )
                }
            } else {
                val stroke = 12.dp.toPx()
                // 目盛り(60 本、5 本ごとに長く)。± で回る
                rotate(tickRot, c) {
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
                }
                val r = outer - 24.dp.toPx()
                // リングの内側の、厚みのあるガラスの円盤(数字の下地)
                drawGlassDisc(c, r - stroke - 14.dp.toPx(), skin, skin.a2)
                drawCircle(skin.track, r, c, style = Stroke(stroke))
                val sweep = 360f * shown * charge.value
                val turn = if (still) 0f else auroraTurn
                // オーロラ: 弧の外側に、虹色のやわらかい光を太く薄く重ねる
                if (auroraOn && sweep > 0.3f) drawAurora(c, r + stroke * 0.3f, stroke, sweep, turn, if (still) 0.8f else auroraBreath)
                if (fx == RingFx.AURORA && !done && sweep > 0.3f) {
                    // オーロラだけのときは弧そのものも虹色にし、まんなかに白い細い芯を通す
                    rotate(turn, c) {
                        val rb = Brush.sweepGradient(Aurora.HUES, c)
                        listOf(stroke * 2f to 0.22f, stroke to 1f).forEach { (w, al) ->
                            drawArc(rb, -90f - turn, sweep, false, Offset(c.x - r, c.y - r), Size(r * 2, r * 2), alpha = al, style = Stroke(w, cap = StrokeCap.Round))
                        }
                    }
                    drawArc(Color.White, -90f, sweep, false, Offset(c.x - r, c.y - r), Size(r * 2, r * 2), alpha = 0.55f, style = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round))
                }
                val brush: Brush = if (done) SolidColor(skin.alert) else Brush.linearGradient(listOf(skin.a1, skin.a2, skin.a3))
                if (sweep > 0.3f && (fx != RingFx.AURORA || done)) {
                    // 太く薄い弧を重ねて、ネオンの光のにじみにする
                    listOf(stroke * 3f to 0.10f, stroke * 2f to 0.22f, stroke to 1f).forEach { (w, al) ->
                        drawArc(
                            brush = brush,
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = Offset(c.x - r, c.y - r),
                            size = Size(r * 2, r * 2),
                            alpha = if (done) al * blink else al,
                            style = Stroke(w, cap = StrokeCap.Round),
                        )
                    }
                }
                if (beamOn && sweep >= Beam.MIN_SWEEP) drawBeam(c, r, stroke, sweep, if (still) null else beamPhase, skin.a1)
                rotate(spin, c) {
                    drawCircle(
                        skin.a2.copy(alpha = 0.6f), r - stroke - 10.dp.toPx(), c,
                        style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14.dp.toPx(), 6.dp.toPx()))),
                    )
                }
            }
            val r = outer - 24.dp.toPx()
            burst(wave.value, skin.a1, skin.a3, r)
            burst(alarmWave.value, skin.alert, skin.alert, r)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText(
                time,
                Modifier
                    .graphicsLayer {
                        scaleX = pop.value
                        scaleY = pop.value
                    }
                    .alpha(if (done) blink else 1f),
                style = TextStyle(
                    color = if (done) skin.alert else skin.ink,
                    fontSize = when {
                        skin.bit -> if (time.length > 5) 20.sp else 28.sp
                        else -> if (time.length > 5) 32.sp else 44.sp
                    } * k,
                    fontFamily = font,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    shadow = if (skin.bit) Shadow(Color.Black, Offset(6f, 6f), 0f) else Shadow(skin.a1.copy(alpha = 0.8f), Offset.Zero, 30f),
                ),
            )
            // 鳴っている間は、リングに触れると止まる
            if (ringing) {
                BasicText(
                    "タッチで停止",
                    Modifier.padding(top = 8.dp).alpha(blink),
                    style = TextStyle(color = skin.alert, fontSize = 12.sp, fontWeight = FontWeight.Bold, shadow = Shadow(skin.alert, Offset.Zero, 12f)),
                )
            }
        }
    }
}

/** 下のボタン。ページ版と同じく「− START +」の 1 列と、横長の RESET。 */
@Composable
private fun Controls(
    skin: Skin,
    goLabel: String,
    running: Boolean,
    canMinus: Boolean,
    canPlus: Boolean,
    onMinus: () -> Unit,
    onGo: () -> Unit,
    onPlus: () -> Unit,
    onReset: () -> Unit,
) {
    // ガラスの上でも読めるように、文字の色をコントラスト 4.5 以上に整える
    // (STORM の白い背景では濃い色、暗いデザインでは光る色を少し白に寄せる)
    val pmInk = if (skin.bit) skin.a1 else onGlass(if (skin.light) Color(0xFF007A96) else skin.a1, skin, skin.a1)
    val resetInk = if (skin.bit) skin.a3 else onGlass(if (skin.light) Color(0xFF6A3FD6) else skin.a3, skin, skin.a3)
    val goFill: Brush? = when {
        skin.bit -> SolidColor(Color.White)
        running -> null
        skin.light -> Brush.horizontalGradient(listOf(skin.a1.copy(alpha = 0.18f), skin.a3.copy(alpha = 0.22f)))
        else -> Brush.horizontalGradient(listOf(skin.a1.copy(alpha = 0.14f), skin.a3.copy(alpha = 0.18f)))
    }
    val goInk = when {
        skin.bit -> Color.Black
        running -> pmInk
        else -> skin.goInk.takeIf { skin.light } ?: Color.White
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NeonKey(skin, Modifier.width(64.dp), enabled = canMinus, buzzOffset = 0, sound = false, onClick = onMinus) { Label("−", pmInk, 26.sp) }
            NeonKey(skin, Modifier.weight(1f), glow = skin.a2, fill = goFill, buzzOffset = 2300, onClick = onGo) { Label(goLabel, goInk, 16.sp, 3.sp) }
            NeonKey(skin, Modifier.width(64.dp), enabled = canPlus, buzzOffset = 5200, sound = false, onClick = onPlus) { Label("+", pmInk, 26.sp) }
        }
        NeonKey(skin, Modifier.fillMaxWidth(), height = 50.dp, glow = skin.a3, buzzOffset = 4100, onClick = onReset) { Label("RESET", resetInk, 13.sp, 4.sp) }
    }
}

/**
 * ガラスのボタン(Liquid Glass)。透けた暗いガラスに、上辺の光る縁と反射、下の影で厚みを出す。
 * まわりにデザインの色がうっすら光り、ときどきジジッと瞬く(ネオン管のなごり)。
 * 押すと沈んで(影が縮み、反射が弱まる)弾み、軽く震える。8BIT は白い四角い枠のドットボタン。
 */
@Composable
private fun NeonKey(
    skin: Skin,
    modifier: Modifier,
    height: Dp = 60.dp,
    enabled: Boolean = true,
    glow: Color = skin.a1,
    fill: Brush? = null,
    buzzOffset: Int = 0,
    sound: Boolean = true,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) (if (skin.bit) 0.92f else 0.96f) else 1f, spring(dampingRatio = 0.4f, stiffness = 700f), label = "press")
    val inf = rememberInfiniteTransition(label = "buzz")
    val buzz by inf.animateFloat(
        1f, 1f,
        infiniteRepeatable(
            keyframes {
                durationMillis = 7000
                1f at 0
                1f at 6370
                0.5f at 6440
                1f at 6510
                0.7f at 6650
                1f at 6720
            },
            initialStartOffset = StartOffset(buzzOffset),
        ),
        label = "buzz",
    )
    val ctx = LocalContext.current
    val radius = 18.dp
    val shape = if (skin.bit) RectangleShape else RoundedCornerShape(radius)
    val click = Modifier.clickable(interactionSource = src, indication = null, enabled = enabled) {
        // 押したらブルッと振動して「カチッ」と鳴る(± は「ポン」があるので音なし)
        Feedback.tap(ctx, sound)
        onClick()
    }
    val look = if (skin.bit) {
        Modifier
            .clip(shape)
            .background(fill ?: SolidColor(Color.Black))
            .drawWithContent {
                drawContent()
                if (pressed) drawRect(Color.Black.copy(alpha = 0.3f))
            }
            .border(3.dp, Color.White, shape)
    } else {
        Modifier
            .drawBehind {
                // まわりのほのかな色の光(ネオンのなごり)
                if (enabled) {
                    drawRoundRect(glow.copy(alpha = 0.12f), cornerRadius = CornerRadius(radius.toPx()), style = Stroke(8.dp.toPx()))
                }
            }
            .glass(skin, shape, tint = glow, pressed = pressed, fill = fill)
            .clip(shape)
            .drawWithContent {
                drawContent()
                if (pressed) drawRect(glow.copy(alpha = 0.12f))
            }
    }
    Box(
        modifier
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = when {
                    !enabled -> 0.3f
                    skin.bit -> 1f
                    else -> buzz
                }
                // 押すと沈む(8BIT は右下へずれる)
                if (pressed) {
                    translationX = if (skin.bit) 3.dp.toPx() else 0f
                    translationY = (if (skin.bit) 3.dp else 2.dp).toPx()
                }
            }
            .then(look)
            .then(click),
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
