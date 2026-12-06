package cz.stumplabs.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Telephony
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Domovská obrazovka: čtyři lidé k zavolání, zprávy, foťák, fotky, aplikace, vytáčení. */
class HomeActivity : Activity() {
    companion object {
        /** Znělka se přehraje jednou po spuštění aplikace (procesu), ne při každém návratu domů. */
        var jinglePlayed = false
        private const val PICK_CONTACT = 41
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var clock: TextView
    private lateinit var date: TextView
    private lateinit var content: LinearLayout
    private var pickSlot = 0
    private var registered = false

    private val tick = object : Runnable {
        override fun run() {
            clock.text = Data.clock()
            date.text = Data.dateLine()
            handler.postDelayed(this, 10_000)
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Pal.init(this)
        applySystemBars(Pal.cardsBg)
        build()
        if (!jinglePlayed && Prefs.jingle(this)) {
            jinglePlayed = true
            startActivity(Intent(this, JingleActivity::class.java))
        }
        jinglePlayed = true
    }

    private fun build() {
        val scroll = ScrollView(this)
        scroll.isFillViewport = true
        scroll.setBackgroundColor(Pal.cardsBg)
        val root = vbox(12)
        root.setPadding(dp(20), dp(24), dp(20), dp(20))
        scroll.addView(root, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        // hlavička: čas a datum (dlouhé podržení = nastavení)
        val head = vbox()
        clock = clockView(48f)
        head.addView(clock)
        date = label(Data.dateLine(), 18f, Pal.text2)
        head.addView(date)
        head.setOnLongClickListener {
            startActivity(Intent(this, SetupActivity::class.java))
            true
        }
        root.addView(head)

        content = vbox(12)
        root.addView(content)

        root.addView(LinearLayout(this), lp(h = 0, weight = 1f))
        root.addView(primaryButton("Vytočit číslo", R.drawable.ic_phone) {
            safeStart(Intent(Intent.ACTION_DIAL))
        })
        setContentView(scroll)
    }

    private fun refresh() {
        content.removeAllViews()
        content.addView(batteryTile(Data.battery(this), big = false))

        if (!Setup.complete(this)) {
            val (outer, inner) = bannerCard(Pal.warnTint, Pal.warnDot)
            inner.addView(label("Dokončete nastavení", 22f, Pal.warnFg, bold = true))
            inner.addView(label("Stump Launcher potřebuje pár oprávnění. Klepněte sem.", 18f, Pal.text))
            pressable(outer, shape(Pal.warnTint, 16))
            outer.clipToOutline = true
            outer.setOnClickListener { startActivity(Intent(this, SetupActivity::class.java)) }
            content.addView(outer)
        }

        content.addView(section("Zavolat"))
        content.addView(gridRow(favoriteTile(0), favoriteTile(1)))
        content.addView(gridRow(favoriteTile(2), favoriteTile(3)))

        content.addView(section("Další"))
        val unread = Data.unreadSmsCount(this)
        content.addView(gridRow(
            appTile("Zprávy", R.drawable.ic_message, unread) { openSms() },
            appTile("Fotoaparát", R.drawable.ic_camera, 0) {
                safeStart(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
            },
        ))
        content.addView(gridRow(
            appTile("Fotky", R.drawable.ic_image, 0) {
                safeStart(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY))
            },
            appTile("Aplikace", R.drawable.ic_grid, 0) {
                startActivity(Intent(this, AppsActivity::class.java))
            },
        ))
    }

    private fun gridRow(a: View, b: View): LinearLayout {
        val row = hbox(12)
        row.gravity = Gravity.NO_GRAVITY
        row.addView(a, lp(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        row.addView(b, lp(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        return row
    }

    private fun favoriteTile(slot: Int): View {
        val p = Prefs.favorite(this, slot)
        val tile = vbox(4)
        tile.gravity = Gravity.CENTER
        tile.setPadding(dp(8), dp(10), dp(8), dp(10))
        if (p == null) {
            pressable(tile, shape(0x00000000, 20, Pal.dashed, 1.5f, dashed = true))
            tile.minimumHeight = dp(112)
            tile.addView(icon(R.drawable.ic_plus, 36, Pal.text2))
            tile.addView(label("Přidat", 20f, Pal.text2, bold = true))
            tile.contentDescription = "Přidat kontakt"
            tile.setOnClickListener { pick(slot) }
            return tile
        }
        pressable(tile, shape(Pal.card, 20, Pal.line))
        tile.minimumHeight = dp(112)
        tile.addView(avatar(p.name, p.photo, 52))
        val n = label(p.name, 22f, Pal.text, bold = true, serif = true)
        n.gravity = Gravity.CENTER
        n.maxLines = 2
        n.ellipsize = android.text.TextUtils.TruncateAt.END
        tile.addView(n)
        tile.contentDescription = "Zavolat: ${p.name}"
        tile.setOnClickListener { callNumber(p.number) }
        tile.setOnLongClickListener {
            AlertDialog.Builder(this)
                .setTitle(p.name)
                .setItems(arrayOf<CharSequence>("Vybrat jiný kontakt", "Odebrat")) { _, which ->
                    if (which == 0) pick(slot) else {
                        Prefs.setFavorite(this, slot, null)
                        refresh()
                    }
                }
                .setNegativeButton("Zrušit", null)
                .show()
            true
        }
        return tile
    }

    private fun appTile(name: String, iconRes: Int, badge: Int, onClick: () -> Unit): View {
        val frame = FrameLayout(this)
        val tile = vbox(4)
        tile.gravity = Gravity.CENTER
        tile.minimumHeight = dp(90)
        tile.setPadding(dp(8), dp(10), dp(8), dp(10))
        pressable(tile, shape(Pal.paper, 16, Pal.border))
        tile.addView(icon(iconRes, 34, Pal.text2))
        tile.addView(label(name, 20f, Pal.text, bold = true))
        tile.contentDescription = if (badge > 0) "$name, ${Data.messages(badge)} nepřečteno" else name
        tile.setOnClickListener { onClick() }
        frame.addView(tile, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        if (badge > 0) {
            val b = label(if (badge > 99) "99+" else badge.toString(), 20f, Pal.accentFg, bold = true)
            b.gravity = Gravity.CENTER
            b.minWidth = dp(32)
            b.setPadding(dp(8), 0, dp(8), 0)
            b.background = shape(Pal.accent, 16)
            val flp = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32))
            flp.gravity = Gravity.TOP or Gravity.END
            flp.topMargin = dp(8)
            flp.rightMargin = dp(10)
            b.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            frame.addView(b, flp)
        }
        return frame
    }

    private fun openSms() {
        val pkg = Telephony.Sms.getDefaultSmsPackage(this)
        val i = if (pkg != null) packageManager.getLaunchIntentForPackage(pkg) else null
        if (i != null) safeStart(i)
        else safeStart(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING))
    }

    private fun pick(slot: Int) {
        pickSlot = slot
        val i = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
        try {
            startActivityForResult(i, PICK_CONTACT)
        } catch (e: Exception) {
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != PICK_CONTACT || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try {
            contentResolver.query(
                uri,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI,
                ),
                null, null, null,
            )?.use { c ->
                if (c.moveToFirst()) {
                    val number = c.getString(1) ?: ""
                    val name = c.getString(0) ?: Data.prettyNumber(number)
                    Prefs.setFavorite(this, pickSlot, Person(name, number, c.getString(2)))
                }
            }
        } catch (e: Exception) {
        }
        refresh()
    }

    override fun onResume() {
        super.onResume()
        refresh()
        handler.post(tick)
        if (!registered) {
            registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            registered = true
        }
        LockService.ensure(this)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick)
        if (registered) {
            try { unregisterReceiver(batteryReceiver) } catch (e: Exception) {}
            registered = false
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // domovská obrazovka se tlačítkem Zpět nezavírá
    }
}
