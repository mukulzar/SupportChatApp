package com.mukulzar.customercare

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatImageView

class InitialsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : AppCompatImageView(context, attrs, defStyleAttr) {

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }

    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textBounds = Rect()
    private var initials: String = ""

    private val colors = listOf(
        "#E57373", "#F06292", "#BA68C8", "#9575CD",
        "#7986CB", "#64B5F6", "#4FC3F7", "#4DD0E1",
        "#4DB6AC", "#81C784", "#AED581", "#FFD54F",
        "#FFB74D", "#FF8A65", "#A1887F", "#90A4AE"
    )

    fun setName(name: String?) {
        initials = getInitials(name ?: "")
        backgroundPaint.color = Color.parseColor(getColorForName(name ?: ""))
        invalidate()
    }

    private fun getInitials(name: String): String {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return "?"

        val parts = trimmedName.split(" ").filter { it.isNotEmpty() }

        return when {
            parts.size >= 2 -> {
                "${parts.first().first().uppercaseChar()}${parts.last().first().uppercaseChar()}"
            }
            parts.size == 1 -> {
                parts.first().first().uppercaseChar().toString()
            }
            else -> "?"
        }
    }

    private fun getColorForName(name: String): String {
        val hash = name.hashCode()
        val index = kotlin.math.abs(hash) % colors.size
        return colors[index]
    }

    override fun onDraw(canvas: Canvas) {
        if (initials.isEmpty()) {
            super.onDraw(canvas)
            return
        }

        val width = width.toFloat()
        val height = height.toFloat()
        val radius = minOf(width, height) / 2f

        canvas.drawCircle(width / 2f, height / 2f, radius, backgroundPaint)

        textPaint.textSize = radius * 0.8f

        textPaint.getTextBounds(initials, 0, initials.length, textBounds)
        val textX = width / 2f
        val textY = height / 2f - textBounds.exactCenterY()

        canvas.drawText(initials, textX, textY, textPaint)
    }
}