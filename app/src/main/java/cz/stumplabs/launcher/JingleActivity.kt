package cz.stumplabs.launcher

import android.app.Activity
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.VideoView

/** Znělka Stump Labs při spuštění: kocour na čáře, čára se promění v logo. Klepnutím se přeskočí. */
class JingleActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private var closing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val bg = 0xFFF7F5F0.toInt()
        val frame = FrameLayout(this)
        frame.setBackgroundColor(bg)
        val video = VideoView(this)
        val vlp = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        vlp.gravity = Gravity.CENTER
        frame.addView(video, vlp)
        frame.contentDescription = "Znělka Stump Labs, klepnutím přeskočíte"
        frame.setOnClickListener { close() }
        setContentView(frame)

        video.setVideoURI(Uri.parse("android.resource://$packageName/${R.raw.znelka}"))
        video.setOnCompletionListener { handler.postDelayed({ close() }, 700) }
        video.setOnErrorListener { _, _, _ -> close(); true }
        video.setOnTouchListener { _, _ -> close(); true }
        video.start()
        // pojistka, kdyby video neskončilo
        handler.postDelayed({ close() }, 14_000)
    }

    private fun close() {
        if (closing) return
        closing = true
        handler.removeCallbacksAndMessages(null)
        finish()
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }

    override fun onPause() {
        super.onPause()
        if (!closing) close()
    }
}
