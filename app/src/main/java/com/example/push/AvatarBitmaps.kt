package com.example.push

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.abs

/** Круглая аватарка-«буква» для уведомления: те же цвета и правило выбора, что у AvatarView в интерфейсе. */
object AvatarBitmaps {
    private val palettes = arrayOf(
        intArrayOf(0xFFFF8A8A.toInt(), 0xFFE5486B.toInt()),
        intArrayOf(0xFFFFB454.toInt(), 0xFFE67E22.toInt()),
        intArrayOf(0xFFB388FF.toInt(), 0xFF7C4DFF.toInt()),
        intArrayOf(0xFF5EE6A8.toInt(), 0xFF1FAF7A.toInt()),
        intArrayOf(0xFF4FD8FF.toInt(), 0xFF1E9BD7.toInt()),
        intArrayOf(0xFF6FB7FF.toInt(), 0xFF3A74E0.toInt()),
        intArrayOf(0xFFFF8FD0.toInt(), 0xFFD6459A.toInt())
    )

    fun initials(name: String, sizePx: Int = 192): Bitmap {
        val colors = palettes[abs(name.hashCode()) % palettes.size]
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val radius = sizePx / 2f
        val circle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, sizePx.toFloat(), sizePx.toFloat(), colors[0], colors[1], Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(radius, radius, radius, circle)
        val letter = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = sizePx * 0.46f
        }
        val metrics = text.fontMetrics
        canvas.drawText(letter, radius, radius - (metrics.ascent + metrics.descent) / 2f, text)
        return bitmap
    }
}
