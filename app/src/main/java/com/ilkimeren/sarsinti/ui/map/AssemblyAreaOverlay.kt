package com.ilkimeren.sarsinti.ui.map

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Point
import android.graphics.RectF
import com.ilkimeren.sarsinti.data.model.AssemblyArea
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay

/**
 * Toplanma alanı katmanı (15): deprem dairelerinden ve Konumum elmasından ayırt edilsin diye
 * yuvarlak köşeli kare. Dokunmaları yakalamaz; deprem işaretlerine dokunma bozulmaz.
 */
class AssemblyAreaOverlay(
    private val density: Float,
    fillColor: Int,
    outlineColor: Int,
) : Overlay() {

    private var areas: List<AssemblyArea> = emptyList()

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = fillColor
    }
    private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = OUTLINE_DP * density
        color = outlineColor
    }
    private val point = Point()
    private val rect = RectF()

    fun setAreas(areas: List<AssemblyArea>) {
        this.areas = areas
    }

    override fun draw(canvas: Canvas, mapView: MapView, shadow: Boolean) {
        if (shadow || areas.isEmpty()) return
        val half = HALF_SIZE_DP * density
        val corner = CORNER_DP * density
        val projection = mapView.projection
        val bounds = projection.boundingBox
        for (area in areas) {
            if (!bounds.contains(area.latitude, area.longitude)) continue
            projection.toPixels(org.osmdroid.util.GeoPoint(area.latitude, area.longitude), point)
            rect.set(point.x - half, point.y - half, point.x + half, point.y + half)
            canvas.drawRoundRect(rect, corner, corner, fillPaint)
            canvas.drawRoundRect(rect, corner, corner, outlinePaint)
        }
    }

    private companion object {
        const val HALF_SIZE_DP = 7f
        const val CORNER_DP = 2f
        const val OUTLINE_DP = 2f
    }
}
