package cz.stumplabs.launcher

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch

/** Co všechno musí být povolené, aby launcher a zamknutá obrazovka fungovaly. */
object Setup {
    fun runtimePerms(): Array<String> {
        val l = arrayListOf(
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.READ_SMS,
            Manifest.permission.CALL_PHONE,
        )
        if (Build.VERSION.SDK_INT >= 33) l.add(Manifest.permission.POST_NOTIFICATIONS)
        return l.toTypedArray()
    }

    fun permsOk(ctx: Context) = runtimePerms().all { Data.has(ctx, it) }
    fun overlayOk(ctx: Context) = Settings.canDrawOverlays(ctx)
    fun batteryOk(ctx: Context) = (ctx.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(ctx.packageName)

    fun homeOk(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = ctx.getSystemService(RoleManager::class.java)
            return rm != null && rm.isRoleHeld(RoleManager.ROLE_HOME)
        }
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val r = ctx.packageManager.resolveActivity(i, 0)
        return r?.activityInfo?.packageName == ctx.packageName
    }

    fun complete(ctx: Context) = permsOk(ctx) && overlayOk(ctx) && homeOk(ctx)
}

class SetupActivity : Activity() {
    private lateinit var list: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Pal.init(this)
        applySystemBars(Pal.canvas)
        val scroll = ScrollView(this)
        scroll.setBackgroundColor(Pal.canvas)
        val root = vbox(12)
        root.setPadding(dp(20), dp(24), dp(20), dp(24))
        scroll.addView(root, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        val back = secondaryButton("Zpět", R.drawable.ic_arrow_left) { finish() }
        val blp = lp(ViewGroup.LayoutParams.WRAP_CONTENT)
        blp.gravity = Gravity.START
        root.addView(back, blp)
        root.addView(label("Nastavení", 32f, Pal.text, bold = true))
        list = vbox(12)
        root.addView(list)
        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        render()
        LockService.ensure(this)
    }

    private fun render() {
        list.removeAllViews()
        list.addView(section("Oprávnění"))
        list.addView(step("Kontakty, hovory a zprávy", "Aby šlo ukázat, kdo volal a co přišlo.", Setup.permsOk(this), "Povolit") {
            requestPermissions(Setup.runtimePerms(), 7)
        })
        list.addView(step("Zobrazení přes jiné aplikace", "Aby se po rozsvícení ukázala velká zamknutá obrazovka.", Setup.overlayOk(this), "Otevřít") {
            safeStart(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        })
        list.addView(step("Neuspávat aplikaci", "Aby ji systém kvůli baterii nevypínal.", Setup.batteryOk(this), "Povolit") { askBattery() })
        list.addView(step("Výchozí domovská obrazovka", "Tlačítko Domů otevře Stump Launcher.", Setup.homeOk(this), "Nastavit") { askHome() })

        list.addView(section("Chování"))
        list.addView(toggle("Velká zamknutá obrazovka", Prefs.lockEnabled(this)) {
            Prefs.setLockEnabled(this, it)
            LockService.ensure(this)
        })
        list.addView(toggle("Znělka při spuštění", Prefs.jingle(this)) { Prefs.setJingle(this, it) })

        val scales = floatArrayOf(0.8f, 0.9f, 1.0f)
        val names = arrayOf("Malé", "Střední", "Velké")
        val si = scales.indexOfFirst { Math.abs(it - Pal.scale) < 0.01f }.coerceAtLeast(0)
        list.addView(secondaryButton("Velikost písma: " + names[si], R.drawable.ic_edit) {
            Prefs.setTextScale(this, scales[(si + 1) % scales.size])
            Pal.init(this)
            render()
        })

        val options = intArrayOf(30, 60, 120, 300)
        val cur = Prefs.keepOnSec(this)
        val keep = secondaryButton("Displej svítí: " + secondsText(cur), R.drawable.ic_lock) {
            val next = options[(options.indexOf(cur) + 1) % options.size]
            Prefs.setKeepOnSec(this, next)
            render()
        }
        list.addView(keep)
        list.addView(secondaryButton("Přehrát znělku", R.drawable.ic_play) {
            startActivity(Intent(this, JingleActivity::class.java))
        })
        list.addView(label("Stump Launcher " + versionName() + " · Stump Labs", 16f, Pal.text2).apply { gravity = Gravity.CENTER }, lp().top(dp(8)))
    }

    private fun secondsText(s: Int) = if (s < 60) "$s s" else "${s / 60} min"

    private fun versionName(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: ""
    } catch (e: Exception) { "" }

    private fun step(title: String, hint: String, ok: Boolean, action: String, onClick: () -> Unit): LinearLayout {
        val card = vbox(8)
        card.setPadding(dp(16), dp(14), dp(16), dp(16))
        card.background = shape(Pal.card, 16, Pal.line)
        val head = hbox(10)
        head.addView(label(title, 21f, Pal.text, bold = true), lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val chip = label(if (ok) "Hotovo" else "Chybí", 17f, if (ok) Pal.okFg else Pal.warnFg, bold = true)
        chip.setPadding(dp(10), dp(2), dp(10), dp(2))
        chip.background = shape(if (ok) Pal.mix(Pal.okDot, Pal.paper, if (Pal.dark) 0.25f else 0.14f) else Pal.warnTint, 10)
        head.addView(chip)
        card.addView(head)
        card.addView(label(hint, 18f, Pal.text2))
        if (!ok) card.addView(primaryButton(action, R.drawable.ic_check_circle, onClick))
        return card
    }

    @SuppressLint("UseSwitchCompatOrMaterialCode")
    private fun toggle(title: String, value: Boolean, onChange: (Boolean) -> Unit): LinearLayout {
        val row = hbox(12)
        row.minimumHeight = dp(64)
        row.setPadding(dp(16), dp(8), dp(12), dp(8))
        row.background = shape(Pal.card, 16, Pal.line)
        val sw = Switch(this)
        sw.isChecked = value
        sw.scaleX = 1.3f
        sw.scaleY = 1.3f
        sw.setOnCheckedChangeListener { _, v -> onChange(v) }
        row.addView(label(title, 21f, Pal.text, bold = true), lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(sw)
        row.setOnClickListener { sw.toggle() }
        return row
    }

    @SuppressLint("BatteryLife")
    private fun askBattery() {
        safeStart(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
    }

    private fun askHome() {
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
                try {
                    startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), 8)
                    return
                } catch (e: Exception) {
                }
            }
        }
        safeStart(Intent(Settings.ACTION_HOME_SETTINGS))
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        render()
    }
}
