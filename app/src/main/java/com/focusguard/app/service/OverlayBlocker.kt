package com.focusguard.app.service

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Draws a real full-screen TYPE_APPLICATION_OVERLAY block view directly on top of
 * the blocked app. This avoids Android 10–16 Background Activity Launch (BAL) delays
 * and prevents the block screen from accidentally opening inside FocusGuard's own task.
 */
class OverlayBlocker(private val context: Context) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var currentView: View? = null
    private var currentPackage: String? = null
    private var countdownRunnable: Runnable? = null

    fun isShowingFor(pkg: String): Boolean = currentView != null && currentPackage == pkg

    fun show(
        packageName: String,
        appLabel: String,
        reasonTitle: String,
        ruleLabel: String,
        detail: String,
        canSnooze: Boolean,
        strictMode: Boolean,
        cooldownSeconds: Int,
        onGrantFiveMinutes: (String) -> Unit
    ) {
        if (!Settings.canDrawOverlays(context)) return
        mainHandler.post {
            if (currentView != null && currentPackage == packageName) return@post
            dismissInternal()

            val dp = { v: Int ->
                TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_DIP,
                    v.toFloat(),
                    context.resources.displayMetrics
                ).toInt()
            }

            val root = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundColor(Color.parseColor("#F50F131E"))
                setPadding(dp(28), dp(48), dp(28), dp(48))
                isClickable = true
                isFocusable = true
            }

            val badge = TextView(context).apply {
                text = reasonTitle.uppercase()
                setTextColor(Color.parseColor("#FFB4AB"))
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(dp(16), dp(7), dp(16), dp(7))
                background = GradientDrawable().apply {
                    cornerRadius = dp(50).toFloat()
                    setColor(Color.parseColor("#4D93000A"))
                }
            }

            val title = TextView(context).apply {
                text = "$appLabel is paused"
                setTextColor(Color.WHITE)
                textSize = 28f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
            }

            val ruleText = TextView(context).apply {
                text = ruleLabel
                setTextColor(Color.parseColor("#8FA7FF"))
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                visibility = if (ruleLabel.isNotBlank()) View.VISIBLE else View.GONE
            }

            val detailText = TextView(context).apply {
                text = detail
                setTextColor(Color.parseColor("#C7CEE0"))
                textSize = 15f
                gravity = Gravity.CENTER
            }

            val calmNote = TextView(context).apply {
                text = "Take a breath. You set this boundary to protect your time."
                setTextColor(Color.parseColor("#8991A6"))
                textSize = 13.5f
                gravity = Gravity.CENTER
            }

            val goHomeBtn = Button(context).apply {
                text = "Go back home"
                isAllCaps = false
                setTextColor(Color.WHITE)
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(Color.parseColor("#3352CC"))
                }
                setPadding(dp(24), dp(14), dp(24), dp(14))
                setOnClickListener {
                    dismissInternal()
                    val home = Intent(Intent.ACTION_MAIN).apply {
                        addCategory(Intent.CATEGORY_HOME)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    context.startActivity(home)
                }
            }

            root.addView(badge, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(20) })

            root.addView(title, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) })

            root.addView(ruleText, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) })

            root.addView(detailText, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(24) })

            root.addView(calmNote, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(38) })

            root.addView(goHomeBtn, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) })

            if (canSnooze) {
                val snoozeBtn = Button(context).apply {
                    text = "Need 5 more minutes?"
                    isAllCaps = false
                    setTextColor(Color.parseColor("#9FB1FF"))
                    textSize = 14f
                    background = GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat()
                        setColor(Color.TRANSPARENT)
                        setStroke(dp(1), Color.parseColor("#4D8FA7FF"))
                    }
                    setPadding(dp(20), dp(12), dp(20), dp(12))
                }
                var started = false
                var remaining = cooldownSeconds
                snoozeBtn.setOnClickListener {
                    if (cooldownSeconds <= 0 || (started && remaining <= 0)) {
                        dismissInternal()
                        onGrantFiveMinutes(packageName)
                        return@setOnClickListener
                    }
                    if (!started) {
                        started = true
                        snoozeBtn.isEnabled = false
                        val tick = object : Runnable {
                            override fun run() {
                                if (currentView == null) return
                                if (remaining > 0) {
                                    snoozeBtn.text = "Pause and breathe… ${remaining}s"
                                    remaining--
                                    mainHandler.postDelayed(this, 1000L)
                                } else {
                                    snoozeBtn.isEnabled = true
                                    snoozeBtn.text = "Unlock +5 minutes for today"
                                }
                            }
                        }
                        countdownRunnable = tick
                        mainHandler.post(tick)
                    }
                }
                root.addView(snoozeBtn, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ))
            } else if (strictMode) {
                val strictNote = TextView(context).apply {
                    text = "Strict Mode is active — no early unlock."
                    setTextColor(Color.parseColor("#8991A6"))
                    textSize = 12.5f
                    gravity = Gravity.CENTER
                }
                root.addView(strictNote)
            }

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.CENTER
            }

            try {
                windowManager.addView(root, params)
                currentView = root
                currentPackage = packageName
            } catch (_: Exception) {
                currentView = null
                currentPackage = null
            }
        }
    }

    fun dismiss() {
        mainHandler.post { dismissInternal() }
    }

    private fun dismissInternal() {
        countdownRunnable?.let { mainHandler.removeCallbacks(it) }
        countdownRunnable = null
        currentView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        currentView = null
        currentPackage = null
    }
}
