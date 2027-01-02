package com.tkwebse.neontimer

import androidx.compose.ui.graphics.Color

/**
 * リングの光り方。時間を選ぶ画面の「✦」で切り替わり、端末に保存される。初めは流れる光。
 * - BEAM: 流れる光(参考動画の Border beam)。残りの弧の上を光の筋が走る
 * - AURORA: オーロラ(参考動画の Voice から)。弧が虹色になり、まわりにやわらかい光が息をするように広がる
 * - BOTH: オーロラの光の上を、流れる光が走る
 */
enum class RingFx(val label: String, val displayName: String, val detail: String) {
    BEAM("BEAM", "流れる光", "リング上を白い光が流れる"),
    AURORA("AURORA", "オーロラ", "虹色の弧とやわらかな光"),
    BOTH("BOTH", "両方", "虹色の光と流れる光");

    val beam get() = this != AURORA
    val aurora get() = this != BEAM

    fun next(): RingFx = entries[(ordinal + 1) % entries.size]

    companion object {
        /** 保存された番号から。知らない番号(古い版・壊れた値)なら流れる光 */
        fun of(i: Int): RingFx = entries.getOrElse(i) { BEAM }
    }
}

/** オーロラの色と動き。描かずに計算だけする(テストできるように)。 */
object Aurora {
    /** 虹の色(シアン→ミント→黄→ピンク→紫→シアン)。最後は最初と同じ色にして、つなぎ目を消す */
    val HUES = listOf(
        Color(0xFF1EE8FF), Color(0xFF5CFFB0), Color(0xFFFFD65C), Color(0xFFFF5CC8), Color(0xFFB05CFF), Color(0xFF1EE8FF),
    )

    /** 色が 1 周する時間 */
    const val TURN_MS = 15_700

    /** 光が 1 回ふくらむ(またはしぼむ)時間 */
    const val BREATH_MS = 2_400

    /** 外側の光の重ね方: 線の太さ(リングの線の何倍か)と濃さ */
    val HALO = listOf(6f to 0.07f, 4f to 0.12f, 2.4f to 0.22f)

    /** 8BIT: i 番目のブロックの虹の色。shift(0〜1)だけ色がずれていく */
    fun blockHue(i: Int, n: Int, shift: Float): Color {
        val x = ((i.toFloat() / n + shift) % 1f + 1f) % 1f * (HUES.size - 1)
        val k = x.toInt().coerceIn(0, HUES.size - 2)
        return androidx.compose.ui.graphics.lerp(HUES[k], HUES[k + 1], x - k)
    }
}
