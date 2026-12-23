// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import io.gitlab.kazualex.m3clock.model.ThemeColor

/** The color shown in the settings. The schemes below are generated from it. */
val ThemeColor.seed get() = palettes.getValue(this).seed
val ThemeColor.lightScheme get() = palettes.getValue(this).light
val ThemeColor.darkScheme get() = palettes.getValue(this).dark

fun ThemeColor.scheme(isDark: Boolean) = if (isDark) darkScheme else lightScheme

private class Palette(val seed: Color, light: String, dark: String) {
    val light by lazy { colorScheme(light, lightColorScheme(), Color(0xFFBA1A1A), Color.White) }
    val dark by lazy { colorScheme(dark, darkColorScheme(), Color(0xFFFFB4AB), Color(0xFF690005)) }
}

/** Reads the 24 colors of the design, in the order below. */
private fun colorScheme(hexColors: String, base: ColorScheme, error: Color, onError: Color): ColorScheme {
    val colors = hexColors.split(" ").map { Color(0xFF000000 or it.toLong(radix = 16)) }.iterator()
    return base.copy(
        primary = colors.next(),
        onPrimary = colors.next(),
        primaryContainer = colors.next(),
        onPrimaryContainer = colors.next(),
        secondaryContainer = colors.next(),
        onSecondaryContainer = colors.next(),
        tertiary = colors.next(),
        onTertiary = colors.next(),
        tertiaryContainer = colors.next(),
        onTertiaryContainer = colors.next(),
        surface = colors.next(),
        onSurface = colors.next(),
        onSurfaceVariant = colors.next(),
        surfaceContainerLow = colors.next(),
        surfaceContainer = colors.next(),
        surfaceContainerHigh = colors.next(),
        surfaceContainerHighest = colors.next(),
        outline = colors.next(),
        outlineVariant = colors.next(),
        inverseSurface = colors.next(),
        inverseOnSurface = colors.next(),
        inversePrimary = colors.next(),
        errorContainer = colors.next(),
        onErrorContainer = colors.next(),
        error = error,
        onError = onError
    ).run {
        // Roles the design does not define, taken from the closest one it does.
        copy(
            secondary = onSecondaryContainer,
            onSecondary = secondaryContainer,
            background = surface,
            onBackground = onSurface,
            surfaceTint = primary,
            surfaceVariant = surfaceContainerHighest,
            surfaceBright = surface,
            surfaceDim = surfaceContainerHighest,
            surfaceContainerLowest = surface
        )
    }
}

