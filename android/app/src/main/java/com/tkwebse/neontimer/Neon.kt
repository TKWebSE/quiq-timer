package com.tkwebse.neontimer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp

/** 画面全体の背景: 中央のほのかな光と、ページ版と同じ細い横線の模様。 */
fun Modifier.neonBackground(skin: Skin): Modifier = this
    .fillMaxSize()
    .background(Brush.radialGradient(listOf(skin.tint, skin.bg), radius = 1400f))
    .drawBehind {
        val step = 4.dp.toPx()
        var y = 0f
        while (y < size.height) {
            drawLine(skin.a1.copy(alpha = 0.04f), Offset(0f, y), Offset(size.width, y), 1f)
            y += step
        }
    }
    .systemBarsPadding()

/**
 * パネル: 暗いガラスの大きな板(8BIT は白い四角い枠のまま)。
 * 奥にデザインの色のほのかな光を 2 つ置き、その上の部品のガラスが透けて見えるようにする。
 * 光は動かさない(電池と、動きを減らしたい人のため)。
 */
fun Modifier.neonPanel(skin: Skin): Modifier {
    val shape = if (skin.bit) RectangleShape else RoundedCornerShape(28.dp)
    return this
        // 画面の幅いっぱい(左右に少しだけ余白)。タブレットでは広がりすぎないよう 560dp まで
        .widthIn(max = 560.dp)
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 12.dp)
        .then(if (skin.bit) Modifier.border(4.dp, Color.White) else Modifier)
        .clip(shape)
        .background(Brush.verticalGradient(listOf(skin.panelTop, skin.panel)))
        .drawBehind {
            if (skin.bit) return@drawBehind
            val g = GlassTokens.PANEL_GLOW
            drawCircle(
                Brush.radialGradient(listOf(skin.a1.copy(alpha = g), Color.Transparent), Offset(0f, size.height * 0.2f), size.width * 0.9f),
                size.width * 0.9f, Offset(0f, size.height * 0.2f),
            )
            drawCircle(
                Brush.radialGradient(listOf(skin.a3.copy(alpha = g), Color.Transparent), Offset(size.width, size.height * 0.8f), size.width * 0.9f),
                size.width * 0.9f, Offset(size.width, size.height * 0.8f),
            )
            // パネルそのものも、上辺が光る厚いガラスにする
            drawGlass(shape.createOutline(size, layoutDirection, this), skin, skin.a2, lift = 0f, body = false)
        }
}
