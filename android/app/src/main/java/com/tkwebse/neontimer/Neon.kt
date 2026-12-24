package com.tkwebse.neontimer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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

/** パネル: 角を切った形(8BIT は白い四角い枠)、上は紫・下はシアンのネオンライン。 */
fun Modifier.neonPanel(skin: Skin): Modifier {
    val shape = if (skin.bit) RectangleShape else CutCornerShape(22.dp)
    return this
        // 画面の幅いっぱい(左右に少しだけ余白)。タブレットでは広がりすぎないよう 560dp まで
        .widthIn(max = 560.dp)
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 12.dp)
        .then(if (skin.bit) Modifier.border(4.dp, Color.White) else Modifier)
        .clip(shape)
        .background(Brush.verticalGradient(listOf(skin.panelTop, skin.panel)))
        .drawWithContent {
            drawContent()
            if (!skin.bit) {
                val h = 2.dp.toPx()
                drawRect(
                    Brush.horizontalGradient(listOf(skin.a2, Color.Transparent), endX = size.width * 0.5f),
                    size = Size(size.width, h),
                )
                drawRect(
                    Brush.horizontalGradient(listOf(Color.Transparent, skin.a1), startX = size.width * 0.5f),
                    topLeft = Offset(0f, size.height - h),
                    size = Size(size.width, h),
                )
            }
        }
}
