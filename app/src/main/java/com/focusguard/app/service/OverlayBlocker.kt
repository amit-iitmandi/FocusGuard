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
        challengeDifficulty: Int = 1,
        unlockLabel: String = "+5 minutes",
        earnedMinutesAvailable: Int = 0,
        onSpendEarnedTime: ((String) -> Unit)? = null,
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
                setBackgroundColor(Color.parseColor("#FC000000"))
                setPadding(dp(24), dp(40), dp(24), dp(40))
                isClickable = true
                isFocusable = true
            }

            fun buildCard(): LinearLayout = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(26), dp(34), dp(26), dp(28))
                background = GradientDrawable().apply {
                    cornerRadius = dp(28).toFloat()
                    setColor(Color.parseColor("#111115"))
                    setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                }
            }

            lateinit var showMainCard: () -> Unit
            lateinit var showPuzzleCard: (Int) -> Unit

            showMainCard = {
                root.removeAllViews()
                val card = buildCard()

                val eyebrow = TextView(context).apply {
                    text = reasonTitle.uppercase()
                    setTextColor(Color.parseColor("#8CFFDD"))
                    textSize = 11f
                    letterSpacing = 0.14f
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                }

                val title = TextView(context).apply {
                    text = "Past you was right."
                    setTextColor(Color.parseColor("#FFFFFF"))
                    textSize = 30f
                    typeface = Typeface.create("sans-serif", Typeface.BOLD)
                    letterSpacing = -0.03f
                    gravity = Gravity.CENTER
                }

                val ruleText = TextView(context).apply {
                    text = "$appLabel is shielded · $ruleLabel"
                    setTextColor(Color.parseColor("#E2C9FF"))
                    textSize = 14f
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                }

                val detailText = TextView(context).apply {
                    text = detail
                    setTextColor(Color.parseColor("#9A9AA3"))
                    textSize = 13.5f
                    gravity = Gravity.CENTER
                }

                val calmNote = TextView(context).apply {
                    text = quoteMessage?.takeIf { it.isNotBlank() }
                        ?: "Take one breath. You chose to protect your attention right now."
                    setTextColor(Color.parseColor("#BCBBC0"))
                    textSize = 13.5f
                    gravity = Gravity.CENTER
                }

                val goHomeBtn = Button(context).apply {
                    text = "Leave $appLabel"
                    isAllCaps = false
                    setTextColor(Color.parseColor("#000000"))
                    textSize = 15.5f
                    typeface = Typeface.DEFAULT_BOLD
                    background = GradientDrawable().apply {
                        cornerRadius = dp(999).toFloat()
                        setColor(Color.parseColor("#FFFFFF"))
                    }
                    setPadding(dp(24), dp(15), dp(24), dp(15))
                    setOnClickListener {
                        dismissInternal()
                        val home = Intent(Intent.ACTION_MAIN).apply {
                            addCategory(Intent.CATEGORY_HOME)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        context.startActivity(home)
                    }
                }

                val gemView = android.widget.ImageView(context).apply {
                    setImageResource(com.focusguard.app.R.drawable.gem_prism_opal)
                    scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
                }

                card.addView(gemView, LinearLayout.LayoutParams(dp(116), dp(116)).apply {
                    bottomMargin = dp(8)
                })
                card.addView(eyebrow, lpWrap(bottom = dp(10)))
                card.addView(title, lpMatch(bottom = dp(8)))
                card.addView(ruleText, lpMatch(bottom = dp(6)))
                card.addView(detailText, lpMatch(bottom = dp(16)))
                card.addView(calmNote, lpMatch(bottom = dp(24)))
                card.addView(goHomeBtn, lpMatch(bottom = dp(10)))

                if (canSnooze && earnedMinutesAvailable >= 5 && onSpendEarnedTime != null) {
                    val spendBtn = Button(context).apply {
                        text = "Spend 5m Earned (${earnedMinutesAvailable}m left)"
                        isAllCaps = false
                        setTextColor(Color.parseColor("#8CFFDD"))
                        textSize = 13.5f
                        typeface = Typeface.DEFAULT_BOLD
                        background = GradientDrawable().apply {
                            cornerRadius = dp(999).toFloat()
                            setColor(Color.parseColor("#11241E"))
                            setStroke(dp(1), Color.parseColor("#4D8CFFDD"))
                        }
                        setPadding(dp(20), dp(13), dp(20), dp(13))
                        setOnClickListener {
                            dismissInternal()
                            onSpendEarnedTime(packageName)
                        }
                    }
                    card.addView(spendBtn, lpMatch(bottom = dp(10)))
                }

                if (canSnooze) {
                    val snoozeBtn = Button(context).apply {
                        text = if (challengeType == ChallengeType.NONE) {
                            "Request $unlockLabel"
                        } else {
                            "Solve Lv.${challengeDifficulty.coerceIn(1, 3)} puzzle for $unlockLabel"
                        }
                        isAllCaps = false
                        setTextColor(Color.parseColor("#E2C9FF"))
                        textSize = 13.5f
                        background = GradientDrawable().apply {
                            cornerRadius = dp(999).toFloat()
                            setColor(Color.parseColor("#1C1A24"))
                            setStroke(dp(1), Color.parseColor("#33E2C9FF"))
                        }
                        setPadding(dp(20), dp(13), dp(20), dp(13))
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
                                        snoozeBtn.text = "Unlock $unlockLabel for today"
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
                        text = "DEEP LOCK · NO EARLY EXIT"
                        setTextColor(Color.parseColor("#6E6E76"))
                        textSize = 10.5f
                        letterSpacing = 0.12f
                        gravity = Gravity.CENTER
                    }
                    card.addView(strictNote)
                }

                root.addView(card, lpMatch())
            }

            showPuzzleCard = { seed ->
                root.removeAllViews()
                val card = buildCard()
                val safeLevel = challengeDifficulty.coerceIn(1, 3)
                val challenge = UnlockChallenges.generate(challengeType, seed, safeLevel)

                val eyebrow = TextView(context).apply {
                    text = "MINDFUL CHECK  ·  LEVEL $safeLevel  ·  ${unlockLabel.uppercase()}"
                    setTextColor(Color.parseColor("#E2C9FF"))
                    textSize = 10.5f
                    letterSpacing = 0.14f
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                }

                val title = TextView(context).apply {
                    text = challenge.promptTitle
                    setTextColor(Color.parseColor("#FFFFFF"))
                    textSize = 23f
                    typeface = Typeface.create("sans-serif", Typeface.BOLD)
                    letterSpacing = -0.02f
                    gravity = Gravity.CENTER
                }

                val subtitle = TextView(context).apply {
                    text = if (safeLevel >= 2) {
                        "Difficulty increased after earlier unlocks today."
                    } else {
                        challenge.promptSubtitle
                    }
                    setTextColor(Color.parseColor("#9A9AA3"))
                    textSize = 13f
                    gravity = Gravity.CENTER
                }

                val errorText = TextView(context).apply {
                    setTextColor(Color.parseColor("#FF8C94"))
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
                            setTextColor(Color.parseColor("#FFFFFF"))
                            textSize = 28f
                            typeface = Typeface.create("sans-serif", Typeface.BOLD)
                            gravity = Gravity.CENTER
                            setPadding(dp(16), dp(16), dp(16), dp(16))
                            background = GradientDrawable().apply {
                                cornerRadius = dp(18).toFloat()
                                setColor(Color.parseColor("#18181F"))
                                setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                            }
                        }
                        val input = EditText(context).apply {
                            hint = "Enter answer"
                            setHintTextColor(Color.parseColor("#6E6E78"))
                            setTextColor(Color.parseColor("#FFFFFF"))
                            textSize = 18f
                            gravity = Gravity.CENTER
                            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED
                            setPadding(dp(16), dp(13), dp(16), dp(13))
                            background = GradientDrawable().apply {
                                cornerRadius = dp(999).toFloat()
                                setColor(Color.parseColor("#0A0A0D"))
                                setStroke(dp(1), Color.parseColor("#33FFFFFF"))
                            }
                        }
                        val verifyBtn = primaryOverlayBtn("Unlock $unlockLabel", dp) {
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
                            setTextColor(Color.parseColor("#FFFFFF"))
                            textSize = 15.5f
                            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                            gravity = Gravity.CENTER
                            setPadding(dp(16), dp(16), dp(16), dp(16))
                            background = GradientDrawable().apply {
                                cornerRadius = dp(18).toFloat()
                                setColor(Color.parseColor("#18181F"))
                                setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                            }
                        }
                        val input = EditText(context).apply {
                            hint = "Type the phrase above"
                            setHintTextColor(Color.parseColor("#6E6E78"))
                            setTextColor(Color.parseColor("#FFFFFF"))
                            textSize = 14.5f
                            setPadding(dp(16), dp(13), dp(16), dp(13))
                            background = GradientDrawable().apply {
                                cornerRadius = dp(16).toFloat()
                                setColor(Color.parseColor("#0A0A0D"))
                                setStroke(dp(1), Color.parseColor("#33FFFFFF"))
                            }
                        }
                        val verifyBtn = primaryOverlayBtn("Confirm & unlock $unlockLabel", dp) {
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
                            setTextColor(Color.parseColor("#8CFFDD"))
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
                                    typeface = Typeface.create("sans-serif", Typeface.BOLD)
                                    setTextColor(Color.parseColor("#FFFFFF"))
                                    background = GradientDrawable().apply {
                                        cornerRadius = dp(14).toFloat()
                                        setColor(Color.parseColor("#1B1B22"))
                                        setStroke(dp(1), Color.parseColor("#26FFFFFF"))
                                    }
                                    setOnClickListener { btn ->
                                        if (UnlockChallenges.isSequenceTapCorrect(challenge, nextIdx, num)) {
                                            nextIdx++
                                            btn.isEnabled = false
                                            btn.background = GradientDrawable().apply {
                                                cornerRadius = dp(14).toFloat()
                                                setColor(Color.parseColor("#8CFFDD"))
                                            }
                                            (btn as Button).setTextColor(Color.parseColor("#000000"))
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
                                                b.setTextColor(Color.parseColor("#FFFFFF"))
                                                b.background = GradientDrawable().apply {
                                                    cornerRadius = dp(14).toFloat()
                                                    setColor(Color.parseColor("#1B1B22"))
                                                    setStroke(dp(1), Color.parseColor("#26FFFFFF"))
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
                    text = "Back — keep app shielded"
                    isAllCaps = false
                    setTextColor(Color.parseColor("#9A9AA3"))
                    textSize = 13f
                    background = GradientDrawable().apply {
                        cornerRadius = dp(999).toFloat()
                        setColor(Color.TRANSPARENT)
                    }
                    setOnClickListener { showMainCard() }
                }
                val swapBtn = Button(context).apply {
                    text = "Try a different puzzle"
                    isAllCaps = false
                    setTextColor(Color.parseColor("#8CFFDD"))
                    textSize = 12.5f
                    background = GradientDrawable().apply {
                        cornerRadius = dp(999).toFloat()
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

    /**
     * Shows a mindful Delay-to-Open countdown and optional "Why are you opening this?"
     * intent prompt once per visit over apps that have those rules enabled.
     */
    fun showDelayAndIntent(
        packageName: String,
        appLabel: String,
        delaySeconds: Int,
        showIntentPrompt: Boolean,
        onAllowed: (String?) -> Unit
    ) {
        if (!Settings.canDrawOverlays(context)) return
        if (delaySeconds <= 0 && !showIntentPrompt) {
            onAllowed(null)
            return
        }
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
                setBackgroundColor(Color.parseColor("#FC000000"))
                setPadding(dp(24), dp(40), dp(24), dp(40))
                isClickable = true
                isFocusable = true
            }

            val card = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(26), dp(32), dp(26), dp(26))
                background = GradientDrawable().apply {
                    cornerRadius = dp(28).toFloat()
                    setColor(Color.parseColor("#111115"))
                    setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                }
            }

            var selectedReason: String? = if (showIntentPrompt) null else "NONE"
            var remaining = delaySeconds.coerceAtLeast(0)

            val eyebrow = TextView(context).apply {
                text = "BREATHE · ${appLabel.uppercase()}"
                setTextColor(Color.parseColor("#8CFFDD"))
                textSize = 11f
                letterSpacing = 0.14f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
            }

            val title = TextView(context).apply {
                text = if (delaySeconds > 0) "One breath before scrolling." else "Why are you opening $appLabel?"
                setTextColor(Color.parseColor("#FFFFFF"))
                textSize = 26f
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                letterSpacing = -0.03f
                gravity = Gravity.CENTER
            }

            val countdownView = TextView(context).apply {
                text = if (remaining > 0) "${remaining}s" else "Ready"
                setTextColor(Color.parseColor("#E2C9FF"))
                textSize = 48f
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                gravity = Gravity.CENTER
                visibility = if (delaySeconds > 0) View.VISIBLE else View.GONE
            }

            val promptSubtitle = TextView(context).apply {
                text = if (showIntentPrompt) {
                    "Pick your reason to continue — logged privately on device."
                } else {
                    "Breathe in slowly before deciding to stay."
                }
                setTextColor(Color.parseColor("#9A9AA3"))
                textSize = 13f
                gravity = Gravity.CENTER
            }

            val continueBtn = Button(context).apply {
                text = if (remaining > 0) "Wait ${remaining}s…" else if (showIntentPrompt) "Select a reason above" else "Open $appLabel"
                isAllCaps = false
                isEnabled = remaining <= 0 && (!showIntentPrompt || selectedReason != null)
                setTextColor(Color.parseColor("#000000"))
                textSize = 14.5f
                typeface = Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply {
                    cornerRadius = dp(999).toFloat()
                    setColor(if (isEnabled) Color.parseColor("#FFFFFF") else Color.parseColor("#3B3B44"))
                }
                setPadding(dp(20), dp(14), dp(20), dp(14))
                setOnClickListener {
                    dismissInternal()
                    onAllowed(selectedReason?.takeIf { it != "NONE" })
                }
            }

            fun refreshContinueState() {
                val ready = remaining <= 0 && (!showIntentPrompt || selectedReason != null)
                continueBtn.isEnabled = ready
                continueBtn.text = when {
                    remaining > 0 -> "Wait ${remaining}s…"
                    showIntentPrompt && selectedReason == null -> "Select a reason above"
                    else -> "Open $appLabel"
                }
                continueBtn.background = GradientDrawable().apply {
                    cornerRadius = dp(999).toFloat()
                    setColor(if (ready) Color.parseColor("#FFFFFF") else Color.parseColor("#3B3B44"))
                }
            }

            card.addView(eyebrow, lpWrap(bottom = dp(12)))
            card.addView(title, lpMatch(bottom = dp(8)))
            if (delaySeconds > 0) card.addView(countdownView, lpWrap(bottom = dp(6)))
            card.addView(promptSubtitle, lpMatch(bottom = dp(16)))

            if (showIntentPrompt) {
                val chips = mutableListOf<Pair<String, Button>>()
                val reasons = com.focusguard.app.domain.IntentReasons.all
                reasons.chunked(2).forEach { pairRow ->
                    val row = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER
                    }
                    pairRow.forEachIndexed { idx, (key, label) ->
                        val chip = Button(context).apply {
                            text = label
                            isAllCaps = false
                            textSize = 12.5f
                            setTextColor(Color.parseColor("#FFFFFF"))
                            background = GradientDrawable().apply {
                                cornerRadius = dp(999).toFloat()
                                setColor(Color.parseColor("#1D1D24"))
                                setStroke(dp(1), Color.parseColor("#26FFFFFF"))
                            }
                            setPadding(dp(10), dp(11), dp(10), dp(11))
                            setOnClickListener {
                                selectedReason = key
                                chips.forEach { (k, b) ->
                                    val active = k == key
                                    b.setTextColor(if (active) Color.parseColor("#000000") else Color.parseColor("#FFFFFF"))
                                    b.background = GradientDrawable().apply {
                                        cornerRadius = dp(999).toFloat()
                                        setColor(if (active) Color.parseColor("#8CFFDD") else Color.parseColor("#1D1D24"))
                                        setStroke(dp(1), if (active) Color.parseColor("#8CFFDD") else Color.parseColor("#26FFFFFF"))
                                    }
                                }
                                refreshContinueState()
                            }
                        }
                        chips.add(key to chip)
                        val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        if (idx == 0 && pairRow.size > 1) lp.rightMargin = dp(8)
                        row.addView(chip, lp)
                    }
                    card.addView(row, lpMatch(bottom = dp(8)))
                }
            }

            val goHomeBtn = Button(context).apply {
                text = "Never mind — leave app"
                isAllCaps = false
                setTextColor(Color.parseColor("#8CFFDD"))
                textSize = 13.5f
                typeface = Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply {
                    cornerRadius = dp(999).toFloat()
                    setColor(Color.parseColor("#11241E"))
                    setStroke(dp(1), Color.parseColor("#4D8CFFDD"))
                }
                setPadding(dp(20), dp(13), dp(20), dp(13))
                setOnClickListener {
                    dismissInternal()
                    val home = Intent(Intent.ACTION_MAIN).apply {
                        addCategory(Intent.CATEGORY_HOME)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    context.startActivity(home)
                }
            }

            card.addView(continueBtn, lpMatch(bottom = dp(10)))
            card.addView(goHomeBtn, lpMatch())
            root.addView(card, lpMatch())

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT
            ).apply { gravity = Gravity.CENTER }

            try {
                windowManager.addView(root, params)
                currentView = root
                currentPackage = packageName
                if (remaining > 0) {
                    val tick = object : Runnable {
                        override fun run() {
                            if (currentView == null) return
                            if (remaining > 0) {
                                countdownView.text = "${remaining}s"
                                refreshContinueState()
                                remaining--
                                mainHandler.postDelayed(this, 1000L)
                            } else {
                                countdownView.text = "Ready"
                                refreshContinueState()
                            }
                        }
                    }
                    countdownRunnable = tick
                    mainHandler.post(tick)
                }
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
            setTextColor(Color.parseColor("#000000"))
            textSize = 14.5f
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                cornerRadius = dp(999).toFloat()
                setColor(Color.parseColor("#FFFFFF"))
            }
            setPadding(dp(20), dp(13), dp(20), dp(13))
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
