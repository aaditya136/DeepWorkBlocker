package com.deepwork.blocker.service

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
import com.deepwork.blocker.ui.override.UrgentOverrideActivity

/**
 * Displays a full-screen dark-slate & gold blocking overlay via SYSTEM_ALERT_WINDOW.
 * Provides a "Return to Deep Work" action and an "Urgent Unlock (With Proof)" button.
 */
class BlockingOverlayManager(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var overlayView: View? = null

    fun show(
        targetId: String,
        targetLabel: String,
        isDailyLimitReached: Boolean,
        remainingQuotaFormatted: String,
        onReturnToDeepWork: () -> Unit
    ) {
        if (!Settings.canDrawOverlays(context)) return

        mainHandler.post {
            dismissInternal()

            val root = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundColor(Color.parseColor("#F50B1120"))
                setPadding(dp(28), dp(48), dp(28), dp(48))
            }

            val card = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#1E293B"))
                    cornerRadius = dp(24).toFloat()
                    setStroke(dp(1), Color.parseColor("#334155"))
                }
                setPadding(dp(24), dp(32), dp(24), dp(28))
            }

            val badge = TextView(context).apply {
                text = if (isDailyLimitReached) "QUOTA EXHAUSTED" else "DEEP WORK LOCK"
                setTextColor(Color.parseColor("#F59E0B"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = Typeface.DEFAULT_BOLD
                letterSpacing = 0.14f
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#26F59E0B"))
                    cornerRadius = dp(50).toFloat()
                }
                setPadding(dp(14), dp(6), dp(14), dp(6))
            }

            val headline = TextView(context).apply {
                text = if (isDailyLimitReached) {
                    "Daily limit reached.\nBack to Deep Work."
                } else {
                    "$targetLabel is blocked."
                }
                setTextColor(Color.parseColor("#F8FAFC"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(0, dp(20), 0, dp(10))
            }

            val subtitle = TextView(context).apply {
                text = if (isDailyLimitReached) {
                    "Your combined daily allowance hit 00:00:00 and resets automatically at 12:00 AM."
                } else {
                    "Short-form feeds and distraction apps are restricted so you stay locked in.\nDaily quota remaining: $remainingQuotaFormatted"
                }
                setTextColor(Color.parseColor("#94A3B8"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, dp(28))
            }

            val returnButton = Button(context).apply {
                text = "Return to Deep Work"
                isAllCaps = false
                setTextColor(Color.parseColor("#0B1120"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                typeface = Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#F59E0B"))
                    cornerRadius = dp(14).toFloat()
                }
                setPadding(dp(20), dp(14), dp(20), dp(14))
                setOnClickListener {
                    dismissInternal()
                    onReturnToDeepWork()
                }
            }

            val spacer = View(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(12)
                )
            }

            val urgentButton = Button(context).apply {
                text = "Urgent Unlock (With Proof)"
                isAllCaps = false
                setTextColor(Color.parseColor("#FCD34D"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                typeface = Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply {
                    setColor(Color.TRANSPARENT)
                    cornerRadius = dp(14).toFloat()
                    setStroke(dp(1), Color.parseColor("#F59E0B"))
                }
                setPadding(dp(20), dp(14), dp(20), dp(14))
                setOnClickListener {
                    dismissInternal()
                    val intent = UrgentOverrideActivity.createIntent(
                        context = context,
                        targetId = targetId,
                        targetLabel = targetLabel
                    )
                    context.startActivity(intent)
                }
            }

            val fullWidthParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )

            card.addView(badge)
            card.addView(headline)
            card.addView(subtitle)
            card.addView(returnButton, fullWidthParams)
            card.addView(spacer)
            card.addView(urgentButton, fullWidthParams)

            root.addView(
                card,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
            )

            runCatching {
                windowManager.addView(root, params)
                overlayView = root
            }
        }
    }

    fun dismiss() {
        mainHandler.post { dismissInternal() }
    }

    private fun dismissInternal() {
        overlayView?.let { view ->
            runCatching { windowManager.removeView(view) }
            overlayView = null
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }
}
