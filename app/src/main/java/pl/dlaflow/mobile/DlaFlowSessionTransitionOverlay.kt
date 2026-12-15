package pl.dlaflow.mobile

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import kotlin.math.roundToInt

internal enum class SessionTransitionStage(val fraction: Float, val status: Int) {
    STARTING(0f, R.string.mobile_startup_loading),
    CHECKING_CONNECTION(1f / 3f, R.string.mobile_startup_checking_connection),
    PREPARING_SCREEN(2f / 3f, R.string.mobile_startup_preparing_screen),
    READY(1f, R.string.mobile_startup_preparing_screen),
}

internal class DlaFlowSessionTransitionOverlay(context: Context) : FrameLayout(context) {
    private val progressFill = View(context).apply {
        background = progressBackground(R.color.df_primary)
        pivotX = 0f
    }
    private val statusView = TextView(context).apply {
        setTextColor(context.getColor(R.color.df_text_muted))
        textSize = 14f
        gravity = Gravity.CENTER
        includeFontPadding = false
        accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
        layoutParams = centeredContent(top = 8)
    }

    init {
        visibility = GONE
        alpha = 0f
        isClickable = true
        isFocusable = true
        setBackgroundResource(R.color.df_splash_bg)

        val font = ResourcesCompat.getFont(context, R.font.inter_variable) ?: Typeface.DEFAULT
        addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(16), dp(24), dp(16))
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER)

            addView(ImageView(context).apply {
                setImageResource(R.drawable.dlaflow_splash_loader_static)
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = LinearLayout.LayoutParams(dp(76), dp(76))
            })
            addView(TextView(context).apply {
                setText(R.string.mobile_startup_title)
                setTextColor(context.getColor(R.color.df_text))
                textSize = 30f
                typeface = Typeface.create(font, Typeface.BOLD)
                gravity = Gravity.CENTER
                includeFontPadding = false
                layoutParams = centeredContent(top = 20)
            })
            statusView.typeface = font
            addView(statusView)
            addView(FrameLayout(context).apply {
                background = progressBackground(R.color.df_primary_soft)
                layoutParams = LinearLayout.LayoutParams(dp(136), dp(4)).apply { topMargin = dp(22) }
                addView(progressFill, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            })
        })
    }

    fun show(stage: SessionTransitionStage, animateIn: Boolean = true) {
        animate().cancel()
        progressFill.animate().cancel()
        progressFill.scaleX = stage.fraction
        statusView.setText(stage.status)
        visibility = VISIBLE
        if (animateIn) {
            animate().alpha(1f).setDuration(180L).start()
        } else {
            alpha = 1f
        }
    }

    fun advance(stage: SessionTransitionStage) {
        if (visibility != VISIBLE) return
        statusView.setText(stage.status)
        progressFill.animate().scaleX(stage.fraction)
            .setDuration(160L)
            .setInterpolator(LinearInterpolator())
            .start()
    }

    fun finishAndHide(onHidden: (() -> Unit)? = null) {
        if (visibility != VISIBLE) {
            onHidden?.invoke()
            return
        }
        animate().alpha(0f).setDuration(260L).withEndAction {
            visibility = GONE
            onHidden?.invoke()
        }.start()
    }

    private fun progressBackground(colorRes: Int) = GradientDrawable().apply {
        setColor(context.getColor(colorRes))
        cornerRadius = dp(2).toFloat()
    }

    private fun centeredContent(top: Int) =
        LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(top)
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()
}
