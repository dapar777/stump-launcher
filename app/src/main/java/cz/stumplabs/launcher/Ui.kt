package cz.stumplabs.launcher

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Barvy podle manuálu solarqt (Solarized, světlé a tmavé téma).
 * Hodnoty jsou převzaté z solarqt/theme.py (Tokens LIGHT / DARK, semantic_fg, tinty = mix(dot, paper, tint)).
 */
object Pal {
    var dark = false

    /** Měřítko všech textů (nastavení Velikost písma). */
    var scale = 0.9f

    fun init(ctx: Context) {
        scale = Prefs.textScale(ctx)
        dark = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
    }

    private fun c(light: Long, darkV: Long): Int = (if (dark) darkV else light).toInt()

    val canvas get() = c(0xFFFDF6E3, 0xFF002B36)
    val cardsBg get() = c(0xFFF3ECD6, 0xFF002B36)
    val paper get() = c(0xFFFFFDF6, 0xFF0B3A47)
    val card get() = c(0xFFFDF6E3, 0xFF0B3A47)
    val line get() = c(0xFFE6DFC8, 0xFF12505F)
    val border get() = c(0xFFD9D2BB, 0xFF12505F)
    val dashed get() = c(0xFFC9C1A6, 0xFF1F5F6E)
    val text get() = c(0xFF073642, 0xFFEEE8D5)
    val text2 get() = c(0xFF586E75, 0xFF93A1A1)
    val muted get() = c(0xFF93A1A1, 0xFF657B83)
    val accent get() = 0xFFCB4B16.toInt()
    val accentFg get() = 0xFFFDF6E3.toInt()
    val ripple get() = c(0x22073642, 0x33EEE8D5)

    // sémantické druhy: tečka (sytá), text (čitelný), podbarvení
    val warnDot get() = 0xFFB58900.toInt()
    val warnFg get() = c(0xFF8A6800, 0xFFE0B23A)
    val warnTint get() = c(0xFFF5EDD4, 0xFF364E35)
    val infoDot get() = 0xFF268BD2.toInt()
    val infoFg get() = c(0xFF1C6FA8, 0xFF6CB6EA)
    val infoTint get() = c(0xFFE1EDF1, 0xFF124E6A)
    val okDot get() = 0xFF859900.toInt()
    val okFg get() = c(0xFF667500, 0xFFB5C94A)
    val badDot get() = 0xFFDC322F.toInt()
    val badFg get() = c(0xFFB8221F, 0xFFF0645F)

    private val AVATAR = longArrayOf(0xFF268BD2, 0xFF2AA198, 0xFF859900, 0xFFB58900, 0xFFCB4B16, 0xFFD33682, 0xFF6C71C4)

    /** Avatar: barva odvozená ze jména (stejně jako solarqt Avatar) – (pozadí, text). */
    fun avatar(name: String): Pair<Int, Int> {
        val base = AVATAR[name.sumOf { it.code } % AVATAR.size].toInt()
        return Pair(mix(base, paper, 0.35f), mix(base, text, 0.6f))
    }

    fun mix(a: Int, b: Int, t: Float): Int {
        val r = Color.red(a) * t + Color.red(b) * (1 - t)
        val g = Color.green(a) * t + Color.green(b) * (1 - t)
        val bl = Color.blue(a) * t + Color.blue(b) * (1 - t)
        return Color.rgb(Math.round(r), Math.round(g), Math.round(bl))
    }
}

val SERIF: Typeface = Typeface.create("serif", Typeface.NORMAL)
val SERIF_BOLD: Typeface = Typeface.create("serif", Typeface.BOLD)

fun Context.dp(v: Float): Int = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()
fun Context.dp(v: Int): Int = dp(v.toFloat())

fun Activity.applySystemBars(color: Int) {
    window.statusBarColor = color
    window.navigationBarColor = color
    var flags = window.decorView.systemUiVisibility
    flags = if (Pal.dark) {
        flags and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv() and View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR.inv()
    } else {
        flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
    }
    window.decorView.systemUiVisibility = flags
}

fun Context.label(
    text: CharSequence,
    sp: Float,
    color: Int = Pal.text,
    bold: Boolean = false,
    serif: Boolean = false,
): TextView {
    val tv = TextView(this)
    tv.text = text
    tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp * Pal.scale)
    tv.setTextColor(color)
    tv.typeface = when {
        serif && bold -> SERIF_BOLD
        serif -> SERIF
        bold -> Typeface.DEFAULT_BOLD
        else -> Typeface.DEFAULT
    }
    tv.setLineSpacing(0f, 1.1f)
    return tv
}

/** Nadpis sekce: verzálky, tučné, text2 (manuál: SectionLabel, zde v text2 kvůli kontrastu). */
fun Context.section(text: String): TextView {
    val tv = label(text.uppercase(), 15f, Pal.text2, bold = true)
    tv.letterSpacing = 0.06f
    tv.setPadding(0, dp(4), 0, 0)
    return tv
}

fun Context.shape(fill: Int, radiusDp: Int, stroke: Int? = null, strokeDp: Float = 1.5f, dashed: Boolean = false): GradientDrawable {
    val g = GradientDrawable()
    g.setColor(fill)
    g.cornerRadius = dp(radiusDp).toFloat()
    if (stroke != null) {
        if (dashed) g.setStroke(dp(strokeDp), stroke, dp(8).toFloat(), dp(6).toFloat())
        else g.setStroke(dp(strokeDp), stroke)
    }
    return g
}

