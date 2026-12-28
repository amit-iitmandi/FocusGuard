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
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.focusguard.app.domain.ChallengeType
import com.focusguard.app.domain.UnlockChallenge
import com.focusguard.app.domain.UnlockChallenges

/**
 * Draws a refined matte-obsidian, champagne-brass editorial full-screen overlay
 * directly over blocked apps (TYPE_APPLICATION_OVERLAY), including an inline
 * mindful friction puzzle before granting +5 extra minutes.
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
        challengeType: ChallengeType = ChallengeType.MIXED,
        challengeSeed: Int = 0,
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
                setBackgroundColor(Color.parseColor("#FA121311"))
                setPadding(dp(24), dp(40), dp(24), dp(40))
                isClickable = true
                isFocusable = true
            }

            fun buildCard(): LinearLayout = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(26), dp(32), dp(26), dp(28))
                background = GradientDrawable().apply {
                    cornerRadius = dp(18).toFloat()
                    setColor(Color.parseColor("#191B18"))
                    setStroke(dp(1), Color.parseColor("#353932"))
                }
            }

            lateinit var showMainCard: () -> Unit
            lateinit var showPuzzleCard: (Int) -> Unit

            showMainCard = {
                root.removeAllViews()
                val card = buildCard()

                val eyebrow = TextView(context).apply {
                    text = "FOCUSGUARD  ·  ${reasonTitle.uppercase()}"
                    setTextColor(Color.parseColor("#C9A96E"))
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
                    setTextColor(Color.parseColor("#ECE8DF"))
                    textSize = 28f
                    typeface = Typeface.SERIF
                    gravity = Gravity.CENTER
                }

                val ruleText = TextView(context).apply {
                    text = ruleLabel
                    setTextColor(Color.parseColor("#79B7A2"))
                    textSize = 14.5f
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    visibility = if (ruleLabel.isNotBlank()) View.VISIBLE else View.GONE
                }

                val detailText = TextView(context).apply {
                    text = detail
                    setTextColor(Color.parseColor("#B5B1A7"))
                    textSize = 14f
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
                        setColor(Color.parseColor("#ECE8DF"))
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

                card.addView(eyebrow, lpWrap(bottom = dp(16)))
                card.addView(hairlineTop, LinearLayout.LayoutParams(dp(48), dp(1)).apply { bottomMargin = dp(20) })
                card.addView(title, lpMatch(bottom = dp(8)))
                card.addView(ruleText, lpMatch(bottom = dp(6)))
                card.addView(detailText, lpMatch(bottom = dp(20)))
                card.addView(calmNote, lpMatch(bottom = dp(28)))
                card.addView(goHomeBtn, lpMatch(bottom = dp(12)))

                if (canSnooze) {
                    val snoozeBtn = Button(context).apply {
                        text = if (challengeType == ChallengeType.NONE) {
                            "Request 5 more minutes"
                        } else {
                            "Solve puzzle for +5 minutes"
                        }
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
                        if (challengeType != ChallengeType.NONE) {
                            showPuzzleCard(challengeSeed)
                            return@setOnClickListener
                        }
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
                    card.addView(snoozeBtn, lpMatch())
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

                root.addView(card, lpMatch())
            }

            showPuzzleCard = { seed ->
                root.removeAllViews()
                val card = buildCard()
                val challenge = UnlockChallenges.generate(challengeType, seed)

                val eyebrow = TextView(context).apply {
                    text = "MINDFUL CHECK  ·  +5 MINUTES"
                    setTextColor(Color.parseColor("#C9A96E"))
                    textSize = 10.5f
                    letterSpacing = 0.14f
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                }

                val title = TextView(context).apply {
                    text = challenge.promptTitle
                    setTextColor(Color.parseColor("#ECE8DF"))
                    textSize = 22f
                    typeface = Typeface.SERIF
                    gravity = Gravity.CENTER
                }

                val subtitle = TextView(context).apply {
                    text = challenge.promptSubtitle
                    setTextColor(Color.parseColor("#9B978C"))
                    textSize = 13f
                    gravity = Gravity.CENTER
                }

                val errorText = TextView(context).apply {
                    setTextColor(Color.parseColor("#E07A6B"))
                    textSize = 12.5f
                    gravity = Gravity.CENTER
                    visibility = View.GONE
                }

                card.addView(eyebrow, lpWrap(bottom = dp(12)))
                card.addView(title, lpMatch(bottom = dp(4)))
                card.addView(subtitle, lpMatch(bottom = dp(18)))

                when (challenge) {
                    is UnlockChallenge.MathChallenge -> {
                        val prompt = TextView(context).apply {
                            text = "${challenge.expression} = ?"
                            setTextColor(Color.parseColor("#ECE8DF"))
                            textSize = 26f
                            typeface = Typeface.SERIF
                            gravity = Gravity.CENTER
                            setPadding(dp(16), dp(14), dp(16), dp(14))
                            background = GradientDrawable().apply {
                                cornerRadius = dp(12).toFloat()
                                setColor(Color.parseColor("#232622"))
                                setStroke(dp(1), Color.parseColor("#353932"))
                            }
                        }
                        val input = EditText(context).apply {
                            hint = "Enter answer"
                            setHintTextColor(Color.parseColor("#7D7B73"))
                            setTextColor(Color.parseColor("#ECE8DF"))
                            textSize = 18f
                            gravity = Gravity.CENTER
                            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED
                            setPadding(dp(16), dp(12), dp(16), dp(12))
                            background = GradientDrawable().apply {
                                cornerRadius = dp(10).toFloat()
                                setColor(Color.parseColor("#121311"))
                                setStroke(dp(1), Color.parseColor("#4C4F47"))
                            }
                        }
                        val verifyBtn = primaryOverlayBtn("Unlock +5 minutes", dp) {
                            if (UnlockChallenges.verifyMath(challenge, input.text.toString())) {
                                dismissInternal()
                                onGrantFiveMinutes(packageName)
                            } else {
                                errorText.text = "Not quite — try again."
                                errorText.visibility = View.VISIBLE
                            }
                        }
                        card.addView(prompt, lpMatch(bottom = dp(14)))
                        card.addView(input, lpMatch(bottom = dp(10)))
                        card.addView(errorText, lpMatch(bottom = dp(10)))
                        card.addView(verifyBtn, lpMatch(bottom = dp(10)))
                    }

                    is UnlockChallenge.TypingChallenge -> {
                        val phraseView = TextView(context).apply {
                            text = "\"${challenge.phrase}\""
                            setTextColor(Color.parseColor("#ECE8DF"))
                            textSize = 15.5f
                            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
                            gravity = Gravity.CENTER
                            setPadding(dp(14), dp(14), dp(14), dp(14))
                            background = GradientDrawable().apply {
                                cornerRadius = dp(12).toFloat()
                                setColor(Color.parseColor("#232622"))
                                setStroke(dp(1), Color.parseColor("#353932"))
                            }
                        }
                        val input = EditText(context).apply {
                            hint = "Type the phrase above"
                            setHintTextColor(Color.parseColor("#7D7B73"))
                            setTextColor(Color.parseColor("#ECE8DF"))
                            textSize = 14.5f
                            setPadding(dp(14), dp(12), dp(14), dp(12))
                            background = GradientDrawable().apply {
                                cornerRadius = dp(10).toFloat()
                                setColor(Color.parseColor("#121311"))
                                setStroke(dp(1), Color.parseColor("#4C4F47"))
                            }
                        }
                        val verifyBtn = primaryOverlayBtn("Confirm & unlock +5 min", dp) {
                            if (UnlockChallenges.verifyTyping(challenge, input.text.toString())) {
                                dismissInternal()
                                onGrantFiveMinutes(packageName)
                            } else {
                                errorText.text = "Please match the phrase above."
                                errorText.visibility = View.VISIBLE
                            }
                        }
                        card.addView(phraseView, lpMatch(bottom = dp(14)))
                        card.addView(input, lpMatch(bottom = dp(10)))
                        card.addView(errorText, lpMatch(bottom = dp(10)))
                        card.addView(verifyBtn, lpMatch(bottom = dp(10)))
                    }

                    is UnlockChallenge.SequenceChallenge -> {
                        var nextIdx = 0
                        val buttons = mutableListOf<Button>()
                        val progressText = TextView(context).apply {
                            text = "0 / ${challenge.sorted.size} tapped"
                            setTextColor(Color.parseColor("#C9A96E"))
                            textSize = 12f
                            gravity = Gravity.CENTER
                        }
                        card.addView(progressText, lpMatch(bottom = dp(10)))

                        challenge.numbers.chunked(3).forEach { rowNums ->
                            val row = LinearLayout(context).apply {
                                orientation = LinearLayout.HORIZONTAL
                                gravity = Gravity.CENTER
                            }
                            rowNums.forEachIndexed { colIdx, num ->
                                val tile = Button(context).apply {
                                    text = "$num"
                                    textSize = 18f
                                    typeface = Typeface.SERIF
                                    setTextColor(Color.parseColor("#ECE8DF"))
                                    background = GradientDrawable().apply {
                                        cornerRadius = dp(10).toFloat()
                                        setColor(Color.parseColor("#232622"))
                                        setStroke(dp(1), Color.parseColor("#40443D"))
                                    }
                                    setOnClickListener { btn ->
                                        if (UnlockChallenges.isSequenceTapCorrect(challenge, nextIdx, num)) {
                                            nextIdx++
                                            btn.isEnabled = false
                                            btn.background = GradientDrawable().apply {
                                                cornerRadius = dp(10).toFloat()
                                                setColor(Color.parseColor("#C9A96E"))
                                            }
                                            (btn as Button).setTextColor(Color.parseColor("#1B160B"))
                                            progressText.text = "$nextIdx / ${challenge.sorted.size} tapped"
                                            errorText.visibility = View.GONE
                                            if (nextIdx == challenge.sorted.size) {
                                                dismissInternal()
                                                onGrantFiveMinutes(packageName)
                                            }
                                        } else {
                                            nextIdx = 0
                                            buttons.forEach { b ->
                                                b.isEnabled = true
                                                b.setTextColor(Color.parseColor("#ECE8DF"))
                                                b.background = GradientDrawable().apply {
                                                    cornerRadius = dp(10).toFloat()
                                                    setColor(Color.parseColor("#232622"))
                                                    setStroke(dp(1), Color.parseColor("#40443D"))
                                                }
                                            }
                                            progressText.text = "0 / ${challenge.sorted.size} tapped"
                                            errorText.text = "Wrong order — starting over."
                                            errorText.visibility = View.VISIBLE
                                        }
                                    }
                                }
                                buttons.add(tile)
                                val p = LinearLayout.LayoutParams(0, dp(52), 1f)
                                if (colIdx < rowNums.lastIndex) p.rightMargin = dp(8)
                                row.addView(tile, p)
                            }
                            card.addView(row, lpMatch(bottom = dp(8)))
                        }
                        card.addView(errorText, lpMatch(bottom = dp(10)))
                    }
                }

                val cancelBtn = Button(context).apply {
                    text = "Back — keep app paused"
                    isAllCaps = false
                    setTextColor(Color.parseColor("#A19E95"))
                    textSize = 13f
                    background = GradientDrawable().apply {
                        cornerRadius = dp(10).toFloat()
                        setColor(Color.TRANSPARENT)
                    }
                    setOnClickListener { showMainCard() }
                }
                val swapBtn = Button(context).apply {
                    text = "Try a different puzzle"
                    isAllCaps = false
                    setTextColor(Color.parseColor("#79B7A2"))
                    textSize = 12.5f
                    background = GradientDrawable().apply {
                        cornerRadius = dp(10).toFloat()
                        setColor(Color.TRANSPARENT)
                    }
                    setOnClickListener { showPuzzleCard(seed + 1) }
                }
                card.addView(swapBtn, lpMatch(bottom = dp(2)))
                card.addView(cancelBtn, lpMatch())
                root.addView(card, lpMatch())
            }

            showMainCard()

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.CENTER
                softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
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

    private fun primaryOverlayBtn(label: String, dp: (Int) -> Int, onClick: () -> Unit): Button =
        Button(context).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.parseColor("#1B160B"))
            textSize = 14.5f
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#ECE8DF"))
            }
            setPadding(dp(20), dp(12), dp(20), dp(12))
            setOnClickListener { onClick() }
        }

    private fun lpMatch(bottom: Int = 0) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { bottomMargin = bottom }

    private fun lpWrap(bottom: Int = 0) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.WRAP_CONTENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { bottomMargin = bottom }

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
