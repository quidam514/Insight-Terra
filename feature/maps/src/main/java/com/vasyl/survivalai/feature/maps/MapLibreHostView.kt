package com.vasyl.survivalai.feature.maps

import android.content.Context
import android.graphics.Color
import android.graphics.PointF
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView

internal class MapLibreHostView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : FrameLayout(context, attrs) {
    val mapView: MapView = MapView(context).apply {
        onCreate(null)
    }

    private val scaleBarView = MapScaleBarView(context)
    private val markerCalloutView = MarkerCalloutView(context)

    init {
        addView(
            mapView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
        )
        addView(
            scaleBarView,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.START or Gravity.BOTTOM
                val margin = (16 * resources.displayMetrics.density).roundToInt()
                leftMargin = margin
                bottomMargin = margin
            },
        )
        addView(
            markerCalloutView,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT),
        )
    }

    fun updateScaleBar(position: CameraPosition?) {
        scaleBarView.update(position = position, availableWidthPx = width)
    }

    fun setScaleBarVisible(visible: Boolean) {
        scaleBarView.visibility = if (visible) View.VISIBLE else View.GONE
    }

    fun updateMarkerCallout(
        mapLibreMap: MapLibreMap?,
        selectedPlace: MapPlaceSelection?,
        activeNavigationTarget: MapPlaceSelection?,
    ) {
        val highlightedPlace = selectedPlace ?: activeNavigationTarget
        val map = mapLibreMap
        if (highlightedPlace == null || map == null) {
            markerCalloutView.visibility = View.GONE
            return
        }
        val screenPoint = map.projection.toScreenLocation(
            org.maplibre.android.geometry.LatLng(
                highlightedPlace.latitude,
                highlightedPlace.longitude,
            ),
        )
        markerCalloutView.update(
            screenPoint = PointF(screenPoint.x.toFloat(), screenPoint.y.toFloat()),
            title = highlightedPlace.title,
            subtitle = highlightedPlace.subtitle.ifBlank {
                if (highlightedPlace == activeNavigationTarget) "Active target" else "Selected place"
            },
            hostWidth = width,
            hostHeight = height,
        )
    }
}

private class MapScaleBarView(
    context: Context,
) : LinearLayout(context) {
    private val labelView = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 11f
        setShadowLayer(8f, 0f, 0f, Color.parseColor("#6610181F"))
    }
    private val barView = View(context).apply {
        setBackgroundColor(Color.parseColor("#DDEAF4"))
    }

    init {
        orientation = VERTICAL
        gravity = Gravity.START
        setPadding(0, 0, 0, 0)
        addView(
            labelView,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT),
        )
        addView(
            barView,
            LayoutParams((72 * resources.displayMetrics.density).roundToInt(), (3 * resources.displayMetrics.density).roundToInt()).apply {
                topMargin = (6 * resources.displayMetrics.density).roundToInt()
            },
        )
        background = null
    }

    fun update(
        position: CameraPosition?,
        availableWidthPx: Int,
    ) {
        val cameraPosition = position ?: run {
            visibility = View.GONE
            return
        }
        val latitude = cameraPosition.target?.latitude ?: run {
            visibility = View.GONE
            return
        }
        val zoom = cameraPosition.zoom
        val widthPx = availableWidthPx.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
        val metersPerPixel = 156543.03392 * cos(Math.toRadians(latitude)) / 2.0.pow(zoom)
        if (!metersPerPixel.isFinite() || metersPerPixel <= 0.0) {
            visibility = View.GONE
            return
        }

        val maxBarWidthPx = (widthPx * 0.22).roundToInt().coerceAtLeast((72 * resources.displayMetrics.density).roundToInt())
        val idealDistanceMeters = metersPerPixel * maxBarWidthPx
        val roundedDistanceMeters = roundToNiceDistance(idealDistanceMeters)
        val resolvedWidthPx = (roundedDistanceMeters / metersPerPixel).roundToInt()
            .coerceAtLeast((48 * resources.displayMetrics.density).roundToInt())
        barView.layoutParams = (barView.layoutParams as LayoutParams).apply {
            width = resolvedWidthPx
        }
        labelView.text = formatScaleDistance(roundedDistanceMeters)
        visibility = View.VISIBLE
    }

    private fun roundToNiceDistance(distanceMeters: Double): Double {
        if (distanceMeters <= 0.0) return 0.0
        val exponent = floor(log10(distanceMeters))
        val step = 10.0.pow(exponent)
        val normalized = distanceMeters / step
        val niceNormalized = when {
            normalized >= 5.0 -> 5.0
            normalized >= 2.0 -> 2.0
            else -> 1.0
        }
        return niceNormalized * step
    }

    private fun formatScaleDistance(distanceMeters: Double): String = when {
        distanceMeters >= 1_000.0 -> {
            val kilometers = distanceMeters / 1_000.0
            if (kilometers >= 10.0 || kilometers == kilometers.roundToInt().toDouble()) {
                "${kilometers.roundToInt()} km"
            } else {
                String.format(java.util.Locale.US, "%.1f km", kilometers)
            }
        }

        else -> "${distanceMeters.roundToInt()} m"
    }
}

private class MarkerCalloutView(
    context: Context,
) : LinearLayout(context) {
    private val titleView = TextView(context).apply {
        setTextColor(Color.parseColor("#F5FBFF"))
        textSize = 13f
    }
    private val subtitleView = TextView(context).apply {
        setTextColor(Color.parseColor("#A6C7D1"))
        textSize = 11f
    }
    private val verticalOffsetPx = (18 * resources.displayMetrics.density).roundToInt()
    private val horizontalPaddingPx = (12 * resources.displayMetrics.density).roundToInt()
    private val verticalPaddingPx = (8 * resources.displayMetrics.density).roundToInt()

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(horizontalPaddingPx, verticalPaddingPx, horizontalPaddingPx, verticalPaddingPx)
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 16f * resources.displayMetrics.density
            setColor(Color.parseColor("#D9111E26"))
            setStroke((1 * resources.displayMetrics.density).roundToInt(), Color.parseColor("#4D89A4B0"))
        }
        elevation = 12f * resources.displayMetrics.density
        addView(
            titleView,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT),
        )
        addView(
            subtitleView,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT),
        )
        visibility = View.GONE
    }

    fun update(
        screenPoint: PointF,
        title: String,
        subtitle: String,
        hostWidth: Int,
        hostHeight: Int,
    ) {
        if (hostWidth <= 0 || hostHeight <= 0) {
            visibility = View.GONE
            return
        }
        titleView.text = title
        subtitleView.text = subtitle
        post {
            val desiredX = screenPoint.x - (width / 2f)
            val desiredY = screenPoint.y - height - verticalOffsetPx
            translationX = desiredX.coerceIn(12f, (hostWidth - width - 12).toFloat().coerceAtLeast(12f))
            translationY = desiredY.coerceIn(12f, (hostHeight - height - 12).toFloat().coerceAtLeast(12f))
            visibility = View.VISIBLE
        }
    }
}
