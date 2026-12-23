package com.tkwebse.neontimer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** タブごとの刻みと、その一覧(分)。 */
private val STEPS = listOf(
    1 to (1..60).toList(),
    5 to (5..120 step 5).toList(),
    30 to (30..600 step 30).toList(),
)

/** 分数を「3分」「1時間30分」のように表す。 */
private fun minutesLabel(m: Int): String = when {
    m < 60 -> "${m}分"
    m % 60 == 0 -> "${m / 60}時間"
    else -> "${m / 60}時間${m % 60}分"
}

/**
 * 時間を選ぶ画面。
 * 上のタブ(1 分ごと / 5 分ごと / 30 分ごと)を押すか、左右にスワイプすると刻みが変わる。
 * 行を押すと、その時間でタイマー画面へ。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PickerScreen(data: TimerData, onSkin: () -> Unit, onPick: (Int) -> Unit) {
    val skin = SKINS[data.skin.mod(SKINS.size)]
    val pager = rememberPagerState(pageCount = { STEPS.size })
    val scope = rememberCoroutineScope()
    val mono = TextStyle(fontFamily = FontFamily.Monospace)
    val ctx = LocalContext.current

    Box(Modifier.neonBackground(skin), contentAlignment = Alignment.Center) {
        Column(
            Modifier.fillMaxHeight(0.88f).neonPanel(skin).padding(horizontal = 18.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 見出し。右の「◆」を押すとデザインが切り替わる
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                BasicText("SELECT TIME", style = mono.copy(color = skin.soft, fontSize = 11.sp, letterSpacing = 3.sp))
                BasicText(
                    "◆ ${skin.name}",
                    Modifier.clickable { Feedback.tap(ctx); onSkin() }.padding(6.dp),
                    style = mono.copy(color = skin.a1, fontSize = 11.sp, letterSpacing = 2.sp, shadow = Shadow(skin.a1, Offset.Zero, 12f)),
                )
            }
            // タブ
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                STEPS.forEachIndexed { i, (step, _) ->
                    val on = pager.currentPage == i
                    val shape = if (skin.bit) RectangleShape else CutCornerShape(8.dp)
                    Box(
                        Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(shape)
                            .background(if (on) Brush.horizontalGradient(listOf(skin.a1, skin.a2, skin.a3)) else Brush.linearGradient(listOf(skin.key, skin.key)))
                            .border(1.dp, skin.a1.copy(alpha = if (on) 0f else 0.3f), shape)
                            .clickable { Feedback.tap(ctx); scope.launch { pager.animateScrollToPage(i) } },
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            "${step}分ごと",
                            style = TextStyle(color = if (on) skin.goInk else skin.a1, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
            // 一覧(左右にスワイプでもタブが変わる)
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { page ->
                LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(STEPS[page].second) { m -> TimeRow(skin, minutesLabel(m), m == data.totalMin) { Feedback.tap(ctx); onPick(m) } }
                }
            }
        }
    }
}

/** 一覧の 1 行。今の設定の行は、グラデーションの枠で光る。 */
@Composable
private fun TimeRow(skin: Skin, label: String, current: Boolean, onClick: () -> Unit) {
    val shape = if (skin.bit) RectangleShape else CutCornerShape(8.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(shape)
            .background(skin.key)
            .border(
                if (current) 2.dp else 1.dp,
                if (current) Brush.horizontalGradient(listOf(skin.a1, skin.a2, skin.a3)) else Brush.linearGradient(listOf(skin.a1.copy(alpha = 0.2f), skin.a1.copy(alpha = 0.2f))),
                shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        BasicText(label, style = TextStyle(color = skin.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold))
        BasicText("▶", style = TextStyle(color = if (current) skin.a2 else skin.a1, fontSize = 16.sp, shadow = Shadow(skin.a1.copy(alpha = 0.6f), Offset.Zero, 12f)))
    }
}

