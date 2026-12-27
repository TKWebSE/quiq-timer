package com.tkwebse.neontimer

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** ガラスにしても文字が読めるか(コントラスト比)を、デザインごとに確かめる。 */
class GlassTest {
    private val glassSkins = SKINS.filter { !it.bit }

    @Test
    fun contrastOfBlackAndWhiteIs21() {
        assertEquals(21f, contrast(Color.White, Color.Black), 0.01f)
    }

    @Test
    fun stormUsesLightGlassAndOthersUseDarkGlass() {
        SKINS.forEach { skin ->
            val light = GlassTokens.of(skin).fillTop.alpha > 0.5f
            assertEquals(skin.name, skin.light, light)
        }
    }

    @Test
    fun numbersStayReadableOnGlass() {
        glassSkins.forEach { skin ->
            listOf(skin.a1, skin.a2, skin.a3).forEach { tint ->
                val c = contrast(skin.ink, glassSurface(skin, tint))
                assertTrue("${skin.name}: $c", c >= 4.5f)
            }
        }
    }

    @Test
    fun labelsAreAdjustedToBeReadableOnGlass() {
        glassSkins.forEach { skin ->
            listOf(skin.a1, skin.a2, skin.a3).forEach { tint ->
                listOf(skin.a1, skin.a2, skin.a3, skin.soft).forEach { color ->
                    val c = contrast(onGlass(color, skin, tint), glassSurface(skin, tint))
                    assertTrue("${skin.name}: $c", c >= 4.5f)
                }
            }
        }
    }

    @Test
    fun readableColorsAreLeftAsTheyAre() {
        val neon = SKINS.first { it.name == "NEON" }
        assertEquals(Color.White, onGlass(Color.White, neon))
    }
}