fun Context.pressable(v: View, bg: GradientDrawable) {
    v.background = RippleDrawable(ColorStateList.valueOf(Pal.ripple), bg, null)
    v.isClickable = true
    v.isFocusable = true
}

fun Context.icon(res: Int, sizeDp: Int, color: Int): ImageView {
    val iv = ImageView(this)
    iv.setImageResource(res)
    iv.imageTintList = ColorStateList.valueOf(color)
    iv.layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
    iv.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    return iv
}

fun lp(w: Int = ViewGroup.LayoutParams.MATCH_PARENT, h: Int = ViewGroup.LayoutParams.WRAP_CONTENT, weight: Float = 0f): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(w, h, weight)

fun LinearLayout.LayoutParams.top(px: Int): LinearLayout.LayoutParams { topMargin = px; return this }

fun Context.vbox(gapDp: Int = 0): LinearLayout {
    val l = LinearLayout(this)
    l.orientation = LinearLayout.VERTICAL
    if (gapDp > 0) {
        l.showDividers = LinearLayout.SHOW_DIVIDER_MIDDLE
        val d = GradientDrawable()
        d.setSize(1, dp(gapDp))
        d.setColor(Color.TRANSPARENT)
        l.dividerDrawable = d
    }
    return l
}

fun Context.hbox(gapDp: Int = 0): LinearLayout {
    val l = LinearLayout(this)
    l.orientation = LinearLayout.HORIZONTAL
    l.gravity = Gravity.CENTER_VERTICAL
    if (gapDp > 0) {
        l.showDividers = LinearLayout.SHOW_DIVIDER_MIDDLE
        val d = GradientDrawable()
        d.setSize(dp(gapDp), 1)
        d.setColor(Color.TRANSPARENT)
        l.dividerDrawable = d
    }
    return l
}

/** Hlavní (oranžové) tlačítko – na obrazovce jen jedno. */
fun Context.primaryButton(text: String, iconRes: Int, onClick: () -> Unit): LinearLayout {
    val b = hbox(12)
    b.gravity = Gravity.CENTER
    b.minimumHeight = dp(64)
    b.setPadding(dp(20), dp(8), dp(20), dp(8))
    pressable(b, shape(Pal.accent, 16))
    b.addView(icon(iconRes, 28, Pal.accentFg))
    val t = label(text, 24f, Pal.accentFg, bold = true)
    b.addView(t)
    b.contentDescription = text
    b.setOnClickListener { onClick() }
    return b
}

/** Vedlejší tlačítko: papír, okraj border. */
fun Context.secondaryButton(text: String, iconRes: Int, onClick: () -> Unit): LinearLayout {
    val b = hbox(12)
    b.gravity = Gravity.CENTER
    b.minimumHeight = dp(60)
    b.setPadding(dp(20), dp(8), dp(20), dp(8))
    pressable(b, shape(Pal.paper, 16, Pal.border))
    b.addView(icon(iconRes, 26, Pal.text2))
    b.addView(label(text, 22f, Pal.text, bold = true))
    b.contentDescription = text
    b.setOnClickListener { onClick() }
    return b
}

/** Karta s barevným pruhem vlevo (manuál: Banner – podbarvení druhu + 4px pruh, zde 6dp). */
fun Context.bannerCard(tint: Int, dot: Int): Pair<LinearLayout, LinearLayout> {
    val outer = hbox()
    outer.gravity = Gravity.NO_GRAVITY
    outer.background = shape(tint, 16)
    outer.clipToOutline = true
    val stripe = View(this)
    stripe.setBackgroundColor(dot)
    outer.addView(stripe, LinearLayout.LayoutParams(dp(6), ViewGroup.LayoutParams.MATCH_PARENT))
    val inner = vbox(10)
    inner.setPadding(dp(14), dp(14), dp(16), dp(16))
    outer.addView(inner, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
    return Pair(outer, inner)
}

/** Kulatý avatar: fotka kontaktu, jinak iniciály v barvě odvozené ze jména. */
fun Context.avatar(name: String, photo: String?, sizeDp: Int): View {
    val f = FrameLayout(this)
    f.layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
    val (bg, fg) = Pal.avatar(name)
    val circle = GradientDrawable()
    circle.shape = GradientDrawable.OVAL
    circle.setColor(bg)
    f.background = circle
    f.outlineProvider = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            outline.setOval(0, 0, view.width, view.height)
        }
    }
    f.clipToOutline = true
    var shown = false
    if (!photo.isNullOrEmpty()) {
        try {
            val iv = ImageView(this)
            iv.scaleType = ImageView.ScaleType.CENTER_CROP
            iv.setImageURI(Uri.parse(photo))
            if (iv.drawable != null) {
                f.addView(iv, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                shown = true
            }
        } catch (e: Exception) {
        }
    }
    if (!shown) {
        val t = label(initials(name), sizeDp * 0.42f, fg, bold = true)
        t.gravity = Gravity.CENTER
        t.includeFontPadding = false
        f.addView(t, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }
    f.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    return f
}

fun initials(name: String): String {
    val parts = name.split(" ").filter { it.isNotBlank() && it[0].isLetterOrDigit() }
    if (parts.isEmpty()) return "?"
    return parts.take(1).joinToString("") { it.substring(0, 1).uppercase() }
}

fun TextView.oneLine(): TextView {
    maxLines = 1
    ellipsize = TextUtils.TruncateAt.END
    return this
}
