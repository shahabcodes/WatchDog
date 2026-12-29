@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.shahaabapps.core.ui.theme

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.R

/** Figtree weights between the named ones, as the design uses them. */
object OkWeight {
    /** Headlines, sheet titles, names and numbers on cards. */
    val Title = FontWeight(750)

    /** A page's title. */
    val PageTitle = FontWeight(780)

    /** Second lines: a little firmer than body text. */
    val Mid = FontWeight(550)

    /** Labels under tiles and in lists. */
    val Label = FontWeight(650)
}

private fun fig(weight: Int, fw: FontWeight) = figtreeFont(weight, fw)

private fun bric(weight: Int, fw: FontWeight) =
    Font(R.font.bricolage_grotesque, fw, variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

private fun sora(weight: Int, fw: FontWeight) =
    Font(R.font.sora, fw, variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

/** Sora: the typeface before Figtree. No screen uses it now. */
val SoraFamily = FontFamily(
    sora(400, FontWeight.Normal),
    sora(500, FontWeight.Medium),
    sora(600, FontWeight.SemiBold),
    sora(700, FontWeight.Bold),
    sora(800, FontWeight.ExtraBold),
)

/** Figtree: the app's typeface, for text, titles and numbers alike. */
val FigtreeFamily = FontFamily(
    fig(400, FontWeight.Normal),
    fig(500, FontWeight.Medium),
    fig(550, OkWeight.Mid),
    fig(600, FontWeight.SemiBold),
    fig(650, OkWeight.Label),
    fig(700, FontWeight.Bold),
    fig(750, OkWeight.Title),
    fig(780, OkWeight.PageTitle),
    fig(800, FontWeight.ExtraBold),
)

/** Bricolage Grotesque — the display typeface for big titles and numbers. */
val BricolageFamily = FontFamily(
    bric(600, FontWeight.SemiBold),
    bric(700, FontWeight.Bold),
    bric(800, FontWeight.ExtraBold),
)

/** App font families: [body] everywhere, [display] for big titles and key numbers. */
object AppFonts {
    // One typeface across the whole app so login and post-login feel the same.
    val body = FigtreeFamily
    val display = FigtreeFamily
    val lighthouse = FigtreeFamily
}

/** Makes every Text inside default to the app's typeface (the sign-in screens once had their own). */
@Composable
fun LighthouseType(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalTextStyle provides
            LocalTextStyle.current.merge(TextStyle(fontFamily = AppFonts.lighthouse)),
        content = content,
    )
}

val CupertinoTypography = Typography(
    // Large Title — display face
    displayLarge = TextStyle(fontFamily = FigtreeFamily, fontWeight = OkWeight.PageTitle, fontSize = 31.sp, lineHeight = 36.sp),
    // Title 1 — display face
    headlineLarge = TextStyle(fontFamily = FigtreeFamily, fontWeight = OkWeight.Title, fontSize = 27.sp, lineHeight = 31.sp),
    // Title 2: the title of a sheet
    headlineMedium = TextStyle(fontFamily = FigtreeFamily, fontWeight = OkWeight.Title, fontSize = 25.sp, lineHeight = 30.sp),
    // Headline — body face, semibold
    titleMedium = TextStyle(fontFamily = FigtreeFamily, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp),
    // Body
    bodyLarge = TextStyle(fontFamily = FigtreeFamily, fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 22.sp),
    // Subhead
    bodyMedium = TextStyle(fontFamily = FigtreeFamily, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 20.sp),
    // Footnote
    bodySmall = TextStyle(fontFamily = FigtreeFamily, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    // Caption
    labelMedium = TextStyle(fontFamily = FigtreeFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
)

/** The redesign's text styles, by what they are for. Sizes follow the phone's text size. */
object OkType {
    val pageTitle = TextStyle(fontFamily = FigtreeFamily, fontWeight = OkWeight.PageTitle, fontSize = 31.sp, lineHeight = 36.sp)
    val headline = TextStyle(fontFamily = FigtreeFamily, fontWeight = OkWeight.Title, fontSize = 27.sp, lineHeight = 31.sp)
    val sheetTitle = TextStyle(fontFamily = FigtreeFamily, fontWeight = OkWeight.Title, fontSize = 25.sp, lineHeight = 30.sp)
    val childName = TextStyle(fontFamily = FigtreeFamily, fontWeight = OkWeight.Title, fontSize = 21.sp, lineHeight = 25.sp)
    val childNameSmall = childName.copy(fontSize = 17.sp, lineHeight = 21.sp)
    val cardNumber = TextStyle(fontFamily = FigtreeFamily, fontWeight = OkWeight.Title, fontSize = 18.sp, lineHeight = 22.sp)
    val cardNumberSmall = cardNumber.copy(fontSize = 15.5.sp, lineHeight = 19.sp)
    val bigNumber = TextStyle(fontFamily = FigtreeFamily, fontWeight = FontWeight.ExtraBold, fontSize = 58.sp, lineHeight = 62.sp)
    val button = TextStyle(fontFamily = FigtreeFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 22.sp)
    val body = TextStyle(fontFamily = FigtreeFamily, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp)
    val label = TextStyle(fontFamily = FigtreeFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 20.sp)
    val small = TextStyle(fontFamily = FigtreeFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 18.sp)
}

/**
 * This style with the design's letter spacing, [em] of the type size (titles are
 * drawn a little tighter). Left alone in a right-to-left language: tightening
 * pulls joined Arabic letters apart.
 */
@Composable
fun TextStyle.tracked(em: Float): TextStyle =
    if (LocalLayoutDirection.current == LayoutDirection.Rtl) this else copy(letterSpacing = em.em)
