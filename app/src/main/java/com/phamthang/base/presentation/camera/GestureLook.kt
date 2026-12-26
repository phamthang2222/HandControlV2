package com.phamthang.base.presentation.camera

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import androidx.annotation.StringRes
import androidx.appcompat.content.res.AppCompatResources
import com.phamthang.base.R
import com.phamthang.base.domain.hand.HandGesture

@get:StringRes
val HandGesture.title: Int
    get() = when (this) {
        HandGesture.ONE_FINGER -> R.string.gesture_one_finger
        HandGesture.TWO_FINGERS -> R.string.gesture_two_fingers
        HandGesture.OPEN_PALM -> R.string.gesture_open_palm
        HandGesture.FIST -> R.string.gesture_fist
    }

fun HandGesture.picture(context: Context): Drawable? = when (this) {
    HandGesture.ONE_FINGER -> AppCompatResources.getDrawable(context, R.drawable.img_gesture_one_finger)
    // The design has no picture of this gesture.
    HandGesture.TWO_FINGERS -> TextDrawable(TWO_FINGERS_EMOJI)
    HandGesture.OPEN_PALM -> AppCompatResources.getDrawable(context, R.drawable.img_gesture_open_palm)
    HandGesture.FIST -> AppCompatResources.getDrawable(context, R.drawable.img_gesture_fist)
}

private const val TWO_FINGERS_EMOJI = "\u270C\uFE0F"

/** Draws a short text, such as an emoji, as large as fits. */
private class TextDrawable(private val text: String) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

    override fun draw(canvas: Canvas) {
        paint.textSize = minOf(bounds.width(), bounds.height()) * FILL
        val middle = (paint.ascent() + paint.descent()) / 2
        canvas.drawText(text, bounds.exactCenterX(), bounds.exactCenterY() - middle, paint)
    }

    override fun getIntrinsicWidth() = SIZE
    override fun getIntrinsicHeight() = SIZE

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    private companion object {
        const val SIZE = 512
        const val FILL = 0.72f
    }
}
