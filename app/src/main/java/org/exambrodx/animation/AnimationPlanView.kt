package org.exambrodx.animation

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.view.View

/**
 * Small Android-native renderer for the bounded Python animation-plan format.
 * It never evaluates Python and only renders the allowlisted operations.
 */
class AnimationPlanView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textSize = 24f * resources.displayMetrics.scaledDensity
    }

    private var message = ""
    private var textAlpha = 0f
    private var scaleFactor = 1f
    private var activeAnimator: AnimatorSet? = null

    init {
        setBackgroundColor(Color.rgb(20, 31, 50))
        contentDescription = "ExambroDX Python-generated native animation"
        minimumHeight = (200 * resources.displayMetrics.density).toInt()
    }

    fun play(plan: AnimationPlan) {
        cancelAnimation()
        message = plan.steps.firstOrNull { it.operation == "show_text" }?.text.orEmpty()
        textAlpha = 0f
        scaleFactor = 1f
        invalidate()

        val animations = plan.steps.mapNotNull { step ->
            when (step.operation) {
                "show_text" -> null
                "fade_in" -> ValueAnimator.ofFloat(textAlpha, 1f).apply {
                    duration = step.durationMs.toLong()
                    addUpdateListener {
                        textAlpha = it.animatedValue as Float
                        invalidate()
                    }
                }
                "wait" -> ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = step.durationMs.toLong()
                }
                "scale" -> ValueAnimator.ofFloat(
                    scaleFactor,
                    (step.factor ?: 1.12).toFloat()
                ).apply {
                    duration = step.durationMs.toLong()
                    addUpdateListener {
                        scaleFactor = it.animatedValue as Float
                        invalidate()
                    }
                }
                else -> null
            }
        }

        if (animations.isEmpty()) {
            textAlpha = 1f
            invalidate()
            return
        }

        activeAnimator = AnimatorSet().apply {
            playSequentially(animations)
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    activeAnimator = null
                }

                override fun onAnimationCancel(animation: Animator) {
                    activeAnimator = null
                }
            })
            start()
        }
    }

    fun cancelAnimation() {
        activeAnimator?.cancel()
        activeAnimator = null
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (message.isEmpty() || textAlpha <= 0f) return

        val centerX = width / 2f
        val centerY = height / 2f
        val baseline = centerY - (paint.ascent() + paint.descent()) / 2f
        val checkpoint = canvas.save()
        canvas.translate(centerX, centerY)
        canvas.scale(scaleFactor, scaleFactor)
        paint.alpha = (textAlpha.coerceIn(0f, 1f) * 255).toInt()
        canvas.drawText(message, 0f, baseline - centerY, paint)
        canvas.restoreToCount(checkpoint)
    }

    override fun onDetachedFromWindow() {
        cancelAnimation()
        super.onDetachedFromWindow()
    }
}
