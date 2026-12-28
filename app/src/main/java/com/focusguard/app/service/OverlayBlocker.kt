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
 * Draws a refined matte-obsidian, champagne-brass editorial full-screen overlay
 * directly over blocked apps (TYPE_APPLICATION_OVERLAY).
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
        quoteMessage: String? = null,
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
                setBackgroundColor(Color.parseColor("#FA121311")) // Matte espresso obsidian
                setPadding(dp(26), dp(48), dp(26), dp(48))
                isClickable = true
                isFocusable = true
            }

            val card = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(28), dp(36), dp(28), dp(32))
                background = GradientDrawable().apply {
                    cornerRadius = dp(18).toFloat()
                    setColor(Color.parseColor("#191B18"))
                    setStroke(dp(1), Color.parseColor("#353932"))
                }
            }

            val eyebrow = TextView(context).apply {
                text = "FOCUSGUARD  ·  ${reasonTitle.uppercase()}"
                setTextColor(Color.parseColor("#C9A96E")) // Champagne brass
                textSize = 10.5f
                letterSpacing = 0.14f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
            }

            val hairlineTop = View(context).apply {
                setBackgroundColor(Color.parseColor("#2E322C"))
            }

            val title = TextView(context).apply {
                text = "$appLabel is paused"
                setTextColor(Color.parseColor("#ECE8DF")) // Warm bone white
                textSize = 29f
                typeface = Typeface.SERIF
                gravity = Gravity.CENTER
            }

            val ruleText = TextView(context).apply {
                text = ruleLabel
                setTextColor(Color.parseColor("#79B7A2")) // Heritage sage
                textSize = 14.5f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                visibility = if (ruleLabel.isNotBlank()) View.VISIBLE else View.GONE
            }

            val detailText = TextView(context).apply {
                text = detail
                setTextColor(Color.parseColor("#B5B1A7"))
                textSize = 14.5f
                gravity = Gravity.CENTER
            }

            val calmNote = TextView(context).apply {
                text = quoteMessage?.takeIf { it.isNotBlank() }
                    ?: "Take a quiet breath. You set this boundary to protect your attention."
                setTextColor(Color.parseColor("#9B978C"))
                textSize = 13f
                typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
                gravity = Gravity.CENTER
            }

            val goHomeBtn = Button(context).apply {
                text = "Return home"
                isAllCaps = false
                setTextColor(Color.parseColor("#1B160B"))
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(Color.parseColor("#ECE8DF")) // Crisp warm bone ivory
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

            card.addView(eyebrow, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(18) })

            card.addView(hairlineTop, LinearLayout.LayoutParams(dp(48), dp(1)).apply {
                bottomMargin = dp(22)
            })

            card.addView(title, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) })

            card.addView(ruleText, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) })

            card.addView(detailText, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(22) })

            card.addView(calmNote, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(30) })

            card.addView(goHomeBtn, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) })

            if (canSnooze) {
                val snoozeBtn = Button(context).apply {
                    text = "Request 5 more minutes"
                    isAllCaps = false
                    setTextColor(Color.parseColor("#C9A96E"))
                    textSize = 13.5f
                    background = GradientDrawable().apply {
                        cornerRadius = dp(10).toFloat()
                        setColor(Color.TRANSPARENT)
                        setStroke(dp(1), Color.parseColor("#4DC9A96E"))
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
                card.addView(snoozeBtn, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ))
            } else if (strictMode) {
                val strictNote = TextView(context).apply {
                    text = "STRICT MODE · NO EARLY UNLOCK"
                    setTextColor(Color.parseColor("#8D8A81"))
                    textSize = 10.5f
                    letterSpacing = 0.1f
                    gravity = Gravity.CENTER
                }
                card.addView(strictNote)
            }

            root.addView(card, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))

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
