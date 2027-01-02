package com.tkwebse.neontimer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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

/**
 * 時間を選ぶ画面。
 * 上のタブ(1 分ごと / 5 分ごと / 30 分ごと)を押すか、左右にスワイプすると刻みが変わる。
 * 行を押すと、その時間でタイマー画面へ。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PickerScreen(data: TimerData, onSkin: () -> Unit, onRingFx: () -> Unit, onPick: (Int) -> Unit) {
    val skin = SKINS[data.skin.mod(SKINS.size)]
    val pager = rememberPagerState(pageCount = { STEPS.size })
    val scope = rememberCoroutineScope()
    val mono = TextStyle(fontFamily = FontFamily.Monospace)
    val ctx = LocalContext.current
    val fx = RingFx.of(data.ringFx)
    val reduced = rememberReducedRingMotion()

    Box(Modifier.neonBackground(skin), contentAlignment = Alignment.Center) {
        Column(
            Modifier.neonPanel(skin).fillMaxHeight().padding(horizontal = 18.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 見出し。デザインとリング演出はそれぞれ独立して選ぶ。
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BasicText("SELECT TIME", Modifier.weight(1f), style = mono.copy(color = skin.soft, fontSize = 11.sp, letterSpacing = 3.sp), maxLines = 1)
                val pill = RoundedCornerShape(50)
                val chipInk = if (skin.bit) skin.a1 else onGlass(skin.a1, skin)
                val chip = if (skin.bit) Modifier else Modifier.glass(skin, pill, lift = 2f).clip(pill)
                val chipStyle = mono.copy(color = chipInk, fontSize = 11.sp, letterSpacing = 2.sp, shadow = Shadow(skin.a1, Offset.Zero, 12f))
                BasicText(
                    "◆ ${skin.name}",
                    chip.clickable { Feedback.tap(ctx); onSkin() }.padding(horizontal = 14.dp, vertical = 12.dp),
                    style = chipStyle,
                )
            }
            val fxShape = if (skin.bit) RectangleShape else RoundedCornerShape(16.dp)
            Row(
                Modifier.fillMaxWidth()
                    .then(if (skin.bit) Modifier.border(1.dp, skin.a1, fxShape) else Modifier.glass(skin, fxShape, lift = 2f))
                    .clip(fxShape)
                    .testTag("ringModeSelector")
                    .semantics { stateDescription = fx.displayName }
                    .clickable { Feedback.tap(ctx); onRingFx() }
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RingEffectPreview(skin, fx, reduced, Modifier.size(66.dp).testTag("ringModePreview"))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    BasicText("現在のリング演出", style = TextStyle(color = skin.ink, fontSize = 11.sp))
                    BasicText(fx.displayName, Modifier.testTag("pickerRingMode"), style = TextStyle(color = if (skin.bit) skin.a1 else onGlass(skin.a1, skin), fontSize = 17.sp, fontWeight = FontWeight.Bold))
                    BasicText(fx.detail + if (reduced) "（静止表示）" else "", style = TextStyle(color = skin.ink, fontSize = 11.sp))
                }
                BasicText("切替 ›", style = TextStyle(color = if (skin.bit) skin.a1 else onGlass(skin.a1, skin), fontSize = 13.sp, fontWeight = FontWeight.Bold))
            }
            // タブ
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                STEPS.forEachIndexed { i, (step, _) ->
                    val on = pager.currentPage == i
                    val shape = if (skin.bit) RectangleShape else RoundedCornerShape(16.dp)
                    // 選んでいるタブは、デザインのグラデーションが透けた明るいガラス。ほかは暗いガラス
                    val look = if (skin.bit) {
                        Modifier
                            .clip(shape)
                            .background(if (on) Brush.horizontalGradient(listOf(skin.a1, skin.a2, skin.a3)) else Brush.linearGradient(listOf(skin.key, skin.key)))
                            .border(1.dp, skin.a1.copy(alpha = if (on) 0f else 0.3f), shape)
                    } else {
                        val onFill = Brush.horizontalGradient(listOf(skin.a1, skin.a2, skin.a3).map { it.copy(alpha = 0.30f) })
                        Modifier.glass(skin, shape, lift = if (on) 4f else 2f, fill = if (on) onFill else null).clip(shape)
                    }
                    val ink = when {
                        skin.bit -> if (on) skin.goInk else skin.a1
                        on -> if (skin.light) skin.goInk else Color.White
                        else -> onGlass(skin.a1, skin)
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .height(48.dp)
                            .then(look)
                            .clickable { Feedback.tap(ctx); scope.launch { pager.animateScrollToPage(i) } },
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText("${step}分ごと", style = TextStyle(color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold))
                    }
                }
            }
            // 一覧(左右にスワイプでもタブが変わる)
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { page ->
                LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(STEPS[page].second) { i, m -> TimeRow(skin, i + 1, m, STEPS[page].second.last(), m == data.totalMin) { Feedback.tap(ctx); onPick(m) } }
                }
            }
        }
    }
}


/** 一覧の数字。60 分未満は「7」+ MIN、それ以上は「1:30」+ HR。 */
private fun rowValue(m: Int): Pair<String, String> =
    if (m < 60) "$m" to "MIN" else "${m / 60}:${"%02d".format(m % 60)}" to "HR"

