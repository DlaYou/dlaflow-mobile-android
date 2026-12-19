package pl.dlaflow.mobile

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.doOnPreDraw
import kotlin.math.roundToInt

internal enum class SessionTransitionStage(val fraction: Float, val status: Int) {
    STARTING(0f, R.string.mobile_startup_loading),
    CHECKING_CONNECTION(1f / 3f, R.string.mobile_startup_checking_connection),
    PREPARING_SCREEN(2f / 3f, R.string.mobile_startup_preparing_screen),
    READY(1f, R.string.mobile_startup_preparing_screen),
}

internal class DlaFlowSessionTransitionOverlay(context: Context) : FrameLayout(context) {
    private var startupLogoPrepared = false
    private var startupLogoTransitionStarted = false
    private var loadingStatus = SessionTransitionStage.STARTING.status
    private val easeOut = PathInterpolator(0.23f, 1f, 0.32f, 1f)
    private val logo = ImageView(context).apply {
        setImageResource(R.drawable.dlaflow_splash_loader_static)
        scaleType = ImageView.ScaleType.FIT_CENTER
        layoutParams = LinearLayout.LayoutParams(dp(76), dp(76))
    }
    private val loadingDetails = LinearLayout(context).apply {
        gravity = Gravity.CENTER_HORIZONTAL
        orientation = LinearLayout.VERTICAL
    }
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

            addView(logo)
            addView(loadingDetails.apply {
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
            }, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        })
    }

    fun showStartupLogo() {
        setLoadingStatus(SessionTransitionStage.STARTING.status, fade = false)
        visibility = VISIBLE
        alpha = 1f
        loadingDetails.visibility = INVISIBLE
        if (!ValueAnimator.areAnimatorsEnabled()) return

        doOnPreDraw {
            val (x, y) = centerOnScreen()
            val (logoX, logoY) = logo.centerOnScreen()
            // The modern system splash enlarges the shared logo from its 108 dp viewport.
            val startScale = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 1.75f else 1f
            logo.translationX = x - logoX
            logo.translationY = y - logoY
            logo.scaleX = startScale
            logo.scaleY = startScale
            startupLogoPrepared = true
        }
    }

    fun animateStartupLogo(onFinished: () -> Unit) {
        if (startupLogoTransitionStarted) return
        startupLogoTransitionStarted = true
        if (!startupLogoPrepared || !ValueAnimator.areAnimatorsEnabled()) {
            onFinished()
            return
        }

        val peakScale = logo.scaleX * 1.08f
        logo.animate()
            .scaleX(peakScale)
            .scaleY(peakScale)
            .setDuration(170L)
            .setInterpolator(OvershootInterpolator())
            .withEndAction {
                logo.animate()
                    .translationX(0f)
                    .translationY(0f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(240L)
                    .setInterpolator(PathInterpolator(0.77f, 0f, 0.175f, 1f))
                    .withEndAction(onFinished)
                    .start()
            }
            .start()
    }

    fun cancelAnimations() {
        logo.animate().cancel()
        loadingDetails.animate().cancel()
        statusView.animate().cancel()
        progressFill.animate().cancel()
        animate().cancel()
    }

    private fun View.centerOnScreen(): Pair<Float, Float> {
        val location = IntArray(2)
        getLocationOnScreen(location)
        return (location[0] + width / 2f) to (location[1] + height / 2f)
    }

    fun show(stage: SessionTransitionStage, animateIn: Boolean = true) {
        logo.translationX = 0f
        logo.translationY = 0f
        logo.scaleX = 1f
        logo.scaleY = 1f
        animate().cancel()
        progressFill.animate().cancel()
        loadingDetails.animate().cancel()
        progressFill.scaleX = stage.fraction
        setLoadingStatus(stage.status, fade = false)
        val fadeDetails = !animateIn && ValueAnimator.areAnimatorsEnabled()
        loadingDetails.alpha = if (fadeDetails) 0f else 1f
        loadingDetails.visibility = VISIBLE
        visibility = VISIBLE
        if (fadeDetails) {
            loadingDetails.animate().alpha(1f).setDuration(220L).setInterpolator(easeOut).start()
        }
        if (animateIn) {
            animate().alpha(1f).setDuration(180L).start()
        } else {
            alpha = 1f
        }
    }

    fun advance(stage: SessionTransitionStage) {
        if (visibility != VISIBLE) return
        if (loadingStatus != stage.status) {
            setLoadingStatus(stage.status, fade = true)
        }
        progressFill.animate().scaleX(stage.fraction)
            .setDuration(160L)
            .setInterpolator(LinearInterpolator())
            .start()
    }

    private fun setLoadingStatus(text: Int, fade: Boolean) {
        loadingStatus = text
        statusView.animate().cancel()
        if (!fade || !ValueAnimator.areAnimatorsEnabled()) {
            statusView.alpha = 1f
            statusView.setText(text)
            return
        }

        statusView.animate().alpha(0f).setDuration(80L).setInterpolator(easeOut).withEndAction {
            statusView.setText(text)
            statusView.animate().alpha(1f).setDuration(160L).setInterpolator(easeOut).start()
        }.start()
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
