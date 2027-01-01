package com.drdisagree.xmorphclock.xposed.clock

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.graphics.RectF
import android.view.animation.PathInterpolator
import com.drdisagree.xmorphclock.engine.ClockFaceView
import com.drdisagree.xmorphclock.xposed.hook.isVisibleOnScreen
import com.drdisagree.xmorphclock.xposed.hook.onEachPreDraw
import com.drdisagree.xmorphclock.xposed.prefs.ModulePrefs
import com.drdisagree.xmorphclock.xposed.signal.ClockSignals
import java.lang.ref.WeakReference

object ClockController {

    private const val SIZE_DURATION = 500L
    private const val BURN_IN_DP = 6f
    private const val BURN_IN_MAX_DP = 24f
    private const val EDGE_MARGIN_DP = 12f
    private const val BURN_IN_STEP_DP = 2f
    private const val BURN_IN_STROKE_FACTOR = 0.8f
    private val EMPHASIZED = PathInterpolator(0.2f, 0f, 0f, 1f)

    private var viewRef: WeakReference<ClockFaceView>? = null
    private val content = RectF()
    private val location = IntArray(2)
    private var largeProgress = 1f

    val largeAmount: Float
        get() = largeProgress
    private var largeTarget = 1f
    private var largeAnimator: ValueAnimator? = null
    private var initialized = false

    fun init() {
        if (initialized) return
        initialized = true
        ClockSignals.addListener { view()?.let { applyProgress(it) } }
        ModulePrefs.addListener { view()?.postInvalidate() }
    }

    private fun isLarge(): Boolean? = if (ModulePrefs.isDynamicClock) ClockSignals.isLargeClock() else true

    fun attach(view: ClockFaceView) {
        viewRef = WeakReference(view)
        isLarge()?.let { snapLarge(if (it) 1f else 0f) }
        view.setLargeProgress(largeProgress)
        applyProgress(view)
        view.onEachPreDraw { onPreDraw(view) }
    }

    private fun view(): ClockFaceView? = viewRef?.get()

    private fun onPreDraw(view: ClockFaceView) {
        if (!view.isVisibleOnScreen()) return
        isLarge()?.let { large -> snapLarge(if (large) 1f else 0f) }
        if (view.translationX != 0f) view.translationX = 0f
        if (view.translationY != 0f) view.translationY = 0f
    }

    private fun applyProgress(view: ClockFaceView) {
        view.setAmbient(false)
        view.instantReveal = true
        view.setAodProgress(0f)
        view.setSleepProgress(0f)
    }

    private fun snapLarge(target: Float) {
        if (largeTarget == target && largeAnimator == null && largeProgress == target) return
        largeTarget = target
        largeAnimator?.cancel()
        largeAnimator = null
        largeProgress = target
        view()?.setLargeProgress(target)
    }

    private fun animateLarge(target: Float) {
        if (largeTarget == target && (largeAnimator != null || largeProgress == target)) return
        largeTarget = target
        largeAnimator?.cancel()
        largeAnimator = ValueAnimator.ofFloat(largeProgress, target).apply {
            duration = SIZE_DURATION
            interpolator = EMPHASIZED
            addUpdateListener { animator ->
                largeProgress = animator.animatedValue as Float
                view()?.setLargeProgress(largeProgress)
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (largeAnimator === animation) largeAnimator = null
                }
            })
            start()
        }
    }
}
