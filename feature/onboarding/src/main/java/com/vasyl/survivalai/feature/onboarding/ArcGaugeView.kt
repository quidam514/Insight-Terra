@file:Suppress("MagicNumber")

package com.vasyl.survivalai.feature.onboarding

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Parcel
import android.os.Parcelable
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import android.view.animation.PathInterpolator
import androidx.core.graphics.toColorInt

class ArcGaugeView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density
    private val strokeWidthPx = 6f * density
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = "#181D2B".toColorInt()
        strokeCap = Paint.Cap.ROUND
        strokeWidth = strokeWidthPx
    }
    private val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = "#00E5C8".toColorInt()
        strokeCap = Paint.Cap.ROUND
        strokeWidth = strokeWidthPx
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#DFE3EC".toColorInt()
        textAlign = Paint.Align.CENTER
        textSize = sp(14f)
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    private val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#3D4557".toColorInt()
        textAlign = Paint.Align.CENTER
        textSize = sp(10f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }

    private val arcRect = RectF()
    private var targetProgress: Float = 0f
    private var renderedProgress: Float = 0f
    private var valueText: String = ""
    private var unitText: String = ""
    private var firstDrawAnimated = false
    private var progressAnimator: ValueAnimator? = null

    fun setActiveColor(color: Int) {
        if (activePaint.color == color) return
        activePaint.color = color
        invalidate()
    }

    fun setLabels(value: String, unit: String) {
        valueText = value
        unitText = unit
        invalidate()
    }

    fun setGaugeProgress(target: Float, animate: Boolean = true) {
        val clamped = target.coerceIn(0f, 1f)
        targetProgress = clamped
        progressAnimator?.cancel()

        if (animate && !firstDrawAnimated) {
            progressAnimator = ValueAnimator.ofFloat(0f, clamped).apply {
                duration = 600L
                interpolator = PathInterpolator(0.4f, 0f, 0.2f, 1f)
                addUpdateListener { animator ->
                    renderedProgress = animator.animatedValue as Float
                    invalidate()
                }
                start()
            }
            firstDrawAnimated = true
            return
        }

        if (animate) {
            progressAnimator = ValueAnimator.ofFloat(renderedProgress, clamped).apply {
                duration = 220L
                interpolator = PathInterpolator(0.4f, 0f, 0.2f, 1f)
                addUpdateListener { animator ->
                    renderedProgress = animator.animatedValue as Float
                    invalidate()
                }
                start()
            }
        } else {
            renderedProgress = clamped
            invalidate()
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        progressAnimator?.cancel()
    }

    override fun onSaveInstanceState(): Parcelable {
        return SavedState(super.onSaveInstanceState()).also { state ->
            state.firstDrawAnimated = firstDrawAnimated
            state.renderedProgress = renderedProgress
            state.targetProgress = targetProgress
            state.valueText = valueText
            state.unitText = unitText
            state.activeColor = activePaint.color
        }
    }

    override fun onRestoreInstanceState(state: Parcelable?) {
        if (state !is SavedState) {
            super.onRestoreInstanceState(state)
            return
        }
        super.onRestoreInstanceState(state.superState)
        firstDrawAnimated = state.firstDrawAnimated
        renderedProgress = state.renderedProgress
        targetProgress = state.targetProgress
        valueText = state.valueText
        unitText = state.unitText
        activePaint.color = state.activeColor
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val horizontalInset = strokeWidthPx / 2f + paddingLeft
        val verticalInset = strokeWidthPx / 2f + paddingTop
        arcRect.set(
            horizontalInset,
            verticalInset,
            width - paddingRight - strokeWidthPx / 2f,
            height - paddingBottom - strokeWidthPx / 2f,
        )

        canvas.drawArc(arcRect, 150f, 240f, false, trackPaint)
        canvas.drawArc(arcRect, 150f, renderedProgress.coerceIn(0f, 1f) * 240f, false, activePaint)

        val centerX = width / 2f
        val centerY = height / 2f + dp(4f)
        canvas.drawText(valueText, centerX, centerY, valuePaint)
        canvas.drawText(unitText, centerX, height - dp(10f), unitPaint)
    }

    private fun dp(value: Float): Float = value * density

    private fun sp(value: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP,
        value,
        resources.displayMetrics,
    )

    private class SavedState : BaseSavedState {
        var firstDrawAnimated: Boolean = false
        var renderedProgress: Float = 0f
        var targetProgress: Float = 0f
        var valueText: String = ""
        var unitText: String = ""
        var activeColor: Int = "#00E5C8".toColorInt()

        constructor(superState: Parcelable?) : super(superState)

        private constructor(parcel: Parcel) : super(parcel) {
            firstDrawAnimated = parcel.readInt() == 1
            renderedProgress = parcel.readFloat()
            targetProgress = parcel.readFloat()
            valueText = parcel.readString().orEmpty()
            unitText = parcel.readString().orEmpty()
            activeColor = parcel.readInt()
        }

        override fun writeToParcel(out: Parcel, flags: Int) {
            super.writeToParcel(out, flags)
            out.writeInt(if (firstDrawAnimated) 1 else 0)
            out.writeFloat(renderedProgress)
            out.writeFloat(targetProgress)
            out.writeString(valueText)
            out.writeString(unitText)
            out.writeInt(activeColor)
        }

        companion object CREATOR : Parcelable.Creator<SavedState> {
            override fun createFromParcel(parcel: Parcel): SavedState = SavedState(parcel)

            override fun newArray(size: Int): Array<SavedState?> = arrayOfNulls(size)
        }
    }
}
