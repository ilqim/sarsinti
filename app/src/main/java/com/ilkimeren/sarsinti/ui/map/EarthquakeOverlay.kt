package com.ilkimeren.sarsinti.ui.map

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Point
import android.view.MotionEvent
import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.util.MarkerSize
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.Projection
import org.osmdroid.views.overlay.Overlay
import kotlin.math.hypot

/**
 * Depremleri haritada renkli daireler olarak çizen katman.
 *
 * Yüzlerce `Marker` nesnesi yerine tek bir katman kullanılır: 30 günlük veri (~700 deprem) akıcı
 * çizilir. Renk listedeki renk koduyla aynıdır, yarıçap [MarkerSize]'dan gelir; büyük depremler
 * küçüklerin üstünde kalsın diye küçükten büyüğe çizilir.
 *
 * @param density Ekran yoğunluğu (dp → px).
 * @param fillColorFor Büyüklüğe göre dolgu rengi (ARGB).
 * @param outlineColor Dairelerin kenar rengi; seçili deprem kalın kenarla çizilir.
 * @param onTap Dokunulan deprem; boş yere dokunulursa `null`. `null` verilirse katman dokunmaya tepki vermez.
 */
class EarthquakeOverlay(
    private val density: Float,
    private val fillColorFor: (magnitude: Double) -> Int,
    private val outlineColor: Int,
    private val onTap: ((Earthquake?) -> Unit)? = null,
) : Overlay() {

    private var earthquakes: List<Earthquake> = emptyList()
    private var selectedEventId: String? = null

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = outlineColor
    }
    private val point = Point()

    /** Çizilecek depremleri ve seçili olanı günceller; çağıran sonra `mapView.invalidate()` yapar. */
    fun setData(earthquakes: List<Earthquake>, selectedEventId: String?) {
        this.earthquakes = earthquakes.sortedBy { it.magnitude }
        this.selectedEventId = selectedEventId
    }

    override fun draw(canvas: Canvas, mapView: MapView, shadow: Boolean) {
        if (shadow) return
        val projection = mapView.projection
        var selected: Earthquake? = null
        for (earthquake in earthquakes) {
            if (earthquake.eventId == selectedEventId) {
                selected = earthquake // en sonda, en üstte çizilir
                continue
            }
            drawCircle(canvas, projection, earthquake, isSelected = false)
        }
        selected?.let { drawCircle(canvas, projection, it, isSelected = true) }
    }

    private fun drawCircle(
        canvas: Canvas,
        projection: Projection,
        earthquake: Earthquake,
        isSelected: Boolean,
    ) {
        projection.toPixels(GeoPoint(earthquake.latitude, earthquake.longitude), point)
        val radius = MarkerSize.radiusDp(earthquake.magnitude) * density * (if (isSelected) 1.3f else 1f)
        fillPaint.color = fillColorFor(earthquake.magnitude)
        outlinePaint.strokeWidth = (if (isSelected) 3f else 1f) * density
        canvas.drawCircle(point.x.toFloat(), point.y.toFloat(), radius, fillPaint)
        canvas.drawCircle(point.x.toFloat(), point.y.toFloat(), radius, outlinePaint)
    }

    override fun onSingleTapConfirmed(e: MotionEvent, mapView: MapView): Boolean {
        val callback = onTap ?: return false
        val projection = mapView.projection
        // Parmakla küçük daireleri tutturmak zor; her daireye en az bu kadar dokunma payı verilir.
        val minTouchRadius = TOUCH_RADIUS_DP * density
        // Üstte çizilen (büyük) depremler önce denenir.
        val hit = earthquakes.asReversed().firstOrNull { earthquake ->
            projection.toPixels(GeoPoint(earthquake.latitude, earthquake.longitude), point)
            val radius = maxOf(MarkerSize.radiusDp(earthquake.magnitude) * density, minTouchRadius)
            hypot(e.x - point.x, e.y - point.y) <= radius
        }
        callback(hit)
        return hit != null
    }

    private companion object {
        const val TOUCH_RADIUS_DP = 16f
    }
}