/**
 * 一覧の 1 行(ガラスの板)。
 * 左に番号、真ん中に光る大きな数字と単位、その下に長さを表す細いゲージ、右にガラスの丸い ▶。
 * 今の設定の行は、色の透けた明るいガラスとグラデーションの縁で浮かび上がり「SET」の札がつく。
 * 押すと沈む(影が縮み、反射が弱まる)。8BIT は四角いドットの行のまま。
 */
@Composable
private fun TimeRow(skin: Skin, index: Int, minutes: Int, max: Int, current: Boolean, onClick: () -> Unit) {
    val shape = if (skin.bit) RectangleShape else RoundedCornerShape(20.dp)
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, spring(dampingRatio = 0.5f, stiffness = 800f), label = "row")
    val grad = Brush.horizontalGradient(listOf(skin.a1, skin.a2, skin.a3))
    val (num, unit) = rowValue(minutes)
    val mono = FontFamily.Monospace
    val glow = if (skin.light) Shadow(Color.Transparent) else Shadow(skin.a1.copy(alpha = if (current) 0.9f else 0.45f), Offset.Zero, if (current) 22f else 12f)
    val surface = if (skin.bit) {
        Modifier
            .clip(shape)
            .background(
                if (current) Brush.horizontalGradient(listOf(skin.a1.copy(alpha = 0.22f), skin.a2.copy(alpha = 0.10f), skin.key))
                else Brush.linearGradient(listOf(skin.key, skin.key)),
            )
    } else {
        val tintFill = if (current) Brush.horizontalGradient(listOf(skin.a1.copy(alpha = 0.16f), skin.a2.copy(alpha = 0.06f), Color.Transparent)) else null
        Modifier.glass(skin, shape, pressed = pressed, lift = if (current) 4f else 3f, fill = tintFill).clip(shape)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(68.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                if (pressed && !skin.bit) translationY = 2.dp.toPx()
            }
            .then(surface)
            .drawWithContent {
                drawContent()
                // 押している間は明るく光る
                if (pressed) drawRect(skin.a1.copy(alpha = 0.18f))
                // 左端の発光ライン
                if (!skin.bit) drawRect(if (current) grad else Brush.linearGradient(listOf(skin.a1.copy(alpha = 0.35f), skin.a1.copy(alpha = 0.35f))), size = Size(3.dp.toPx(), size.height))
            }
            .then(
                when {
                    current -> Modifier.border(1.5.dp, grad, shape)
                    skin.bit -> Modifier.border(1.dp, Brush.linearGradient(listOf(skin.a1.copy(alpha = 0.25f), skin.a2.copy(alpha = 0.12f))), shape)
                    else -> Modifier // ガラスの光る縁があるので、枠は描かない
                },
            )
            .testTag("timeRow${minutes}")
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(start = 16.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 番号(タブの中で何番目か)
        BasicText(
            "#%02d".format(index),
            Modifier.width(30.dp),
            style = TextStyle(color = skin.soft.copy(alpha = 0.7f), fontSize = 11.sp, fontFamily = mono, letterSpacing = 1.sp),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BasicText(num, style = TextStyle(color = skin.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = mono, shadow = glow))
                BasicText(
                    unit,
                    Modifier.padding(bottom = 4.dp),
                    style = TextStyle(color = (if (current) skin.a1 else skin.soft).let { if (skin.bit) it else onGlass(it, skin) }, fontSize = 11.sp, fontFamily = mono, letterSpacing = 2.sp, fontWeight = FontWeight.Bold),
                )
            }
            // 長さのゲージ(そのタブのいちばん長い時間に対する割合)
            Box(Modifier.fillMaxWidth().height(3.dp).background(skin.track)) {
                Box(Modifier.fillMaxWidth(minutes.toFloat() / max).fillMaxHeight().background(if (current) grad else Brush.linearGradient(listOf(skin.a1.copy(alpha = 0.6f), skin.a2.copy(alpha = 0.6f)))))
            }
        }
        if (current) {
            BasicText(
                "SET",
                Modifier.background(grad, if (skin.bit) RectangleShape else RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 2.dp),
                style = TextStyle(color = skin.goInk, fontSize = 10.sp, fontFamily = mono, fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
            )
        }
        // 光る ▶(ガラスの丸いボタン)
        Box(
            Modifier
                .size(36.dp)
                .then(
                    if (skin.bit) Modifier.border(1.dp, if (current) grad else Brush.linearGradient(listOf(skin.a1.copy(alpha = 0.5f), skin.a2.copy(alpha = 0.5f))), RectangleShape)
                    else Modifier.glass(skin, CircleShape, tint = if (current) skin.a2 else skin.a1, lift = 2f),
                ),
            contentAlignment = Alignment.Center,
        ) {
            BasicText("▶", style = TextStyle(color = if (current) skin.a2 else skin.a1, fontSize = 13.sp, shadow = if (skin.light) null else Shadow(skin.a1.copy(alpha = 0.8f), Offset.Zero, 14f)))
        }
    }
}
