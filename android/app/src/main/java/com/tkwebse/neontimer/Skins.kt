package com.tkwebse.neontimer

import androidx.compose.ui.graphics.Color

/**
 * デザイン(ページ版の NEON・SYNTH・STORM・VOID・8BIT と同じ色)。
 * a1 → a2 → a3 がリングとスタートボタンのグラデーション。
 */
data class Skin(
    val name: String,
    val bg: Color,        // 画面のいちばん外側
    val tint: Color,      // 画面中央のほのかな光
    val panelTop: Color,  // パネルの上側
    val panel: Color,     // パネルの下側
    val ink: Color,       // 数字の色
    val soft: Color,      // 控えめな文字
    val a1: Color,
    val a2: Color,
    val a3: Color,
    val alert: Color,     // 時間切れの色
    val key: Color,       // ボタンの地
    val track: Color,     // リングの下地
    val goInk: Color,     // スタートボタンの文字
    val bit: Boolean = false,
    val light: Boolean = false, // 白い背景(STORM)。光る色の文字が薄くなるので濃い文字にする
)

private fun c(hex: Long) = Color(0xFF000000 or hex)

val SKINS = listOf(
    Skin(
        "NEON", c(0x030305), c(0x170A2E), c(0x1A1030), c(0x0A0A10), c(0xFFFFFF), c(0x8C86A8),
        c(0x1EE8FF), c(0x8A5CFF), c(0xD25CFF), c(0xFF6FAE), c(0x1C1530), c(0x241B3E), c(0x0B0816),
    ),
    Skin(
        "SYNTH", c(0x05020A), c(0x2A0A2A), c(0x2A0F2E), c(0x120616), c(0xFFFFFF), c(0x9A6F95),
        c(0xFFB347), c(0xFF4FA0), c(0x9B4DFF), c(0xFFE066), c(0x2A1230), c(0x3A1A40), c(0x120616),
    ),
    Skin(
        "STORM", c(0xCFD5DE), c(0xF4F7FB), c(0xFFFFFF), c(0xE9EDF3), c(0x1A2230), c(0x6B7688),
        c(0x00B4D8), c(0x5F7CFF), c(0x8A5CFF), c(0xFF4F8B), c(0xDDE3EC), c(0xCBD3DF), c(0x2A2380),
        light = true,
    ),
    Skin(
        "VOID", c(0x050608), c(0x14181F), c(0x171A20), c(0x0B0C0F), c(0xFFFFFF), c(0x7D848F),
        c(0xF4F6FA), c(0x9AA6B8), c(0x4FD8FF), c(0x4FD8FF), c(0x15181E), c(0x262A33), c(0x0B0C0F),
    ),
    Skin(
        "8BIT", c(0x000000), c(0x05040B), c(0x0A0814), c(0x0A0814), c(0xFFFFFF), c(0xAAAAAA),
        c(0x29E6FF), c(0xC45CFF), c(0xFF77D0), c(0xFF77D0), c(0x000000), c(0x1A1530), c(0xFFFFFF),
        bit = true,
    ),
)
