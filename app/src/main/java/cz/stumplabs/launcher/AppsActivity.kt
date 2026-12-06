package cz.stumplabs.launcher

import android.app.Activity
import android.content.Intent
import android.content.pm.ResolveInfo
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView

/** Seznam všech aplikací velkým písmem. */
class AppsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Pal.init(this)
        applySystemBars(Pal.canvas)

        val scroll = ScrollView(this)
        scroll.setBackgroundColor(Pal.canvas)
        val root = vbox(10)
        root.setPadding(dp(20), dp(24), dp(20), dp(24))
        scroll.addView(root, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val back = secondaryButton("Zpět", R.drawable.ic_arrow_left) { finish() }
        val blp = lp(ViewGroup.LayoutParams.WRAP_CONTENT)
        blp.gravity = Gravity.START
        root.addView(back, blp)
        root.addView(label("Aplikace", 32f, Pal.text, bold = true))

        val main = Intent(Intent.ACTION_MAIN)
        main.addCategory(Intent.CATEGORY_LAUNCHER)
        val apps: List<ResolveInfo> = packageManager.queryIntentActivities(main, 0)
            .filter { it.activityInfo.packageName != packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase(CZ) }

        for (ri in apps) {
            val row = hbox(16)
            row.minimumHeight = dp(72)
            row.setPadding(dp(14), dp(8), dp(14), dp(8))
            pressable(row, shape(Pal.paper, 16, Pal.line))
            val iv = ImageView(this)
            iv.setImageDrawable(ri.loadIcon(packageManager))
            row.addView(iv, LinearLayout.LayoutParams(dp(48), dp(48)))
            val name = ri.loadLabel(packageManager).toString()
            row.addView(label(name, 22f, Pal.text).oneLine(), lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.contentDescription = name
            row.setOnClickListener {
                val i = Intent(Intent.ACTION_MAIN)
                i.addCategory(Intent.CATEGORY_LAUNCHER)
                i.setClassName(ri.activityInfo.packageName, ri.activityInfo.name)
                i.addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                safeStart(i)
            }
            root.addView(row)
        }

        root.addView(secondaryButton("Nastavení Stump Launcheru", R.drawable.ic_settings) {
            startActivity(Intent(this, SetupActivity::class.java))
        }, lp().top(dp(12)))
        setContentView(scroll)
    }
}
