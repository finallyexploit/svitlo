package dev.svitlo

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF

/** Полоса суток: окна отключений и текущий момент. */
object Timeline {
    private const val W = 1000
    private const val H = 40

    fun day(windows: List<PowerWindow>, nowMinute: Int, offColor: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val barTop = H * 0.30f
        val barBottom = H * 0.70f
        val radius = (barBottom - barTop) * 0.35f

        paint.color = 0x26FFFFFF
        canvas.drawRoundRect(RectF(0f, barTop, W.toFloat(), barBottom), radius, radius, paint)

        windows.forEach { window ->
            val left = window.startMin.coerceIn(0, 1440) / 1440f * W
            val right = window.endMin.coerceIn(0, 1440) / 1440f * W
            if (right <= left) return@forEach
            paint.color = offColor
            canvas.drawRoundRect(RectF(left + 1f, barTop, right - 1f, barBottom), radius, radius, paint)
        }

        paint.color = 0x33FFFFFF
        paint.strokeWidth = 1.2f
        for (hour in intArrayOf(6, 12, 18)) {
            val x = hour / 24f * W
            canvas.drawLine(x, barTop - 2f, x, barBottom + 2f, paint)
        }

        val x = (nowMinute.coerceIn(0, 1439) / 1440f) * W
        paint.color = 0xF2FFFFFF.toInt()
        paint.strokeWidth = 3f
        canvas.drawLine(x, 2f, x, H - 2f, paint)
        paint.style = Paint.Style.FILL
        canvas.drawCircle(x, H / 2f, 4.5f, paint)
        return bitmap
    }
}
