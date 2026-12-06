package cz.stumplabs.launcher

import android.app.Activity
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PorterDuff
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Vlastní zamknutá obrazovka: ukáže se přes systémový zámek po rozsvícení displeje.
 * Velké hodiny, baterie, zmeškané hovory a nové zprávy, decentní logo Stump Labs.
 */
class LockActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var clock: TextView
    private lateinit var date: TextView
    private lateinit var batteryHolder: LinearLayout
    private lateinit var events: LinearLayout
    private var registered = false

    private val tick = object : Runnable {
        override fun run() {
            clock.text = Data.clock()
            date.text = Data.dateLine()
            handler.postDelayed(this, 10_000)
        }
    }

    // po určité době bez dotyku přestane displej držet rozsvícený
    private val release = Runnable { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = showBattery()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Pal.init(this)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        applySystemBars(Pal.canvas)
        build()
    }

    private fun build() {
        val scroll = ScrollView(this)
        scroll.isFillViewport = true
        scroll.setBackgroundColor(Pal.canvas)

        val root = vbox(12)
        root.setPadding(dp(20), dp(28), dp(20), dp(16))
        scroll.addView(root, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val head = vbox()
        head.gravity = Gravity.CENTER_HORIZONTAL
        date = label(Data.dateLine(), 22f, Pal.text2)
        date.gravity = Gravity.CENTER
        head.addView(date)
        clock = clockView(96f)
        clock.gravity = Gravity.CENTER
        clock.setAutoSizeTextTypeUniformWithConfiguration((44 * Pal.scale).toInt(), (96 * Pal.scale).toInt(), 2, TypedValue.COMPLEX_UNIT_SP)
        head.addView(clock, lp(h = dp(112 * Pal.scale)))
        root.addView(head)

        batteryHolder = vbox()
        root.addView(batteryHolder)

        events = vbox(12)
        root.addView(events)

        // pružná mezera, aby tlačítko a logo byly dole
        root.addView(LinearLayout(this), lp(h = 0, weight = 1f))

        root.addView(secondaryButton("Odemknout", R.drawable.ic_lock) {
            unlockThen { goHome() }
        })

        val logo = ImageView(this)
        logo.setImageResource(R.drawable.stump_logo)
        logo.setColorFilter(Pal.text2, PorterDuff.Mode.SRC_IN)
        logo.alpha = 0.55f
        logo.adjustViewBounds = true
        logo.contentDescription = "Stump Labs"
        val llp = LinearLayout.LayoutParams(dp(150), ViewGroup.LayoutParams.WRAP_CONTENT)
        llp.gravity = Gravity.CENTER_HORIZONTAL
        llp.topMargin = dp(10)
        root.addView(logo, llp)

        setContentView(scroll)
    }

    private fun showBattery() {
        batteryHolder.removeAllViews()
        batteryHolder.addView(batteryTile(Data.battery(this), big = true))
    }

    private fun showEvents() {
        events.removeAllViews()
        val missed = Data.missedCalls(this)
        val unread = Data.unreadSms(this)
        if (missed.isEmpty() && unread.isEmpty()) {
            events.addView(emptyBox("Nic jste nezmeškala", "Žádné hovory ani zprávy."), lp().top(dp(16)))
            return
        }
        events.addView(section("Čeká na vás"))
        for (m in missed.take(2)) events.addView(missedCard(m))
        for (u in unread.take(3)) events.addView(messageCard(u))
        val more = (missed.size - 2).coerceAtLeast(0) + (unread.size - 3).coerceAtLeast(0)
        if (more > 0) events.addView(label("a další ($more) po odemknutí", 18f, Pal.text2))
    }

    private fun missedCard(m: Missed): LinearLayout {
        val (outer, inner) = bannerCard(Pal.warnTint, Pal.warnDot)
        val head = hbox(10)
        head.addView(icon(R.drawable.ic_phone_missed, 30, Pal.warnDot))
        head.addView(label("Zmeškaný hovor", 24f, Pal.warnFg, bold = true))
        inner.addView(head)

        val who = hbox(14)
        who.addView(avatar(m.person.name, m.person.photo, 56))
        val col = vbox()
        col.addView(label(m.person.name, 30f, Pal.text, bold = true, serif = true).oneLine())
        val detail = Data.whenText(m.lastTime) + if (m.count > 1) " · " + Data.calls(m.count) else ""
        col.addView(label(detail, 20f, Pal.text))
        who.addView(col, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        inner.addView(who)

        if (m.person.number.isNotBlank()) {
            inner.addView(primaryButton("Zavolat zpět", R.drawable.ic_phone) {
                Prefs.addSeen(this, "seenCalls", m.ids)
                unlockThen { callNumber(m.person.number); finish() }
            })
        }
        outer.contentDescription = "Zmeškaný hovor, ${m.person.name}, ${Data.whenText(m.lastTime)}"
        return outer
    }

    private fun messageCard(u: Unread): LinearLayout {
        val (outer, inner) = bannerCard(Pal.infoTint, Pal.infoDot)
        inner.setPadding(dp(14), dp(12), dp(10), dp(12))
        val row = hbox(12)
        row.addView(icon(R.drawable.ic_message, 30, Pal.infoDot))
        val col = vbox()
        val title = "Nová zpráva · " + u.person.name + if (u.count > 1) " (${u.count})" else ""
        col.addView(label(title, 20f, Pal.infoFg, bold = true).oneLine())
        col.addView(label(u.lastBody.replace('\n', ' '), 22f, Pal.text, serif = true).oneLine())
        row.addView(col, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(icon(R.drawable.ic_chevron_right, 28, Pal.text2))
        inner.addView(row)
        outer.minimumHeight = dp(84)
        pressable(outer, shape(Pal.infoTint, 16))
        outer.clipToOutline = true
        outer.contentDescription = "Nová zpráva od ${u.person.name}: ${u.lastBody}"
        outer.setOnClickListener {
            val i = Intent(this, MessageActivity::class.java)
            i.putExtra(MessageActivity.EXTRA_ADDRESS, u.address)
            startActivity(i)
        }
        return outer
    }

    private fun goHome() {
        val i = Intent(this, HomeActivity::class.java)
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        startActivity(i)
        finish()
    }

    private fun keepOn() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        handler.removeCallbacks(release)
        handler.postDelayed(release, Prefs.keepOnSec(this) * 1000L)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.action == MotionEvent.ACTION_DOWN) keepOn()
        return super.dispatchTouchEvent(ev)
    }

    override fun onResume() {
        super.onResume()
        val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        if (!km.isKeyguardLocked) {
            // telefon už je odemčený jinak – zámek není potřeba
            finish()
            return
        }
        showBattery()
        showEvents()
        handler.post(tick)
        keepOn()
        if (!registered) {
            registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            registered = true
        }
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick)
        handler.removeCallbacks(release)
        if (registered) {
            try { unregisterReceiver(batteryReceiver) } catch (e: Exception) {}
            registered = false
        }
    }

    override fun onStop() {
        super.onStop()
        val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        if (!km.isKeyguardLocked) finish()
    }
}
