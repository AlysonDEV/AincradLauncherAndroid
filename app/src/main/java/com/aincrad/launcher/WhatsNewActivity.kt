package com.aincrad.launcher

import android.app.Activity
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.aincrad.launcher.data.LauncherThemes
import com.aincrad.launcher.data.PrefsStore

class WhatsNewActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_whats_new)

        val root: View = findViewById(R.id.whatsNewRoot)
        val prefs = PrefsStore(this)
        val spec = LauncherThemes.resolve(this, prefs.themeMode)
        val tf = prefs.fontStyle.toTypeface()

        if (!spec.isLight) {
            root.setBackgroundColor(spec.bgPrimary)
        }
        findViewById<TextView>(R.id.tvWhatsNewBadge).apply {
            text = "NOVIDADES • v${BuildConfig.VERSION_NAME}"
            setTextColor(spec.accent)
            typeface = Typeface.create(tf, Typeface.BOLD)
        }
        findViewById<TextView>(R.id.tvWhatsNewTitle).apply {
            text = "Aincrad Launcher v${BuildConfig.VERSION_NAME}"
            if (!spec.isLight) setTextColor(spec.textPrimary)
            typeface = Typeface.create(tf, Typeface.BOLD)
        }
        findViewById<TextView>(R.id.tvWhatsNewSubtitle).apply {
            if (!spec.isLight) setTextColor(spec.textSecondary)
            typeface = tf
        }
        val btnExplore = findViewById<TextView>(R.id.btnExploreWhatsNew)
        btnExplore.setTextColor(spec.accent)
        btnExplore.typeface = Typeface.create(tf, Typeface.BOLD)
        btnExplore.setOnClickListener {
            finish()
        }

        val dp = resources.displayMetrics.density
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val sys = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(
                (20 * dp).toInt(),
                sys.top + (20 * dp).toInt(),
                (20 * dp).toInt(),
                sys.bottom + (18 * dp).toInt()
            )
            insets
        }

        animateCardsIn()
    }

    private fun animateCardsIn() {
        val dp = resources.displayMetrics.density
        val cardIds = intArrayOf(
            R.id.wnCard1,
            R.id.wnCard2,
            R.id.wnCard3,
            R.id.wnCard4,
            R.id.wnCard5
        )
        val interpolator = DecelerateInterpolator()
        for (i in cardIds.indices) {
            val card = findViewById<View>(cardIds[i]) ?: continue
            card.alpha = 0f
            card.translationY = 24f * dp
            card.scaleX = 0.96f
            card.scaleY = 0.96f
            card.animate()
                .alpha(1f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(260L)
                .setStartDelay(i * 60L)
                .setInterpolator(interpolator)
                .start()
        }
    }
}
