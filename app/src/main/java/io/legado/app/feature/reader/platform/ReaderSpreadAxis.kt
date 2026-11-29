package io.legado.app.feature.reader.platform

import android.graphics.Canvas
import android.graphics.Paint

/** Fixed book-spine line in output pixels, independent of the moving page textures. */
internal data class ReaderSpreadAxis(
    val topPx: Float,
    val bottomPx: Float,
    val widthPx: Float,
    val colorArgb: Int,
) {
    fun draw(canvas: Canvas, centerX: Float, paint: Paint) {
        paint.color = colorArgb
        val half = widthPx / 2f
        canvas.drawRect(centerX - half, topPx, centerX + half, bottomPx, paint)
    }
}
