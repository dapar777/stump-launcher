package cz.stumplabs.launcher

import android.app.Activity
import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** Barvy baterie podle stavu: (tečka/ikona, text). */
fun batteryColors(b: Battery): Pair<Int, Int> = when {
    b.percent >= 50 || b.charging -> Pair(Pal.okDot, Pal.okFg)
    b.percent >= 20 -> Pair(Pal.warnDot, Pal.warnFg)
    else -> Pair(Pal.badDot, Pal.badFg)
}

/** Dlaždice baterie: velké patkové číslo v barvě stavu (manuál: StatTile). */
fun Context.batteryTile(b: Battery, big: Boolean): LinearLayout {
    val row = hbox(12)
    row.setPadding(dp(16), dp(10), dp(16), dp(10))
    row.background = shape(Pal.card, 20, Pal.line)
    val (dot, fg) = batteryColors(b)
    row.addView(icon(if (b.charging) R.drawable.ic_battery_charge else R.drawable.ic_battery, if (big) 40 else 30, dot))
    val num = label("${b.percent} %", if (big) 44f else 30f, fg, bold = true, serif = true)
    num.includeFontPadding = false
    row.addView(num)
    val spacer = View(this)
    row.addView(spacer, lp(0, 1, 1f))
    if (b.charging) {
        val chip = hbox(8)
        chip.setPadding(dp(10), dp(4), dp(12), dp(4))
        chip.background = shape(Pal.infoTint, 12)
        val d = View(this)
        val circle = shape(Pal.infoDot, 5)
        d.background = circle
        chip.addView(d, LinearLayout.LayoutParams(dp(10), dp(10)))
        chip.addView(label("Nabíjí se", 18f, Pal.infoFg, bold = true))
        row.addView(chip)
    } else if (big) {
        row.addView(label("Baterie", 20f, Pal.text2))
    }
    row.contentDescription = "Baterie ${b.percent} procent" + if (b.charging) ", nabíjí se" else ""
    return row
}

fun Context.clockView(sp: Float): TextView {
    val t = label(Data.clock(), sp, Pal.text, serif = true)
    t.typeface = Typeface.create("serif", Typeface.NORMAL)
    t.includeFontPadding = false
    t.maxLines = 1
    return t
}

/** Zavolá číslo; když chybí oprávnění, otevře aspoň vytáčení. */
fun Context.callNumber(number: String) {
    val uri = Uri.parse("tel:" + Uri.encode(number))
    val canCall = Data.has(this, android.Manifest.permission.CALL_PHONE)
    val i = Intent(if (canCall) Intent.ACTION_CALL else Intent.ACTION_DIAL, uri)
    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        startActivity(i)
    } catch (e: Exception) {
        Toast.makeText(this, "Nepodařilo se zavolat", Toast.LENGTH_LONG).show()
    }
}

fun Context.safeStart(i: Intent, fail: String = "Aplikaci se nepodařilo otevřít") {
    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        startActivity(i)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(this, fail, Toast.LENGTH_LONG).show()
    } catch (e: SecurityException) {
        Toast.makeText(this, fail, Toast.LENGTH_LONG).show()
    }
}

/** Odemkne (u zámku přejetím hned, u PINu se zeptá) a pak provede akci. */
fun Activity.unlockThen(action: () -> Unit) {
    val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
    if (!km.isKeyguardLocked) {
        action()
        return
    }
    km.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
        override fun onDismissSucceeded() {
            action()
        }
    })
}

fun Context.emptyBox(title: String, hint: String): LinearLayout {
    val box = vbox(8)
    box.gravity = Gravity.CENTER_HORIZONTAL
    box.setPadding(dp(20), dp(28), dp(20), dp(28))
    box.background = shape(0x00000000, 20, Pal.dashed, 1.5f, dashed = true)
    box.addView(icon(R.drawable.ic_check_circle, 56, Pal.muted))
    val t = label(title, 26f, Pal.text, bold = true)
    t.gravity = Gravity.CENTER
    box.addView(t)
    val h = label(hint, 20f, Pal.text2)
    h.gravity = Gravity.CENTER
    box.addView(h)
    return box
}

fun isAtLeast(api: Int) = Build.VERSION.SDK_INT >= api
