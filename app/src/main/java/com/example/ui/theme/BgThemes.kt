package com.example.ui.theme

import androidx.compose.ui.graphics.Color

data class RadialGlow(
    val color: Color,
    val centerX: Float,
    val centerY: Float,
    val radiusFraction: Float,
)

data class BgThemePreset(
    val id: String,
    val label: String,
    val linearColors: List<Color>,
    val glows: List<RadialGlow> = emptyList(),
)

val DEFAULT_BG_THEME_ID = "rose-cream"

// All 35 pastel gradient background themes matching Our Memories HTML
val BG_THEME_PRESETS: List<BgThemePreset> = listOf(
    BgThemePreset(
        "rose-cream", "Senja Blush",
        listOf(Color(0xFFFDE8EE), Color(0xFFFBE4E0), Color(0xFFF6D8E4)),
        listOf(RadialGlow(Color(0xD9F2B8C8), 0.12f, 0.08f, 0.85f), RadialGlow(Color(0xD1F8C9B2), 0.90f, 0.88f, 0.80f))
    ),
    BgThemePreset(
        "sunset-peach", "Peach Hangat",
        listOf(Color(0xFFFDECDF), Color(0xFFFBD9C6), Color(0xFFF9D2D4)),
        listOf(RadialGlow(Color(0xE0F9BD98), 0.88f, 0.10f, 0.85f), RadialGlow(Color(0xC7F5BAC6), 0.10f, 0.90f, 0.78f))
    ),
    BgThemePreset(
        "lavender-mist", "Lavender Lembut",
        listOf(Color(0xFFF3EBFC), Color(0xFFE7D8F5), Color(0xFFF5DCEA)),
        listOf(RadialGlow(Color(0xDBD0BDEE), 0.15f, 0.12f, 0.85f), RadialGlow(Color(0xD1F2BCD6), 0.88f, 0.85f, 0.80f))
    ),
    BgThemePreset(
        "sage-garden", "Taman Pagi",
        listOf(Color(0xFFEAF4EC), Color(0xFFDCEBDF), Color(0xFFF1E6D8)),
        listOf(RadialGlow(Color(0xDBBAD8C2), 0.14f, 0.14f, 0.85f), RadialGlow(Color(0xC7F0D5BA), 0.88f, 0.84f, 0.78f))
    ),
    BgThemePreset(
        "paper-cream", "Kertas Klasik",
        listOf(Color(0xFFF9F0E6), Color(0xFFEAD9C9)),
        listOf(RadialGlow(Color(0xEBFFF8EE), 0.50f, 0.04f, 0.88f))
    ),
    BgThemePreset(
        "sakura-bloom", "Sakura Mekar",
        listOf(Color(0xFFFFF0F4), Color(0xFFFBD6E2), Color(0xFFF9C6D8)),
        listOf(RadialGlow(Color(0xD9FFC6D6), 0.20f, 0.12f, 0.82f), RadialGlow(Color(0xCCFFE0E8), 0.85f, 0.88f, 0.75f))
    ),
    BgThemePreset(
        "cotton-candy", "Gulali Awan",
        listOf(Color(0xFFFDE8F2), Color(0xFFF3E5F8), Color(0xFFDFEFFD)),
        listOf(RadialGlow(Color(0xD1FFC4DE), 0.15f, 0.15f, 0.82f), RadialGlow(Color(0xD1BEE0FC), 0.88f, 0.82f, 0.82f))
    ),
    BgThemePreset(
        "berry-milk", "Susu Stroberi",
        listOf(Color(0xFFFDF1F4), Color(0xFFF8D4DF), Color(0xFFF2BFCF)),
        listOf(RadialGlow(Color(0xD6F4B6C6), 0.85f, 0.12f, 0.80f))
    ),
    BgThemePreset(
        "rosewater", "Air Mawar",
        listOf(Color(0xFFFFF5F6), Color(0xFFF6DDE2), Color(0xFFEBCAD3)),
        listOf(RadialGlow(Color(0xDBFCDAE0), 0.50f, 0.08f, 0.85f))
    ),
    BgThemePreset(
        "blush-silk", "Sutra Merah",
        listOf(Color(0xFFFCEAE8), Color(0xFFF7D3D5), Color(0xFFF2C2CB)),
        listOf(RadialGlow(Color(0xD1F6C0C6), 0.10f, 0.85f, 0.80f))
    ),
    BgThemePreset(
        "velvet-petal", "Kelopak Beludru",
        listOf(Color(0xFFF8E8EE), Color(0xFFECD0DC), Color(0xFFE3BDD0)),
        listOf(RadialGlow(Color(0xD9EBBCCE), 0.82f, 0.15f, 0.80f))
    ),
    BgThemePreset(
        "apricot-glow", "Cahaya Aprikot",
        listOf(Color(0xFFFFF5EA), Color(0xFFFDE0C1), Color(0xFFF9CEB4)),
        listOf(RadialGlow(Color(0xDBFFD8B2), 0.22f, 0.12f, 0.82f))
    ),
    BgThemePreset(
        "coral-breeze", "Angin Koral",
        listOf(Color(0xFFFFF0EB), Color(0xFFFBD6CB), Color(0xFFF7C2BC)),
        listOf(RadialGlow(Color(0xD9FCC0B0), 0.88f, 0.18f, 0.82f))
    ),
    BgThemePreset(
        "golden-hour", "Senja Emas",
        listOf(Color(0xFFFFF8E6), Color(0xFFFCE5BE), Color(0xFFF9D2C0)),
        listOf(RadialGlow(Color(0xD1FCE09E), 0.75f, 0.10f, 0.85f), RadialGlow(Color(0xC7F8C4B2), 0.15f, 0.88f, 0.80f))
    ),
    BgThemePreset(
        "honey-milk", "Susu Madu",
        listOf(Color(0xFFFFFBF0), Color(0xFFF9E9C8), Color(0xFFF2DAA9)),
        listOf(RadialGlow(Color(0xE0FFECC0), 0.50f, 0.06f, 0.85f))
    ),
    BgThemePreset(
        "mango-sorbet", "Sorbet Mangga",
        listOf(Color(0xFFFFF7E4), Color(0xFFFDE2AE), Color(0xFFFACCA8)),
        listOf(RadialGlow(Color(0xD6FFE4A6), 0.18f, 0.15f, 0.80f))
    ),
    BgThemePreset(
        "warm-terracotta", "Lembayung Sore",
        listOf(Color(0xFFFBF0E9), Color(0xFFF2D8C8), Color(0xFFE7C2B0)),
        listOf(RadialGlow(Color(0xD1ECBAA4), 0.85f, 0.82f, 0.82f))
    ),
    BgThemePreset(
        "lilac-cloud", "Awan Lilac",
        listOf(Color(0xFFF7F2FF), Color(0xFFE9DCFB), Color(0xFFDCCBF6)),
        listOf(RadialGlow(Color(0xDBE0CEFA), 0.20f, 0.10f, 0.82f))
    ),
    BgThemePreset(
        "taro-cream", "Krim Taro",
        listOf(Color(0xFFF7F2FA), Color(0xFFE8DAF2), Color(0xFFDBC7E9)),
        listOf(RadialGlow(Color(0xD6DAC6F0), 0.84f, 0.18f, 0.82f))
    ),
    BgThemePreset(
        "wisteria", "Wisteria Pagi",
        listOf(Color(0xFFF3F2FC), Color(0xFFE1DDF7), Color(0xFFEED8F0)),
        listOf(RadialGlow(Color(0xD6D2C8F5), 0.15f, 0.85f, 0.80f))
    ),
    BgThemePreset(
        "orchid-dew", "Embun Anggrek",
        listOf(Color(0xFFFBF0FA), Color(0xFFF0D6EE), Color(0xFFE2C8F0)),
        listOf(RadialGlow(Color(0xD6F2C4E8), 0.80f, 0.12f, 0.80f))
    ),
    BgThemePreset(
        "twilight-rose", "Mawar Petang",
        listOf(Color(0xFFF8E8F0), Color(0xFFE8D5E8), Color(0xFFD7CBEB)),
        listOf(RadialGlow(Color(0xD6EEC0D6), 0.18f, 0.15f, 0.82f), RadialGlow(Color(0xD6CCC0EE), 0.85f, 0.85f, 0.82f))
    ),
    BgThemePreset(
        "iris-mist", "Kabut Iris",
        listOf(Color(0xFFF2F4FE), Color(0xFFDFE2FA), Color(0xFFD6D2F2)),
        listOf(RadialGlow(Color(0xD9CCD2F8), 0.50f, 0.08f, 0.85f))
    ),
    BgThemePreset(
        "sky-pastel", "Langit Pastel",
        listOf(Color(0xFFF0F8FF), Color(0xFFD9EEFC), Color(0xFFC9E3F8)),
        listOf(RadialGlow(Color(0xDBBEE2FC), 0.18f, 0.12f, 0.85f))
    ),
    BgThemePreset(
        "ocean-pearl", "Mutiara Laut",
        listOf(Color(0xFFEFFBFB), Color(0xFFD4F0F2), Color(0xFFC2E5EE)),
        listOf(RadialGlow(Color(0xD9B6E6EC), 0.85f, 0.15f, 0.82f))
    ),
    BgThemePreset(
        "baby-blue", "Biru Awan",
        listOf(Color(0xFFF4F9FF), Color(0xFFDCEAFB), Color(0xFFC9DEF6)),
        listOf(RadialGlow(Color(0xE0CEE4FC), 0.50f, 0.10f, 0.85f))
    ),
    BgThemePreset(
        "mint-latte", "Latte Mint",
        listOf(Color(0xFFF2FBF7), Color(0xFFD8F2E8), Color(0xFFE8F0E2)),
        listOf(RadialGlow(Color(0xD9C0ECDC), 0.16f, 0.18f, 0.82f))
    ),
    BgThemePreset(
        "morning-mist", "Embun Pagi",
        listOf(Color(0xFFF4F7FA), Color(0xFFE1ECF2), Color(0xFFEDE8EE)),
        listOf(RadialGlow(Color(0xD1C6DEEC), 0.85f, 0.82f, 0.82f))
    ),
    BgThemePreset(
        "aqua-breeze", "Angin Segar",
        listOf(Color(0xFFEEFCFB), Color(0xFFCEF2F0), Color(0xFFD2E4F8)),
        listOf(RadialGlow(Color(0xD6B8EEEA), 0.15f, 0.12f, 0.80f))
    ),
    BgThemePreset(
        "matcha-milk", "Susu Matcha",
        listOf(Color(0xFFF6FAF0), Color(0xFFE3EFD5), Color(0xFFD7E6C8)),
        listOf(RadialGlow(Color(0xD6D0E4BA), 0.18f, 0.12f, 0.82f))
    ),
    BgThemePreset(
        "pistachio", "Pistachio Lembut",
        listOf(Color(0xFFF5FAF2), Color(0xFFE0EED7), Color(0xFFEEE8D6)),
        listOf(RadialGlow(Color(0xD6D4E8C6), 0.82f, 0.16f, 0.82f))
    ),
    BgThemePreset(
        "butter-cream", "Krim Mentega",
        listOf(Color(0xFFFFFDF2), Color(0xFFFBF0C9), Color(0xFFF6E2BE)),
        listOf(RadialGlow(Color(0xDBFEF0BC), 0.50f, 0.06f, 0.85f))
    ),
    BgThemePreset(
        "champagne", "Sampanye Hangat",
        listOf(Color(0xFFFCF7F0), Color(0xFFF1E4D2), Color(0xFFE8D5C2)),
        listOf(RadialGlow(Color(0xDBF6E2C8), 0.85f, 0.10f, 0.85f))
    ),
    BgThemePreset(
        "rainbow-sherbet", "Pastel Pelangi",
        listOf(Color(0xFFFFF3F5), Color(0xFFFDF4E6), Color(0xFFE8F3FC)),
        listOf(
            RadialGlow(Color(0xD1FFCCD6), 0.12f, 0.12f, 0.75f),
            RadialGlow(Color(0xC7FFEAB6), 0.88f, 0.18f, 0.75f),
            RadialGlow(Color(0xD1C4E4FA), 0.50f, 0.92f, 0.80f),
        )
    ),
    BgThemePreset(
        "dreamy-dawn", "Fajar Impian",
        listOf(Color(0xFFFDEBF2), Color(0xFFF9ECD9), Color(0xFFE7E2F9)),
        listOf(RadialGlow(Color(0xD6F8CADE), 0.18f, 0.14f, 0.80f), RadialGlow(Color(0xD6D6CEF6), 0.85f, 0.84f, 0.80f))
    ),
)

fun findBgTheme(id: String): BgThemePreset =
    BG_THEME_PRESETS.firstOrNull { it.id == id } ?: BG_THEME_PRESETS.first()
