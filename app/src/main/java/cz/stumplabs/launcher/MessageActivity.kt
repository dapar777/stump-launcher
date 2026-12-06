package cz.stumplabs.launcher

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView

/** Přečtení zprávy velkým písmem (jde i přes zamknutou obrazovku). */
class MessageActivity : Activity() {
    companion object {
        const val EXTRA_ADDRESS = "address"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Pal.init(this)
        setShowWhenLocked(true)
        applySystemBars(Pal.canvas)

        val address = intent.getStringExtra(EXTRA_ADDRESS) ?: ""
        val person = Data.lookup(this, address)
        val msgs = Data.messagesFrom(this, address)
        // co si tu přečte, se už na zamknuté obrazovce znovu neukáže
        Prefs.addSeen(this, "seenSms", msgs.filter { it.unread }.map { it.id })

        val scroll = ScrollView(this)
        scroll.isFillViewport = true
        scroll.setBackgroundColor(Pal.canvas)
        val root = vbox(12)
        root.setPadding(dp(20), dp(24), dp(20), dp(20))
        scroll.addView(root, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val back = secondaryButton("Zpět", R.drawable.ic_arrow_left) { finish() }
        val blp = lp(ViewGroup.LayoutParams.WRAP_CONTENT)
        blp.gravity = Gravity.START
        root.addView(back, blp)

        val who = hbox(14)
        who.addView(avatar(person.name, person.photo, 56))
        val col = vbox()
        col.addView(label(person.name, 32f, Pal.text, bold = true, serif = true).oneLine())
        if (msgs.isNotEmpty()) col.addView(label("zpráva · " + Data.whenText(msgs[0].time), 18f, Pal.text2))
        who.addView(col, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(who)

        if (msgs.isEmpty()) {
            root.addView(label("Zprávu se nepodařilo načíst.", 22f, Pal.text2))
        } else {
            val bubble = vbox()
            bubble.setPadding(dp(18), dp(16), dp(18), dp(18))
            bubble.background = shape(Pal.paper, 20, Pal.line)
            val t = label(msgs[0].body, 28f, Pal.text, serif = true)
            t.setLineSpacing(0f, 1.25f)
            t.setTextIsSelectable(false)
            bubble.addView(t)
            root.addView(bubble)

            if (msgs.size > 1) {
                root.addView(section("Dřívější"))
                for (m in msgs.drop(1).take(4)) {
                    val b = vbox(2)
                    b.setPadding(dp(18), dp(12), dp(18), dp(14))
                    b.background = shape(0x00000000, 20, Pal.line)
                    b.addView(label(m.body, 22f, Pal.text, serif = true))
                    b.addView(label(Data.whenText(m.time), 18f, Pal.text2))
                    root.addView(b)
                }
            }
        }

        root.addView(LinearLayout(this), lp(h = 0, weight = 1f))
        if (address.isNotBlank()) {
            root.addView(primaryButton("Zavolat zpět", R.drawable.ic_phone) {
                unlockThen { callNumber(address); finish() }
            })
            root.addView(secondaryButton("Napsat odpověď", R.drawable.ic_edit) {
                unlockThen {
                    safeStart(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(address))))
                    finish()
                }
            })
        }
        setContentView(scroll)
    }
}
