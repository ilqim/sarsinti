package com.ilkimeren.sarsinti.ui.map

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Point
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay

/**
 * Konumum işareti: deprem dairelerinden ayırt edilsin diye kenarlıklı bir elmas. Dokunmaları
 * yakalamaz; deprem işaretlerine dokunma bozulmaz.
 */
class HomeMarkerOverlay(
    private val density: Float,
    fillColor: Int,
    outlineColor: Int,
) : Overlay() {

    private var home: GeoPoint? = null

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
    private val path = Path()

    fun setHome(latitude: Double?, longitude: Double?) {
        home = if (latitude != null && longitude != null) GeoPoint(latitude, longitude) else null
    }

    override fun draw(canvas: Canvas, mapView: MapView, shadow: Boolean) {
        if (shadow) return
        val location = home ?: return
        mapView.projection.toPixels(location, point)
        val half = HALF_SIZE_DP * density
        path.reset()
        path.moveTo(point.x.toFloat(), point.y - half)
        path.lineTo(point.x + half, point.y.toFloat())
        path.lineTo(point.x.toFloat(), point.y + half)
        path.lineTo(point.x - half, point.y.toFloat())
        path.close()
        canvas.drawPath(path, fillPaint)
        canvas.drawPath(path, outlinePaint)
    }

    private companion object {
        const val HALF_SIZE_DP = 10f
        const val OUTLINE_DP = 2.5f
    }
}
