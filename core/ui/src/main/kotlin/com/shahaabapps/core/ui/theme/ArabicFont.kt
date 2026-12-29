@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.shahaabapps.core.ui.theme

import android.content.Context
import android.graphics.Typeface
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.text.font.AndroidFont
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontLoadingStrategy
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.shahaabapps.core.ui.R
import com.shahaabapps.core.ui.text.AppText
import java.util.concurrent.ConcurrentHashMap

/**
 * Figtree at [weight], with Noto Sans Arabic behind it for the letters Figtree
 * does not have. Names and numbers stay in Figtree; Arabic words get a typeface
 * of the same weight instead of the phone's own. Only used when the app is in
 * Arabic, and only where the phone can stack two typefaces (Android 10 and up).
 */
internal fun figtreeFont(weight: Int, fontWeight: FontWeight): Font =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && AppText.locale().language == AppText.ARABIC) {
        FigtreeWithArabic(weight, fontWeight)
    } else {
        Font(R.font.figtree, fontWeight, variationSettings = FontVariation.Settings(FontVariation.weight(weight)))
    }

@RequiresApi(Build.VERSION_CODES.Q)
private class FigtreeWithArabic(val wght: Int, override val weight: FontWeight) :
    AndroidFont(FontLoadingStrategy.Blocking, StackedLoader, FontVariation.Settings()) {
    override val style: FontStyle = FontStyle.Normal
}

@RequiresApi(Build.VERSION_CODES.Q)
private object StackedLoader : AndroidFont.TypefaceLoader {
    private val made = ConcurrentHashMap<Int, Typeface>()

    override fun loadBlocking(context: Context, font: AndroidFont): Typeface? {
        val wght = (font as? FigtreeWithArabic)?.wght ?: return null
        return made.getOrPut(wght) {
            // If stacking fails on some phone, plain Figtree still shows every screen.
            runCatching { stacked(context, wght) }.getOrElse { context.resources.getFont(R.font.figtree) }
        }
    }

    override suspend fun awaitLoad(context: Context, font: AndroidFont): Typeface? = loadBlocking(context, font)

    private fun stacked(context: Context, wght: Int): Typeface {
        val axis = "'wght' $wght"
        fun face(id: Int) = android.graphics.fonts.FontFamily.Builder(
            android.graphics.fonts.Font.Builder(context.resources, id).setFontVariationSettings(axis).build(),
        ).build()
        return Typeface.CustomFallbackBuilder(face(R.font.figtree))
            .addCustomFallback(face(R.font.noto_sans_arabic))
            .setStyle(android.graphics.fonts.FontStyle(wght, android.graphics.fonts.FontStyle.FONT_SLANT_UPRIGHT))
            .build()
    }
}