private val palettes = mapOf(
    ThemeColor.Red to Palette(
        seed = Color(0xFFF44336),
        light = "BB1614 FFFFFF FFDAD5 930005 FFDAD5 5D3F3B 705C2E FFFFFF FCDFA6 574419 FFF8F7 231918 " +
            "534341 FFF0EE FCEAE7 F7E4E1 F1DEDC 857370 D8C2BE 392E2C FFEDEA FFB4A9 FFDAD6 93000A",
        dark = "FFB4A9 690002 73342C FFDAD5 5D3F3B FFDAD5 DFC38C 3E2E04 574419 FCDFA6 1A1110 F1DEDC " +
            "D8C2BE 231918 271D1C 322826 3D3231 A08C89 534341 F1DEDC 392E2C BB1614 93000A FFDAD6"
    ),
    ThemeColor.Pink to Palette(
        seed = Color(0xFFE91E63),
        light = "BC004B FFFFFF FFD9DE 900038 FFD9DE 5C3F43 795831 FFFFFF FFDDBA 5F411C FFF8F7 22191A " +
            "524345 FFF0F1 FBEAEB F5E4E5 F0DEE0 847375 D6C2C3 382E2F FEEDEE FFB2BE FFDAD6 93000A",
        dark = "FFB2BE 660025 71333F FFD9DE 5C3F43 FFD9DE EBBF90 452B08 5F411C FFDDBA 191112 F0DEE0 " +
            "D6C2C3 22191A 261D1E 312829 3C3233 9F8C8E 524345 F0DEE0 382E2F BC004B 93000A FFDAD6"
    ),
    ThemeColor.Purple to Palette(
        seed = Color(0xFF9C27B0),
        light = "9A25AE FFFFFF FFD6FE 7B008F F4DBF1 534153 82524A FFFFFF FFDAD4 673B34 FFF7FA 1F1A1F " +
            "4D444C FCF0F7 F6EBF2 F0E5EC EBDFE6 7F747D D0C3CC 352F34 F9EEF5 F9ABFF FFDAD6 93000A",
        dark = "F9ABFF 570066 613766 FFD6FE 534153 F4DBF1 F6B8AD 4C251F 673B34 FFDAD4 171216 EBDFE6 " +
            "D0C3CC 1F1A1F 231E23 2E282D 393338 998D96 4D444C EBDFE6 352F34 9A25AE 93000A FFDAD6"
    ),
    ThemeColor.DeepPurple to Palette(
        seed = Color(0xFF673AB7),
        light = "6F43C0 FFFFFF EBDDFF 5727A6 E9DEF8 4B4358 7E525D FFFFFF FFD9E1 643B46 FEF7FF 1D1B20 " +
            "49454E F8F1FA F2ECF4 EDE6EE E7E0E8 7A757F CBC4CF 322F35 F5EFF7 D3BBFF FFDAD6 93000A",
        dark = "D3BBFF 3F008D 4F3D74 EBDDFF 4B4358 E9DEF8 F0B7C5 4A2530 643B46 FFD9E1 151218 E7E0E8 " +
            "CBC4CF 1D1B20 211F24 2C292F 36343A 948F99 49454E E7E0E8 322F35 6F43C0 93000A FFDAD6"
    ),
    ThemeColor.Indigo to Palette(
        seed = Color(0xFF3F51B5),
        light = "4355B9 FFFFFF DEE0FF 293CA0 E0E1F9 434659 77536D FFFFFF FFD7F1 5D3C55 FBF8FF 1B1B21 " +
            "46464F F5F2FA EFEDF4 E9E7EF E4E1E9 767680 C7C5D0 303036 F2EFF7 BAC3FF FFDAD6 93000A",
        dark = "BAC3FF 08218A 394379 DEE0FF 434659 E0E1F9 E6BAD7 44263D 5D3C55 FFD7F1 121318 E4E1E9 " +
            "C7C5D0 1B1B21 1F1F25 29292F 34343A 90909A 46464F E4E1E9 303036 4355B9 93000A FFDAD6"
    ),
    ThemeColor.Blue to Palette(
        seed = Color(0xFF2196F3),
        light = "0061A4 FFFFFF D1E4FF 00497D D7E3F7 3B4858 6B5778 FFFFFF F2DAFF 523F5F F8F9FF 191C20 " +
            "43474E F2F3FA ECEEF4 E6E8EE E1E2E8 73777F C3C7CF 2E3135 EFF0F7 9ECAFF FFDAD6 93000A",
        dark = "9ECAFF 003258 194975 D1E4FF 3B4858 D7E3F7 D6BEE4 3B2948 523F5F F2DAFF 111418 E1E2E8 " +
            "C3C7CF 191C20 1D2024 272A2F 32353A 8D9199 43474E E1E2E8 2E3135 0061A4 93000A FFDAD6"
    ),
    ThemeColor.Cyan to Palette(
        seed = Color(0xFF00BCD4),
        light = "006876 FFFFFF A1EFFF 004E59 CDE7ED 334A50 545D7E FFFFFF DBE1FF 3C4665 F5FAFC 171D1E " +
            "3F484A EFF5F6 E9EFF0 E3E9EB DEE3E5 6F797B BFC8CA 2B3133 ECF2F3 44D8F1 FFDAD6 93000A",
        dark = "44D8F1 00363E 004E59 A1EFFF 334A50 CDE7ED BCC5EB 262F4D 3C4665 DBE1FF 0E1416 DEE3E5 " +
            "BFC8CA 171D1E 1B2122 252B2C 303637 899295 3F484A DEE3E5 2B3133 006876 93000A FFDAD6"
    ),
    ThemeColor.Teal to Palette(
        seed = Color(0xFF009688),
        light = "006A60 FFFFFF 9EF2E4 005048 CCE8E2 334B47 456179 FFFFFF CCE5FF 2D4961 F4FBF8 161D1C " +
            "3F4947 EFF5F2 E9EFED E3EAE7 DDE4E1 6F7977 BEC9C6 2B3230 ECF2EF 53DBC9 FFDAD6 93000A",
        dark = "53DBC9 003731 005048 9EF2E4 334B47 CCE8E2 ADCAE6 153349 2D4961 CCE5FF 0E1513 DDE4E1 " +
            "BEC9C6 161D1C 1A2120 252B2A 303635 899390 3F4947 DDE4E1 2B3230 006A60 93000A FFDAD6"
    ),
    ThemeColor.Green to Palette(
        seed = Color(0xFF4CAF50),
        light = "006E1C FFFFFF BCF0B4 005313 D5E8CF 3B4B38 38656A FFFFFF BCEBF0 1F4D52 F7FBF1 191D17 " +
            "424940 F1F5EC ECEFE6 E6E9E0 E0E4DB 72796F C2C9BD 2D322C EFF2E9 78DC77 FFDAD6 93000A",
        dark = "78DC77 00390A 235024 BCF0B4 3B4B38 D5E8CF A0CFD4 00363B 1F4D52 BCEBF0 10140F E0E4DB " +
            "C2C9BD 191D17 1D211B 272B25 323630 8C9388 424940 E0E4DB 2D322C 006E1C 93000A FFDAD6"
    ),
    ThemeColor.LightGreen to Palette(
        seed = Color(0xFF8BC34A),
        light = "3E6A00 FFFFFF CCEDA4 2E4F00 DBE7C8 404A33 386663 FFFFFF BBECE8 1F4E4B F9FAEF 1A1C16 " +
            "44483D F3F4E9 EEEFE4 E8E9DE E2E3D8 75796C C5C8BA 2F312A F0F2E6 9ED75B FFDAD6 93000A",
        dark = "9ED75B 1E3700 344E16 CCEDA4 404A33 DBE7C8 A0D0CC 003735 1F4E4B BBECE8 12140E E2E3D8 " +
            "C5C8BA 1A1C16 1E201A 282B24 33362E 8E9285 44483D E2E3D8 2F312A 3E6A00 93000A FFDAD6"
    ),
    ThemeColor.Amber to Palette(
        seed = Color(0xFFFFC107),
        light = "785900 FFFFFF FFDF9E 5B4300 F5E0BB 52452A 4A6547 FFFFFF CCEBC4 334D31 FFF8F2 1F1B13 " +
            "4D4639 FCF2E5 F6ECDF F1E7D9 EBE1D4 7F7667 D0C5B4 353027 F9EFE2 FABD00 FFDAD6 93000A",
        dark = "FABD00 3F2E00 5B4300 FFDF9E 52452A F5E0BB B0CFAA 1D361C 334D31 CCEBC4 17130B EBE1D4 " +
            "D0C5B4 1F1B13 231F17 2E2921 39342B 998F80 4D4639 EBE1D4 353027 785900 93000A FFDAD6"
    ),
    ThemeColor.DeepOrange to Palette(
        seed = Color(0xFFFF5722),
        light = "B02F00 FFFFFF FFDBD1 862200 FFDBD1 5D4037 6C5D2F FFFFFF F5E1A7 534619 FFF8F6 231917 " +
            "53433F FFF1ED FCEAE5 F7E4E0 F1DFDA 85736E D8C2BC 392E2B FFEDE8 FFB5A0 FFDAD6 93000A",
        dark = "FFB5A0 5F1500 723523 FFDBD1 5D4037 FFDBD1 D8C58D 3B2F05 534619 F5E1A7 1A110F F1DFDA " +
            "D8C2BC 231917 271D1B 322825 3D322F A08C87 53433F F1DFDA 392E2B B02F00 93000A FFDAD6"
    )
)
