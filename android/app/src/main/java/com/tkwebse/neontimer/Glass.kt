package com.tkwebse.neontimer

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/**
 * Liquid Glass の見た目の数値(トークン)。
 * 暗いデザインは「黒っぽい透明なガラス」、STORM(白い背景)は「白っぽい透明なガラス」。
 * ぼかし(RenderEffect)は Android 12 以降でしか使えないので使わず、
 * 塗りの重ね方だけで「透けて見える・上辺が光る・下に影があって厚い」を作る(古い端末でも同じ見た目、描く手間も少ない)。
 */
data class GlassTokens(
    val fillTop: Color,      // ガラスの上側の色(光が当たって明るい)
    val fillBottom: Color,   // ガラスの下側の色
    val tint: Float,         // デザインの色をガラスに混ぜる強さ
    val sheen: Float,        // 上半分の光の反射
    val rimTop: Float,       // 縁の上側の明るさ(光る縁)
    val rimBottom: Float,    // 縁の下側の明るさ
    val innerShade: Float,   // 下の内側の影(厚み)
    val shadow: Float,       // 下に落ちる影(厚み・浮いて見える)
    val rimColor: Color,
) {
    companion object {
        private val DARK = GlassTokens(
            fillTop = Color.White.copy(alpha = 0.09f),
            fillBottom = Color.White.copy(alpha = 0.02f),
            tint = 0.10f,
            sheen = 0.08f,
            rimTop = 0.40f,
            rimBottom = 0.06f,
            innerShade = 0.28f,
            shadow = 0.45f,
            rimColor = Color.White,
        )
        private val LIGHT = GlassTokens(
            fillTop = Color.White.copy(alpha = 0.78f),
            fillBottom = Color.White.copy(alpha = 0.45f),
            tint = 0.08f,
            sheen = 0.55f,
            rimTop = 0.95f,
            rimBottom = 0.25f,
            innerShade = 0.08f,
            shadow = 0.14f,
            rimColor = Color.White,
        )

        fun of(skin: Skin): GlassTokens = if (skin.light) LIGHT else DARK

        /** パネルの奥のほのかな色の光の強さ(ガラスが透けて見えるように、後ろに色を置く)。 */
        const val PANEL_GLOW = 0.10f
    }
}

/**
 * ガラスの文字が乗るあたり(縦のまんなか)が、パネルの上でどんな色に見えるか。
 * パネル → 奥の光 → ガラス → デザインの色、の順に重ねた色。文字の読みやすさの計算に使う。
 */
fun glassSurface(skin: Skin, tint: Color = skin.a1): Color {
    val t = GlassTokens.of(skin)
    val panel = skin.a1.copy(alpha = GlassTokens.PANEL_GLOW).compositeOver(skin.panelTop)
    val fill = t.fillTop.copy(alpha = (t.fillTop.alpha + t.fillBottom.alpha) / 2f).compositeOver(panel)
    return tint.copy(alpha = t.tint).compositeOver(fill)
}

/**
 * ガラスの上に置く文字の色。デザインの色のままだと読みにくいときは、
 * 暗いデザインでは白へ、STORM では文字色(濃い色)へ少しずつ寄せて、コントラスト 4.5 以上にする。
 */
fun onGlass(color: Color, skin: Skin, tint: Color = skin.a1, min: Float = 4.5f): Color {
    val bg = glassSurface(skin, tint)
    val target = if (skin.light) skin.ink else Color.White
    var t = 0f
    var c = color
    while (contrast(c, bg) < min && t < 1f) {
        t = (t + 0.05f).coerceAtMost(1f)
        c = lerp(color, target, t)
    }
    return c
}

/** 2 色のコントラスト比(WCAG)。4.5 以上なら小さい文字も読みやすい。 */
fun contrast(a: Color, b: Color): Float {
    val la = a.luminance() + 0.05f
    val lb = b.luminance() + 0.05f
    return if (la > lb) la / lb else lb / la
}

/**
 * ガラスを 1 枚描く。
 * - pressed: 押している間は影が縮み、光が弱まって「沈む」
 * - lift: 下の影の深さ(厚み)。0 なら影を描かない
 * - body: false なら塗りを省いて、光る縁・反射・内側の影だけにする(パネルのように下地が別にあるとき)
 */
fun DrawScope.drawGlass(
    outline: Outline,
    skin: Skin,
    tint: Color = skin.a1,
    pressed: Boolean = false,
    lift: Float = 4.dp.toPx(),
    strength: Float = 1f,
    h: Float = size.height,
    fill: Brush? = null,
    body: Boolean = true,
) {
    val t = GlassTokens.of(skin)
    // 1. 下に落ちる影(2 段に重ねて、ぼかしの代わりにする)
    if (lift > 0f) {
        val depth = if (pressed) lift * 0.3f else lift
        translate(top = depth) { drawOutline(outline, Color.Black.copy(alpha = t.shadow * 0.5f * strength)) }
        translate(top = depth * 0.5f) { drawOutline(outline, Color.Black.copy(alpha = t.shadow * 0.5f * strength)) }
    }
    // 2. ガラスの本体(上が明るく、下が透ける)と、デザインの色
    if (body) {
        drawOutline(outline, Brush.verticalGradient(listOf(t.fillTop, t.fillBottom), endY = h))
        drawOutline(outline, tint.copy(alpha = t.tint * strength))
        // ボタンごとの色(START のグラデーションなど)
        fill?.let { drawOutline(outline, it) }
    }
    // 3. 下の内側の影(厚み)
    drawOutline(outline, Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = t.innerShade), endY = h))
    // 4. 上半分の光の反射(押すと弱まる)
    val sheen = t.sheen * (if (pressed) 0.4f else 1f)
    drawOutline(outline, Brush.verticalGradient(0f to Color.White.copy(alpha = sheen), 0.5f to Color.Transparent, endY = h))
    // 5. 光る縁(上は明るく、下は暗く)
    drawOutline(
        outline,
        Brush.verticalGradient(listOf(t.rimColor.copy(alpha = t.rimTop), t.rimColor.copy(alpha = t.rimBottom)), endY = h),
        style = Stroke(1.dp.toPx()),
    )
}

/** 部品の後ろにガラスを敷く。8BIT はドットの見た目のままにするので何もしない。 */
fun Modifier.glass(
    skin: Skin,
    shape: Shape,
    tint: Color = skin.a1,
    pressed: Boolean = false,
    lift: Float = 4f,
    strength: Float = 1f,
    fill: Brush? = null,
): Modifier = if (skin.bit) this else this.drawBehind {
    drawGlass(shape.createOutline(size, layoutDirection, this), skin, tint, pressed, lift.dp.toPx(), strength, fill = fill)
}

/** 丸いガラス(リングの内側の円盤など)。 */
fun DrawScope.drawGlassDisc(center: Offset, radius: Float, skin: Skin, tint: Color = skin.a1) {
    val s = Size(radius * 2, radius * 2)
    translate(center.x - radius, center.y - radius) {
        drawGlass(Outline.Rounded(RoundRect(0f, 0f, s.width, s.height, radius, radius)), skin, tint, lift = 3.dp.toPx(), strength = 0.8f, h = s.height)
    }
}
