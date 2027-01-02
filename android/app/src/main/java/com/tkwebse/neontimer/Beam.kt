package com.tkwebse.neontimer

import android.content.Context
import android.provider.Settings
import android.os.PowerManager
import kotlin.math.floor

/**
 * 流れる光(参考動画の Border beam): 残り時間の弧の上を、明るい光の筋が始まりから先端へ走り続ける。
 * 角度は Compose の drawArc と同じ(0 度が 3 時、時計回り)。ここは描かずに計算だけする(テストできるように)。
 */
object Beam {
    /** 1 周(弧の始まりから先端まで)にかかる時間 */
    const val LAP_MS = 2400

    /** 尾の長さ(度)。弧が短いときは弧の長さまで */
    const val TAIL_DEG = 80f

    /** 尾を何本の細かい弧に分けて薄くしていくか */
    const val SEGMENTS = 24

    /** これより短い弧には光を走らせない(先端の丸だけで見えなくなるため) */
    const val MIN_SWEEP = 6f

    /** 尾の 1 本分: 角度と、明るさ(1 が頭、0 に近いほど薄い) */
    data class Seg(val start: Float, val sweep: Float, val strength: Float)

    /** phase(0〜1 をくり返す)のときの光の頭の角度 */
    fun head(start: Float, sweep: Float, phase: Float): Float = start + sweep * (phase - floor(phase))

    /**
     * 頭から後ろへ伸びる尾。弧の始まりより前には出ない(弧の外の下地に光が漏れないように)。
     * sweep が短すぎるときは空。
     */
    fun tail(start: Float, sweep: Float, head: Float): List<Seg> {
        if (sweep < MIN_SWEEP) return emptyList()
        val len = minOf(TAIL_DEG, sweep)
        val step = len / SEGMENTS
        val out = ArrayList<Seg>(SEGMENTS)
        for (i in 0 until SEGMENTS) {
            val hi = head - step * i
            if (hi <= start) break
            val lo = maxOf(head - step * (i + 1), start)
            val p = 1f - i.toFloat() / SEGMENTS
            out += Seg(lo, hi - lo, p * p)
        }
        return out
    }

    /** 8BIT: 光っているブロック lit 個のうち、いま光の頭が乗っている番号(なければ -1) */
    fun block(lit: Int, phase: Float): Int =
        if (lit <= 0) -1 else minOf(lit - 1, floor((phase - floor(phase)) * lit).toInt())

    /** 端末の「アニメーションを削除」(動きを減らす設定)がオンなら true。光は止めて先端に置く */
    fun reduceMotion(ctx: Context): Boolean =
        reducedMotion(
            Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f),
            ctx.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true,
        )

    internal fun reducedMotion(animationScale: Float, powerSave: Boolean): Boolean =
        animationScale <= 0f || powerSave
}
