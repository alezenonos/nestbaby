package com.alezenonos.nestbaby.ui.theme

import androidx.compose.ui.graphics.Color

/** A tinted background and its foreground, one pair per kind of entry, and the [strong] fill of what stands out. */
data class Tint(
    val background: Color,
    val foreground: Color,
    val strong: Color = foreground,
)

/** Every colour of one look of the app. The screens read them by name, such as [Paper] and [Muted]. */
internal interface Palette {
    val dark: Boolean

    /** Behind every screen. */
    val paper: Color

    /** Cards and the tab bar. */
    val card: Color

    /** Main text. */
    val ink: Color

    /** Secondary text. */
    val muted: Color

    /** Card borders and dividers. */
    val line: Color

    /** Borders of fields, and switches that are off. */
    val edge: Color

    /** Filled buttons, the + button and the running feed, with [onTeal] on them. */
    val teal: Color
    val onTeal: Color

    /** Links, text buttons, switches and the growth line. */
    val accent: Color

    /** Words on a tint's strong fill, as on the next breastfeeding side. */
    val onStrong: Color
    val feed: Tint
    val nappy: Tint
    val health: Tint
    val memory: Tint
    val birthday: Tint
    val christmas: Tint
    val easter: Tint
    val summer: Tint

    val festive get() = listOf(birthday, christmas, easter, summer)
}

/** The warm light look of the designs. Also what is printed. */
internal object LightPalette : Palette {
    override val dark = false
    override val paper = Color(0xFFFAF7F2)
    override val card = Color.White
    override val ink = Color(0xFF1E2430)
    override val muted = Color(0xFF5B6270)
    override val line = Color(0xFFE7E1D8)
    override val edge = Color(0xFFE7E1D8)
    override val teal = Color(0xFF2E6F6A)
    override val onTeal = Color.White
    override val accent = Color(0xFF2E6F6A)
    override val onStrong = Color.White
    override val feed = Tint(Color(0xFFE3EFEE), Color(0xFF245B57))
    override val nappy = Tint(Color(0xFFFCEFD9), Color(0xFF7A4F00))
    override val health = Tint(Color(0xFFFBE6E2), Color(0xFF9A3626))
    override val memory = Tint(Color(0xFFECE7F6), Color(0xFF553A90))
    override val birthday = Tint(Color(0xFFF1ECFA), Color(0xFF553A90))
    override val christmas = Tint(Color(0xFFEEF3EC), Color(0xFF24574A))
    override val easter = Tint(Color(0xFFFBEEE8), Color(0xFF96281B))
    override val summer = Tint(Color(0xFFE6F3F6), Color(0xFF1D5C70))
}

/** The dim, warm look for the night. */
internal object DarkPalette : Palette {
    override val dark = true
    override val paper = Color(0xFF14120F)
    override val card = Color(0xFF26211B)
    override val ink = Color(0xFFDCCFBD)
    override val muted = Color(0xFFB3A695)
    override val line = Color(0xFF3A332A)
    override val edge = Color(0xFF756A5C)
    override val teal = Color(0xFF1F4F4B)
    override val onTeal = Color(0xFFE3EFEE)
    override val accent = Color(0xFF8FD0C8)
    override val onStrong = Color(0xFFE3EFEE)
    override val feed = Tint(Color(0xFF1D3633), Color(0xFF9FD6CF), Color(0xFF27605B))
    override val nappy = Tint(Color(0xFF3D2F16), Color(0xFFE6BD7C), Color(0xFF6E4700))
    override val health = Tint(Color(0xFF43271F), Color(0xFFEBA898), Color(0xFF8A3A2B))
    override val memory = Tint(Color(0xFF322A47), Color(0xFFC5B5EA), Color(0xFF5B4593))
    override val birthday = Tint(Color(0xFF2D2640), Color(0xFFC5B5EA), Color(0xFF5B4593))
    override val christmas = Tint(Color(0xFF20312A), Color(0xFF9CCDB8), Color(0xFF275746))
    override val easter = Tint(Color(0xFF3B241E), Color(0xFFEBA898), Color(0xFF8A3A2B))
    override val summer = Tint(Color(0xFF1A313A), Color(0xFF96CBDB), Color(0xFF25586B))
}
