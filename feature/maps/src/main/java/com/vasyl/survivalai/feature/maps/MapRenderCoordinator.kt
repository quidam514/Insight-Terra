@file:Suppress("DEPRECATION")

package com.vasyl.survivalai.feature.maps

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.location.Location
import android.graphics.PointF
import android.util.Log
import android.view.Gravity
import android.view.View
import com.vasyl.survivalai.core.common.model.GeoBounds
import com.vasyl.survivalai.core.common.model.GpsTelemetry
import com.vasyl.survivalai.core.common.model.LocationSnapshot
import com.vasyl.survivalai.core.common.model.SavedLocationSummary
import com.vasyl.survivalai.core.common.model.SavedMapViewport
import com.vasyl.survivalai.core.common.model.haversineDistanceMeters
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.maplibre.android.annotations.Marker
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.annotations.Polyline
import org.maplibre.android.annotations.PolylineOptions
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.location.LocationComponentActivationOptions
import org.maplibre.android.location.LocationComponentOptions
import org.maplibre.android.location.modes.CameraMode
import org.maplibre.android.location.modes.RenderMode
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.FillExtrusionLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.layers.PropertyFactory.fillExtrusionBase
import org.maplibre.android.style.layers.PropertyFactory.fillExtrusionColor
import org.maplibre.android.style.layers.PropertyFactory.fillExtrusionHeight
import org.maplibre.android.style.layers.PropertyFactory.fillExtrusionOpacity
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.sources.VectorSource
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Feature
import org.maplibre.geojson.Geometry
import org.maplibre.geojson.LineString
import org.maplibre.geojson.MultiLineString
import org.maplibre.geojson.MultiPoint
import org.maplibre.geojson.MultiPolygon
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import org.json.JSONObject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.roundToInt

class MapRenderCoordinator(
    private val onViewportPersisted: (SavedMapViewport) -> Unit,
) : MapsRuntimeEngine {
    private val renderStateFlow = MutableStateFlow<MapRenderState>(MapRenderState.Uninitialized)
    override val renderState: StateFlow<MapRenderState> = renderStateFlow.asStateFlow()
    private val streetLabelsFlow = MutableStateFlow<List<MapStreetLabelUi>>(emptyList())
    override val streetLabels: StateFlow<List<MapStreetLabelUi>> = streetLabelsFlow.asStateFlow()

    private var hostView: MapLibreHostView? = null
    private var mapView: MapView? = null
    private var mapLibreMap: MapLibreMap? = null
    private var currentStyle: Style? = null
    private var currentStyleLoadId: Long = 0L
    private var activePack: MapPackRuntime? = null
    private var supportingOverlays: List<MapPackRuntime> = emptyList()
    private var lastTileError: String = ""
    private var latestContext: MapsRuntimeContext? = null
    private var onUserCameraGesture: (() -> Unit)? = null
    private var onMapLongPress: ((Double, Double) -> Unit)? = null
    private var onPlaceSelection: ((MapPlaceSelection?) -> Unit)? = null
    private var onSearchResults: ((List<MapSearchResultUi>) -> Unit)? = null
    private var onRouteGuidance: ((NativeRouteGuidanceUi?) -> Unit)? = null
    private var onDiagnostics: ((MapDiagnosticsUi) -> Unit)? = null
    private var destroyed = false
    private var activeRouteSnapshot = RuntimeRouteSnapshot()
    private var currentPitch = 0.0
    private var currentMapLabelLocale = MapLabelLocale.Device
    private var lastAppliedOverlaySignature: String? = null
    private var overlayBoundaryPolylines: List<Polyline> = emptyList()
    private var overlayAnchorMarker: Marker? = null
    private var lastOverlayAnnotationSignature: String? = null
    private var activeStreetLabelAnchors: List<StreetLabelAnchor> = emptyList()
    private val pendingStyleLoad = PendingMapRequest<Style>()

    private val mapClickListener = MapLibreMap.OnMapClickListener { tappedPoint ->
        val context = latestContext ?: return@OnMapClickListener false
        if (expandWaypointCluster(tappedPoint)) {
            return@OnMapClickListener true
        }
        onPlaceSelection?.invoke(
            findTappedOverlaySelection(tappedPoint) ?: findTappedPlaceSelection(tappedPoint, context),
        )
        true
    }
    private val mapLongClickListener = MapLibreMap.OnMapLongClickListener { coordinates ->
        onMapLongPress?.invoke(coordinates.latitude, coordinates.longitude)
        true
    }
    private val idleListener = MapView.OnDidBecomeIdleListener {
        persistViewport()
        hostView?.updateScaleBar(mapLibreMap?.cameraPosition)
        refreshMarkerCallout()
        updateProjectedStreetLabels()
        recoverTileSourceFailureAfterIdle()
        publishDiagnostics()
    }
    private val mapLoadFailureListener = MapView.OnDidFailLoadingMapListener { error ->
        markTileSourceFailure(error)
        pendingStyleLoad.current()?.let { continuation ->
            if (continuation.isActive && !destroyed && pendingStyleLoad.clear(continuation)) {
                continuation.resumeWithException(
                    IllegalStateException(
                        error.ifBlank { "The map style could not be loaded." },
                    ),
                )
            }
        }
    }
    private val glyphsErrorListener = MapView.OnGlyphsErrorListener { _, fontRangeStart, fontRangeEnd ->
        markTileSourceFailure(
            "Map glyphs could not be loaded for range $fontRangeStart-$fontRangeEnd.",
        )
    }
    private val spriteErrorListener = MapView.OnSpriteErrorListener { spriteId, error ->
        val normalizedError = error.ifBlank { "A sprite asset could not be loaded." }
        val spriteLabel = spriteId.takeIf(String::isNotBlank)?.let { " Sprite: $it." }.orEmpty()
        markTileSourceFailure("$normalizedError$spriteLabel")
    }
    private val cameraMoveListener = MapLibreMap.OnCameraMoveListener {
        refreshMarkerCallout()
        updateProjectedStreetLabels()
        publishDiagnostics()
    }

    override fun setOnUserCameraGestureListener(listener: () -> Unit) {
        onUserCameraGesture = listener
    }

    override fun setOnMapLongPressListener(listener: (Double, Double) -> Unit) {
        onMapLongPress = listener
    }

    override fun setOnPlaceSelectionListener(listener: (MapPlaceSelection?) -> Unit) {
        onPlaceSelection = listener
    }

    override fun setOnSearchResultsListener(listener: (List<MapSearchResultUi>) -> Unit) {
        onSearchResults = listener
        latestContext?.let(::publishRuntimeSearchResults) ?: listener(emptyList())
    }

    override fun setOnRouteGuidanceListener(listener: (NativeRouteGuidanceUi?) -> Unit) {
        onRouteGuidance = listener
        listener(activeRouteSnapshot.guidance)
    }

    override fun setOnDiagnosticsListener(listener: (MapDiagnosticsUi) -> Unit) {
        onDiagnostics = listener
        listener(diagnostics())
    }

    override fun createView(context: Context): View = MapLibreHostView(context)

    override suspend fun attach(view: View) {
        val host = view as? MapLibreHostView ?: return
        destroyed = false
        hostView = host
        mapView = host.mapView
        Log.i(TAG, "Attaching MapLibre renderer")
        renderStateFlow.value = MapRenderState.InitializingRenderer
        val resolvedMap = suspendCancellableCoroutine<MapLibreMap> { continuation ->
            host.mapView.getMapAsync { map ->
                val isCurrentHost = hostView === host && mapView === host.mapView
                if (!shouldAcceptMapCallback(continuation.isActive, destroyed, isCurrentHost)) {
                    return@getMapAsync
                }
                configureMapUi(host, map)
                continuation.resume(map)
            }
        }
        mapLibreMap = resolvedMap
        resolvedMap.addOnCameraMoveListener(cameraMoveListener)
        host.mapView.addOnDidBecomeIdleListener(idleListener)
        host.mapView.addOnDidFailLoadingMapListener(mapLoadFailureListener)
        host.mapView.addOnGlyphsErrorListener(glyphsErrorListener)
        host.mapView.addOnSpriteErrorListener(spriteErrorListener)
            updateViewportPadding()
        refreshMarkerCallout()
        publishDiagnostics()
    }

    override fun onStart() {
        mapView?.onStart()
    }

    override fun onResume() {
        mapView?.onResume()
    }

    override fun onPause() {
        persistViewport()
        mapView?.onPause()
    }

    override fun onStop() {
        persistViewport()
        mapView?.onStop()
    }

    override fun onDestroy() {
        if (destroyed) return
        destroyed = true
        pendingStyleLoad.cancel()
        val currentMapView = mapView
        persistViewport()
        runCatching { currentMapView?.onPause() }
        runCatching { currentMapView?.onStop() }
        detach()
        runCatching { currentMapView?.onDestroy() }
    }

    override fun onLowMemory() {
        mapView?.onLowMemory()
    }

    // Keep renderer state transitions and their terminal recovery boundary together.
    @Suppress("TooGenericExceptionCaught", "LongMethod", "CyclomaticComplexMethod", "ReturnCount")
    override suspend fun loadPack(
        pack: MapPackRuntime?,
        supportingOverlays: List<MapPackRuntime>,
    ) {
        try {
            activePack = pack
            activeStreetLabelAnchors = extractStreetLabelAnchors(pack)
            streetLabelsFlow.value = emptyList()
            this.supportingOverlays = supportingOverlays.filter { runtime ->
                runtime.isRenderable && runtime.hasRenderableOverlaySource()
            }
            val map = mapLibreMap ?: run {
                renderStateFlow.value = MapRenderState.Uninitialized
                return
            }
            val styleLoadId = ++currentStyleLoadId
            lastTileError = ""
            lastAppliedOverlaySignature = null
            clearOverlayAnnotations()
            lastOverlayAnnotationSignature = null
            currentStyle = null
            Log.i(TAG, "Loading map pack ${pack?.packId ?: "fallback-grid"}")

            if (pack == null) {
                OfflineArchiveTileProvider.clear()
                val loadedStyle = loadStyle(map, Style.Builder().fromUri(DEFAULT_STYLE_URI))
                if (styleLoadId != currentStyleLoadId) return
                currentStyle = loadedStyle
                finalizeStyleLoad(loadedStyle)
                renderStateFlow.value = MapRenderState.NoPack(noPackReason())
                return
            }

            if (!pack.isRenderable) {
                OfflineArchiveTileProvider.clear()
                val loadedStyle = loadStyle(map, Style.Builder().fromUri(DEFAULT_STYLE_URI))
                if (styleLoadId != currentStyleLoadId) return
                currentStyle = loadedStyle
                finalizeStyleLoad(loadedStyle)
                renderStateFlow.value = MapRenderState.InvalidPack(
                    errors = pack.validationErrors.ifEmpty { listOf("The active map pack is not renderable.") },
                )
                return
            }

            OfflineArchiveTileProvider.register(pack)

            val styleBuilder = when {
                !pack.resolvedStyleJson.isNullOrBlank() -> Style.Builder().fromJson(pack.resolvedStyleJson)
                !pack.stylePath.isNullOrBlank() -> Style.Builder().fromUri(FileUriAdapter.toFileUri(pack.stylePath))
                else -> Style.Builder().fromUri(DEFAULT_STYLE_URI)
            }

            renderStateFlow.value = MapRenderState.LoadingStyle
            val loadedStyle = try {
                loadStyle(map, styleBuilder)
            } catch (throwable: CancellationException) {
                throw throwable
            } catch (throwable: Exception) {
                val fallbackStyle = loadStyle(map, Style.Builder().fromUri(DEFAULT_STYLE_URI))
                if (styleLoadId != currentStyleLoadId) return
                currentStyle = fallbackStyle
                finalizeStyleLoad(fallbackStyle)
                Log.w(TAG, "Offline map style load failed for ${pack.packId}: ${throwable.message}")
                renderStateFlow.value = MapRenderState.StyleLoadFailed(
                    message = throwable.message ?: "The active map style could not be loaded.",
                )
                return
            }
            if (styleLoadId != currentStyleLoadId) return
            currentStyle = loadedStyle
            finalizeStyleLoad(loadedStyle)
            updateProjectedStreetLabels()
            renderStateFlow.value = MapRenderState.Ready(pack)
        } catch (throwable: CancellationException) {
            throw throwable
        } catch (throwable: Exception) {
            Log.e(TAG, "Map style load failed without a usable fallback.", throwable)
            renderStateFlow.value = MapRenderState.StyleLoadFailed(
                message = throwable.message ?: "The active map style could not be loaded.",
            )
        }
    }

    override fun updateContext(context: MapsRuntimeContext) {
        latestContext = context
        if (currentMapLabelLocale != context.mapLabelLocale) {
            currentMapLabelLocale = context.mapLabelLocale
            currentStyle?.let(::applyMapLabelLocalization)
        }
        activeRouteSnapshot = buildRuntimeRouteSnapshot(
            telemetry = context.telemetry,
            target = context.activeNavigationTarget,
            routeMode = context.routeMode,
            navigationOrigin = context.navigationOrigin,
            waypoints = context.navigationWaypoints,
            selectedAlternativeIndex = context.selectedRouteAlternativeIndex,
        )
        onRouteGuidance?.invoke(activeRouteSnapshot.guidance)
        publishRuntimeSearchResults(context)
        updateViewportPadding()
        updateLocationComponent(context)
        refreshMarkerCallout()
        currentStyle?.let(::replayLatestContext)
        publishDiagnostics()
    }

    override suspend fun centerOn(
        latitude: Double,
        longitude: Double,
        zoom: Double?,
        bearing: Double?,
        tilt: Double?,
    ) {
        val map = mapLibreMap ?: return
        val pack = activePack
        if (pack?.bounds != null && !pack.bounds.contains(latitude, longitude)) {
            renderStateFlow.value = MapRenderState.CameraOutOfBounds(
                "The requested coordinates are outside the active map bounds.",
            )
            return
        }

        val targetZoom = clampZoom(zoom ?: pack?.center?.zoom ?: DEFAULT_OPERATIONAL_ZOOM, pack)
        val targetLatLng = LatLng(latitude, longitude)
        val targetBearing = bearing?.let(::normalizeBearingDegrees)
        val targetTilt = tilt?.coerceIn(0.0, MAX_CAMERA_TILT_DEGREES)
        if (targetBearing == null && targetTilt == null) {
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(targetLatLng, targetZoom))
        } else {
            val builder = CameraPosition.Builder(map.cameraPosition)
                .target(targetLatLng)
                .zoom(targetZoom)
            targetBearing?.let(builder::bearing)
            targetTilt?.let { resolvedTilt ->
                builder.tilt(resolvedTilt)
                currentPitch = resolvedTilt
            }
            map.animateCamera(CameraUpdateFactory.newCameraPosition(builder.build()))
        }
        hostView?.updateScaleBar(map.cameraPosition)
        persistViewport()
        if (pack != null) {
            renderStateFlow.value = MapRenderState.Ready(pack)
        }
    }

    override suspend fun adjustZoom(delta: Double) {
        val map = mapLibreMap ?: return
        val position = map.cameraPosition
        val targetZoom = clampZoom(position.zoom + delta, activePack)
        Log.i(TAG, "Adjusting map zoom from ${position.zoom} to $targetZoom")
        map.animateCamera(
            CameraUpdateFactory.newCameraPosition(
                CameraPosition.Builder(position)
                    .zoom(targetZoom)
                    .build(),
            ),
        )
        hostView?.updateScaleBar(map.cameraPosition)
        persistViewport()
        activePack?.let { pack ->
            renderStateFlow.value = MapRenderState.Ready(pack)
        }
    }

    override suspend fun restoreViewport(viewport: SavedMapViewport?) {
        val map = mapLibreMap ?: return
        val pack = activePack
        val fallbackOverlayPack = preferredSupportingOverlayPack(supportingOverlays)
        if (viewport != null) {
            val bounds = pack?.bounds ?: fallbackOverlayPack?.bounds
            val viewportMatchesPack = when {
                pack != null -> viewport.packId.isNullOrBlank() || viewport.packId == pack.packId
                fallbackOverlayPack != null -> viewport.packId == fallbackOverlayPack.packId
                else -> viewport.packId.isNullOrBlank()
            }
            val withinBounds = bounds == null || bounds.contains(viewport.centerLat, viewport.centerLon)
            val shouldPreferPackOverview =
                pack?.packId == DEFAULT_STREET_DETAIL_PACK_ID &&
                    viewport.zoom < MIN_STREET_DETAIL_OVERVIEW_ZOOM
            if (viewportMatchesPack && withinBounds && !shouldPreferPackOverview) {
                currentPitch = viewport.pitch
                map.moveCamera(
                    CameraUpdateFactory.newCameraPosition(
                        CameraPosition.Builder()
                            .target(LatLng(viewport.centerLat, viewport.centerLon))
                            .zoom(clampZoom(viewport.zoom, pack))
                            .bearing(viewport.bearing)
                            .tilt(viewport.pitch)
                            .build(),
                    ),
                )
                hostView?.updateScaleBar(map.cameraPosition)
                return
            }
        }

        when {
            pack?.center != null -> centerOn(
                latitude = pack.center.lat,
                longitude = pack.center.lon,
                zoom = pack.center.zoom,
                bearing = null,
                tilt = null,
            )

            pack?.bounds != null -> centerOnBounds(pack.bounds)
            fallbackOverlayPack?.center != null -> centerOn(
                latitude = fallbackOverlayPack.center.lat,
                longitude = fallbackOverlayPack.center.lon,
                zoom = fallbackOverlayPack.center.zoom,
                bearing = null,
                tilt = null,
            )

            fallbackOverlayPack?.bounds != null -> centerOnBounds(fallbackOverlayPack.bounds)
            else -> centerOn(
                latitude = DEFAULT_FALLBACK_LATITUDE,
                longitude = DEFAULT_FALLBACK_LONGITUDE,
                zoom = DEFAULT_FALLBACK_ZOOM,
                bearing = null,
                tilt = null,
            )
        }
    }

    override suspend fun overviewRoute() {
        val map = mapLibreMap ?: return
        val routeBounds = routeBounds(activeRouteSnapshot.routePoints)
        if (routeBounds != null) {
            val padding = resolveViewportPadding()
            map.animateCamera(
                CameraUpdateFactory.newLatLngBounds(
                    routeBounds,
                    padding.left,
                    padding.top,
                    padding.right,
                    padding.bottom,
                ),
            )
            return
        }

        val boundsToCenter = activePack?.bounds ?: preferredSupportingOverlayPack(supportingOverlays)?.bounds
        if (boundsToCenter != null) {
            centerOnBounds(boundsToCenter)
        }
    }

    override suspend fun resetNorthUp() {
        val map = mapLibreMap ?: return
        val position = map.cameraPosition
        currentPitch = 0.0
        map.animateCamera(
            CameraUpdateFactory.newCameraPosition(
                CameraPosition.Builder(position)
                    .bearing(0.0)
                    .tilt(0.0)
                    .build(),
            ),
        )
    }

    override suspend fun togglePerspective() {
        val map = mapLibreMap ?: return
        val position = map.cameraPosition
        currentPitch = if (position.tilt < 20.0) 45.0 else 0.0
        map.animateCamera(
            CameraUpdateFactory.newCameraPosition(
                CameraPosition.Builder(position)
                    .tilt(currentPitch)
                    .build(),
            ),
        )
    }

    override fun persistViewport() {
        if (latestContext?.followUser == true) return
        val map = mapLibreMap ?: return
        val position = map.cameraPosition
        val target = position.target ?: return
        val viewportPack = effectiveViewportPack()
        onViewportPersisted(
            SavedMapViewport(
                centerLat = target.latitude,
                centerLon = target.longitude,
                zoom = position.zoom,
                bearing = position.bearing,
                pitch = position.tilt,
                packId = viewportPack?.packId,
            ),
        )
    }

    override fun diagnostics(): MapDiagnosticsUi {
        val map = mapLibreMap
        val position = map?.cameraPosition
        val viewportPack = effectiveViewportPack()
        return MapDiagnosticsUi(
            activePackId = viewportPack?.packId.orEmpty(),
            activePackVersion = viewportPack?.version.orEmpty(),
            styleResolved = viewportPack?.resolvedStyleJson?.isNotBlank() == true || !viewportPack?.stylePath.isNullOrBlank(),
            tileSourceType = viewportPack?.tileSourceType?.name ?: "NONE",
            mapLabelLocaleLabel = currentMapLabelLocale.label,
            rendererState = renderState.value::class.simpleName.orEmpty(),
            centerLabel = position?.target?.let { formatCoordinates(it.latitude, it.longitude) } ?: "Unknown",
            centerLatitude = position?.target?.latitude,
            centerLongitude = position?.target?.longitude,
            zoomLabel = position?.zoom?.let { String.format(java.util.Locale.US, "%.2f", it) } ?: "Unknown",
            zoomLevel = position?.zoom,
            bearingLabel = formatAngleLabel(position?.bearing),
            bearingDegrees = position?.bearing,
            pitchLabel = formatAngleLabel(position?.tilt),
            pitchDegrees = position?.tilt,
            lastTileError = lastTileError,
            boundsLabel = viewportPack?.bounds?.let { bounds ->
                "N ${bounds.north}, S ${bounds.south}, E ${bounds.east}, W ${bounds.west}"
            }.orEmpty(),
        )
    }

    private fun formatAngleLabel(value: Double?): String {
        return value?.let { angle ->
            String.format(java.util.Locale.US, "%.0f deg", angle)
        } ?: "Unknown"
    }

    override suspend fun captureSnapshot(): Bitmap? {
        val map = mapLibreMap ?: return null
        return suspendCancellableCoroutine { continuation ->
            map.snapshot { bitmap ->
                continuation.resume(bitmap)
            }
        }
    }

    fun markTileSourceFailure(message: String) {
        val normalizedMessage = message.trim()
            .ifBlank { "The renderer reported a tile or source loading failure." }
        if (lastTileError == normalizedMessage && renderStateFlow.value is MapRenderState.TileSourceFailed) {
            return
        }
        Log.w(TAG, "Map tile/source failure: $normalizedMessage")
        lastTileError = normalizedMessage
        renderStateFlow.value = MapRenderState.TileSourceFailed(normalizedMessage)
    }

    private fun recoverTileSourceFailureAfterIdle() {
        val currentState = renderStateFlow.value
        val recoveredState = recoverRenderStateAfterSuccessfulIdle(
            current = currentState,
            activePack = activePack,
            styleLoaded = currentStyle != null,
            fallbackWhenNoRenderablePack = if (supportingOverlays.isNotEmpty()) {
                MapRenderState.NoPack(noPackReason())
            } else {
                null
            },
        )
        if (recoveredState == currentState) {
            return
        }
        Log.i(TAG, "Map renderer recovered after tile/source failure while becoming idle.")
        lastTileError = ""
        renderStateFlow.value = recoveredState
    }

    override fun detach() {
        Log.i(TAG, "Detaching MapLibre renderer")
        pendingStyleLoad.cancel()
        persistViewport()
        clearOverlayAnnotations()
        OfflineArchiveTileProvider.clear()
        mapLibreMap?.removeOnMapClickListener(mapClickListener)
        mapLibreMap?.removeOnMapLongClickListener(mapLongClickListener)
        mapLibreMap?.removeOnCameraMoveListener(cameraMoveListener)
        mapView?.removeOnDidBecomeIdleListener(idleListener)
        mapView?.removeOnDidFailLoadingMapListener(mapLoadFailureListener)
        mapView?.removeOnGlyphsErrorListener(glyphsErrorListener)
        mapView?.removeOnSpriteErrorListener(spriteErrorListener)
        hostView?.updateMarkerCallout(
            mapLibreMap = null,
            selectedPlace = null,
            activeNavigationTarget = null,
        )
        currentStyle = null
        mapLibreMap = null
        mapView = null
        hostView = null
        activePack = null
        activeStreetLabelAnchors = emptyList()
        lastTileError = ""
        latestContext = null
        activeRouteSnapshot = RuntimeRouteSnapshot()
        lastAppliedOverlaySignature = null
        lastOverlayAnnotationSignature = null
        streetLabelsFlow.value = emptyList()
        renderStateFlow.value = MapRenderState.Uninitialized
        publishDiagnostics()
    }

    private suspend fun centerOnBounds(bounds: GeoBounds) {
        centerOn(
            latitude = bounds.centerLatitude(),
            longitude = bounds.centerLongitude(),
            zoom = DEFAULT_BOUNDARY_ZOOM,
            bearing = null,
            tilt = null,
        )
    }

    private fun configureMapUi(
        host: MapLibreHostView,
        map: MapLibreMap,
    ) {
        map.uiSettings.isCompassEnabled = false
        map.uiSettings.isLogoEnabled = false
        map.uiSettings.isAttributionEnabled = true
        map.uiSettings.isTiltGesturesEnabled = true
        map.uiSettings.isRotateGesturesEnabled = true
        map.uiSettings.isDoubleTapGesturesEnabled = true
        map.uiSettings.isQuickZoomGesturesEnabled = true
        map.uiSettings.setCompassFadeFacingNorth(true)
        map.uiSettings.setCompassGravity(Gravity.TOP or Gravity.END)
        val density = host.resources.displayMetrics.density
        val compassMargin = (18 * density).toInt()
        map.uiSettings.setCompassMargins(0, compassMargin, compassMargin, 0)
        val attributionMargin = (16 * density).toInt()
        val attributionBottomMargin = (96 * density).toInt()
        map.uiSettings.setAttributionMargins(
            attributionMargin,
            attributionMargin,
            attributionMargin,
            attributionBottomMargin,
        )
        map.addOnCameraMoveStartedListener { reason ->
            if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                onUserCameraGesture?.invoke()
            }
        }
        map.addOnMapClickListener(mapClickListener)
        map.addOnMapLongClickListener(mapLongClickListener)
        host.setScaleBarVisible(true)
    }

    private suspend fun loadStyle(
        map: MapLibreMap,
        builder: Style.Builder,
    ): Style = withTimeoutOrNull(STYLE_LOAD_TIMEOUT_MILLIS) {
        suspendCancellableCoroutine { continuation ->
            pendingStyleLoad.begin(continuation)
            continuation.invokeOnCancellation {
                pendingStyleLoad.clear(continuation)
            }
            map.setStyle(builder) { style ->
                if (!shouldAcceptMapCallback(continuation.isActive, destroyed, mapLibreMap === map)) return@setStyle
                if (!pendingStyleLoad.clear(continuation)) return@setStyle
                ensureOfflineLayers(style)
                continuation.resume(style)
            }
        }
    } ?: error("The map style timed out while loading.")

    private fun finalizeStyleLoad(style: Style) {
        ensureOfflineLayers(style)
        ensure3dBuildings(style)
        applyMapLabelLocalization(style)
        activateLocationComponent(style)
        replayLatestContext(style)
        latestContext?.let(::publishRuntimeSearchResults)
        updateViewportPadding()
        hostView?.updateScaleBar(mapLibreMap?.cameraPosition)
        refreshMarkerCallout()
        publishDiagnostics()
    }

    private fun replayLatestContext(style: Style) {
        val context = latestContext ?: return
        val overlaySignature = mergedOverlaySignature()
        val refreshActiveOverlay = overlaySignature != lastAppliedOverlaySignature
        Log.i(
            TAG,
            "Applying overlay context features=${mergedOverlayFeatures()?.features().orEmpty().size} overlayPath=${!mergedOverlayPath().isNullOrBlank()} overlayGeoJsonBytes=${mergedOverlayGeoJson()?.length ?: 0}",
        )
        try {
            updateOfflineSources(
                style = style,
                telemetry = context.telemetry,
                savedLocations = context.savedLocations,
                backtrackTrail = context.backtrackTrail,
                meshOverlay = context.meshOverlay,
                activeNavigationTarget = context.activeNavigationTarget,
                selectedPlace = context.selectedPlace,
                activeOverlay = mergedOverlayFeatures(),
                activeOverlayPath = mergedOverlayPath(),
                activeOverlayGeoJson = mergedOverlayGeoJson(),
                refreshActiveOverlay = refreshActiveOverlay,
                showGrid = context.showGrid,
                currentZoom = mapLibreMap?.cameraPosition?.zoom,
                manualCenter = context.manualCenter,
                navigationRoute = activeRouteSnapshot.routeLine,
                alternativeNavigationRoutes = activeRouteSnapshot.alternativeRouteLines,
                maneuverArrow = activeRouteSnapshot.maneuverArrow,
            )
            logOverlaySourceState(style)
            refreshOverlayAnnotations(forceRefresh = refreshActiveOverlay)
            if (refreshActiveOverlay) {
                lastAppliedOverlaySignature = overlaySignature
            }
        } catch (throwable: IllegalStateException) {
            if (throwable.message?.contains("newer style is loading/has loaded", ignoreCase = true) == true) {
                Log.w(TAG, "Skipping stale style context update while a newer style is loading.")
                return
            }
            throw throwable
        }
    }

    private fun publishRuntimeSearchResults(context: MapsRuntimeContext) {
        onSearchResults?.invoke(
            buildOverlaySearchResults(
                query = context.searchQuery,
                overlayFeatures = mergedOverlayFeatures(),
                telemetry = context.telemetry,
            ),
        )
    }

    private fun refreshMarkerCallout() {
        val context = latestContext
        hostView?.updateMarkerCallout(
            mapLibreMap = mapLibreMap,
            selectedPlace = context?.selectedPlace,
            activeNavigationTarget = context?.activeNavigationTarget,
        )
    }

    private fun publishDiagnostics() {
        onDiagnostics?.invoke(diagnostics())
    }

    private fun logOverlaySourceState(@Suppress("UNUSED_PARAMETER") style: Style) {
        val position = mapLibreMap?.cameraPosition
        val overlayFeatureCount = mergedOverlayFeatures()?.features()?.size ?: 0
        val overlayRuntimeCount = renderableOverlayRuntimes().size
        Log.i(
            TAG,
            "Overlay source state features=$overlayFeatureCount runtimes=$overlayRuntimeCount " +
                "packs=${renderableOverlayRuntimes().joinToString { it.packId }} " +
                "zoom=${position?.zoom} center=${position?.target}",
        )
    }

    private fun refreshOverlayAnnotations(forceRefresh: Boolean = false) {
        val map = mapLibreMap ?: return
        val runtimes = renderableOverlayRuntimes()
        if (runtimes.isEmpty()) {
            clearOverlayAnnotations()
            lastOverlayAnnotationSignature = null
            return
        }
        val overlayFeatures = mergedOverlayFeatures()
        val signature = overlayAnnotationSignature(
            runtimes = runtimes,
            overlayFeatures = overlayFeatures,
        )
        if (!forceRefresh && signature == lastOverlayAnnotationSignature) {
            return
        }
        clearOverlayAnnotations()
        overlayBoundaryPolylines = buildOverlayAnnotationPolylines(
            runtimes = runtimes,
            overlayFeatures = overlayFeatures,
        ).map { points ->
            map.addPolyline(
                PolylineOptions()
                    .addAll(points)
                    .color(Color.parseColor("#7EE0BE"))
                    .width(4f)
                    .alpha(0.92f),
            )
        }
        overlayAnchorMarker = resolveOverlayAnnotationAnchor(
            runtimes = runtimes,
            overlayFeatures = overlayFeatures,
        )?.let { anchor ->
            map.addMarker(
                MarkerOptions()
                    .position(anchor)
                    .title(resolveOverlayAnnotationTitle(runtimes))
                    .snippet("Offline overlay"),
            )
        }
        lastOverlayAnnotationSignature = signature
        map.triggerRepaint()
        Log.i(
            TAG,
            "Overlay annotation fallback polylines=${overlayBoundaryPolylines.size} marker=${overlayAnchorMarker != null} runtimes=${runtimes.joinToString { it.packId }}",
        )
    }

    private fun clearOverlayAnnotations() {
        val map = mapLibreMap
        overlayBoundaryPolylines.forEach { polyline ->
            runCatching { map?.removePolyline(polyline) }
        }
        overlayBoundaryPolylines = emptyList()
        overlayAnchorMarker?.let { marker ->
            runCatching { map?.removeMarker(marker) }
        }
        overlayAnchorMarker = null
        map?.triggerRepaint()
    }

    private fun updateViewportPadding() {
        val padding = resolveViewportPadding()
        mapLibreMap?.setPadding(padding.left, padding.top, padding.right, padding.bottom)
    }

    private fun resolveViewportPadding(): ViewportPadding {
        val density = mapView?.resources?.displayMetrics?.density ?: 1f
        val horizontal = (16 * density).toInt()
        val right = (72 * density).toInt()
        val top = (120 * density).toInt()
        val bottom = (84 * density).toInt()
        return ViewportPadding(
            left = horizontal,
            top = top,
            right = right,
            bottom = bottom,
        )
    }

    @SuppressLint("MissingPermission")
    private fun activateLocationComponent(style: Style) {
        val map = mapLibreMap ?: return
        val context = mapView?.context ?: return
        val locationComponent = map.locationComponent
        val hasPermission = hasLocationPermission(context)
        val enabledState = resolveLocationComponentEnabledState(
            hasLocationPermission = hasPermission,
            isLocationComponentActivated = locationComponent.isLocationComponentActivated,
        )
        if (enabledState == null) {
            return
        }
        if (enabledState && !locationComponent.isLocationComponentActivated) {
            val density = context.resources.displayMetrics.density
            val options = LocationComponentOptions.builder(context)
                .accuracyAlpha(0.18f)
                .accuracyColor(Color.parseColor("#3FCB93"))
                .foregroundTintColor(Color.parseColor("#7EE0BE"))
                .backgroundTintColor(Color.parseColor("#0A1720"))
                .bearingTintColor(Color.parseColor("#EAF8F2"))
                .pulseEnabled(true)
                .pulseColor(Color.parseColor("#61C79C"))
                .trackingGesturesManagement(true)
                .trackingInitialMoveThreshold(18f * density)
                .trackingMultiFingerMoveThreshold(72f * density)
                .build()
            locationComponent.activateLocationComponent(
                LocationComponentActivationOptions.builder(context, style)
                    .useDefaultLocationEngine(false)
                    .locationComponentOptions(options)
                    .build(),
            )
        }
        locationComponent.setLocationComponentEnabled(enabledState)
    }

    @SuppressLint("MissingPermission")
    private fun updateLocationComponent(context: MapsRuntimeContext) {
        val map = mapLibreMap ?: return
        val locationComponent = map.locationComponent
        val action = resolveLocationComponentAction(
            hasLocationPermission = hasLocationPermission(mapView?.context ?: return),
            isLocationComponentActivated = locationComponent.isLocationComponentActivated,
        )
        when (action) {
            LocationComponentAction.Noop -> return
            LocationComponentAction.Disable -> {
                locationComponent.setLocationComponentEnabled(false)
                return
            }
            LocationComponentAction.ActivateAndEnable -> activateLocationComponent(currentStyle ?: return)
            LocationComponentAction.Enable -> Unit
        }
        if (!locationComponent.isLocationComponentActivated) return
        val routeAwareTelemetry = activeRouteSnapshot.snappedLocation?.let { snappedPoint ->
            context.telemetry.copy(
                latitude = snappedPoint.latitude(),
                longitude = snappedPoint.longitude(),
                accuracyMeters = context.telemetry.accuracyMeters?.coerceAtMost(8f) ?: 8f,
            )
        } ?: context.telemetry
        val location = routeAwareTelemetry.toAndroidLocation()
        locationComponent.forceLocationUpdate(location)
        val hasBearing = location?.bearing?.let { it != 0f } == true
        locationComponent.setRenderMode(if (hasBearing) RenderMode.GPS else RenderMode.NORMAL)
        // Map follow, overview restore, and route framing are driven by the Compose-side
        // coordinator. Leaving native camera tracking enabled causes MapLibre to reopen
        // street-detail packs at its own coarse tracking zoom instead of the requested
        // offline viewport.
        locationComponent.setCameraMode(CameraMode.NONE)
    }

    private fun ensure3dBuildings(style: Style) {
        if (style.getLayer(BUILDING_EXTRUSION_LAYER_ID) != null) return
        val sourceId = BUILDING_SOURCE_IDS.firstOrNull { candidate ->
            style.getSourceAs<VectorSource>(candidate) != null
        } ?: return
        runCatching {
            style.addLayer(
                FillExtrusionLayer(BUILDING_EXTRUSION_LAYER_ID, sourceId)
                    .withSourceLayer("building")
                    .withFilter(
                        Expression.any(
                            Expression.eq(Expression.get("extrude"), Expression.literal("true")),
                            Expression.gt(Expression.get("height"), Expression.literal(0)),
                        ),
                    )
                    .withProperties(
                        fillExtrusionColor("#1B3541"),
                        fillExtrusionOpacity(0.34f),
                        fillExtrusionHeight(Expression.coalesce(Expression.get("height"), Expression.literal(0))),
                        fillExtrusionBase(Expression.coalesce(Expression.get("min_height"), Expression.literal(0))),
                    ),
            )
        }.onFailure {
            Log.i(TAG, "Skipping building extrusion layer: ${it.message}")
        }
    }

    private fun applyMapLabelLocalization(style: Style) {
        style.layers.filterIsInstance<SymbolLayer>().forEach { layer ->
            runCatching {
                applyLocalizedMapLabels(
                    symbolLayer = layer,
                    mapLabelLocale = currentMapLabelLocale,
                )
            }.onFailure { throwable ->
                Log.i(TAG, "Skipping label localization for ${layer.id}: ${throwable.message}")
            }
        }
    }

    private fun findTappedOverlaySelection(tappedPoint: LatLng): MapPlaceSelection? {
        val map = mapLibreMap?.takeIf { !destroyed && currentStyle != null } ?: return null
        val screenPoint = map.projection.toScreenLocation(tappedPoint)
        val overlayFeatures = runCatching {
            map.queryRenderedFeatures(screenPoint, *ACTIVE_PACK_RENDER_LAYER_IDS)
        }.getOrDefault(emptyList())
        return overlayFeatures.firstNotNullOfOrNull(Feature::toOverlayPlaceSelectionOrNull)
    }

    private fun findTappedPlaceSelection(
        tappedPoint: LatLng,
        context: MapsRuntimeContext,
    ): MapPlaceSelection {
        val tapThresholdMeters = mapLibreMap?.cameraPosition?.zoom?.let { zoom ->
            (160_000.0 / Math.pow(2.0, zoom)).coerceIn(20.0, 280.0)
        } ?: 80.0
        val candidates = buildList {
            addAll(context.savedLocations.map(SavedLocationSummary::toMapPlaceSelection))
            context.activeNavigationTarget?.let(::add)
            context.selectedPlace?.let(::add)
        }
        val nearest = candidates.minByOrNull { candidate ->
            haversineDistanceMeters(
                latitudeA = tappedPoint.latitude,
                longitudeA = tappedPoint.longitude,
                latitudeB = candidate.latitude,
                longitudeB = candidate.longitude,
            )
        }
        if (nearest != null) {
            val distance = haversineDistanceMeters(
                latitudeA = tappedPoint.latitude,
                longitudeA = tappedPoint.longitude,
                latitudeB = nearest.latitude,
                longitudeB = nearest.longitude,
            )
            if (distance <= tapThresholdMeters) {
                return nearest
            }
        }
        return MapPlaceSelection(
            title = "Dropped pin",
            subtitle = "Map tap",
            latitude = tappedPoint.latitude,
            longitude = tappedPoint.longitude,
            source = MapPlaceSource.DroppedPin,
            capturedAtEpochMillis = System.currentTimeMillis(),
        )
    }

    private fun expandWaypointCluster(tappedPoint: LatLng): Boolean {
        if (destroyed) return false
        val map = mapLibreMap ?: return false
        val style = currentStyle ?: return false
        val clusterSource = style.getSource(WAYPOINT_SOURCE_ID) as? GeoJsonSource ?: return false
        val screenPoint = map.projection.toScreenLocation(tappedPoint)
        val clusterFeature = runCatching {
            map.queryRenderedFeatures(screenPoint, WAYPOINT_CLUSTER_LAYER_ID)
        }.getOrDefault(emptyList()).firstOrNull() ?: return false
        val clusterPoint = (clusterFeature.geometry() as? Point)?.let { geometry ->
            LatLng(geometry.latitude(), geometry.longitude())
        } ?: tappedPoint
        val expansionZoom = runCatching {
            clusterSource.getClusterExpansionZoom(clusterFeature).toDouble()
        }.getOrElse {
            (map.cameraPosition.zoom + 2.0).coerceAtMost(map.maxZoomLevel)
        }
        map.animateCamera(
            CameraUpdateFactory.newLatLngZoom(clusterPoint, expansionZoom),
        )
        refreshMarkerCallout()
        return true
    }

    private fun clampZoom(
        zoom: Double,
        pack: MapPackRuntime?,
    ): Double {
        val min = pack?.minZoom ?: MIN_RENDER_ZOOM
        val max = pack?.maxZoom ?: MAX_RENDER_ZOOM
        return zoom.coerceIn(min, max)
    }

    private fun normalizeBearingDegrees(value: Double): Double {
        val normalized = value % 360.0
        return if (normalized < 0.0) normalized + 360.0 else normalized
    }

    private fun mergedOverlayFeatures() = mergeOverlayFeatureCollections(
        renderableOverlayRuntimes().map(MapPackRuntime::overlayFeatures),
    )

    private fun mergedOverlayGeoJson(): String? {
        if (mergedOverlayFeatures() != null) {
            return null
        }
        val overlayPayloads = renderableOverlayRuntimes()
            .mapNotNull(MapPackRuntime::overlayGeoJson)
            .distinct()
        return overlayPayloads.singleOrNull()
    }

    private fun mergedOverlayPath(): String? {
        return preferredOverlayFileSourcePath(
            runtimes = renderableOverlayRuntimes(),
            mergedFeatures = mergedOverlayFeatures(),
        )
    }

    private fun mergedOverlaySignature(): String = renderableOverlayRuntimes().joinToString(separator = "|") { runtime ->
        listOf(
            runtime.packId,
            runtime.overlayPath.orEmpty(),
            runtime.overlayGeoJson?.length?.toString().orEmpty(),
            runtime.overlayFeatures?.features()?.size?.toString().orEmpty(),
        ).joinToString(":")
    }

    private fun renderableOverlayRuntimes(): List<MapPackRuntime> = buildList {
        activePack?.takeIf { runtime -> runtime.hasRenderableOverlaySource() }?.let(::add)
        addAll(supportingOverlays.filter { runtime -> runtime.hasRenderableOverlaySource() })
    }

    private fun effectiveViewportPack(): MapPackRuntime? =
        activePack ?: preferredSupportingOverlayPack(supportingOverlays)

    private fun MapPackRuntime.hasRenderableOverlaySource(): Boolean =
        overlayFeatures != null || !overlayPath.isNullOrBlank() || !overlayGeoJson.isNullOrBlank()

    private fun noPackReason(): String = if (supportingOverlays.isNotEmpty()) {
        "No offline basemap is active. Supporting overlays are shown on the basic map."
    } else {
        "No offline map pack is active."
    }

    private fun updateProjectedStreetLabels() {
        val map = mapLibreMap ?: run {
            streetLabelsFlow.value = emptyList()
            return
        }
        val anchors = activeStreetLabelAnchors
        if (anchors.isEmpty()) {
            streetLabelsFlow.value = emptyList()
            return
        }
        val width = mapView?.width ?: 0
        val height = mapView?.height ?: 0
        if (width <= 0 || height <= 0) {
            streetLabelsFlow.value = emptyList()
            return
        }
        val zoom = map.cameraPosition.zoom
        val projected = mutableListOf<MapStreetLabelUi>()
        val occupied = mutableListOf<ScreenLabelBounds>()
        anchors.asSequence()
            .filter { anchor -> zoom >= anchor.minZoom }
            .sortedByDescending(StreetLabelAnchor::priority)
            .forEach { anchor ->
                val screenPoint = map.projection.toScreenLocation(LatLng(anchor.latitude, anchor.longitude))
                val label = buildProjectedStreetLabel(
                    anchor = anchor,
                    screenPoint = screenPoint,
                    width = width,
                    height = height,
                ) ?: return@forEach
                val bounds = estimateScreenLabelBounds(label)
                if (occupied.none { existing -> existing.overlaps(bounds) }) {
                    occupied += bounds
                    projected += label
                }
            }
        streetLabelsFlow.value = projected
    }

    private fun buildProjectedStreetLabel(
        anchor: StreetLabelAnchor,
        screenPoint: PointF,
        width: Int,
        height: Int,
    ): MapStreetLabelUi? {
        if (screenPoint.x !in LABEL_SCREEN_MARGIN_PX..(width - LABEL_SCREEN_MARGIN_PX).toFloat()) return null
        if (screenPoint.y !in LABEL_SCREEN_MARGIN_PX..(height - LABEL_SCREEN_MARGIN_PX).toFloat()) return null
        val labelWidth = anchor.text.length * LABEL_CHAR_WIDTH_PX + LABEL_PADDING_X_PX * 2
        val left = (screenPoint.x.roundToInt() - LABEL_ANCHOR_OFFSET_X_PX)
            .coerceIn(0, (width - labelWidth).coerceAtLeast(0))
        val top = (screenPoint.y.roundToInt() - LABEL_VERTICAL_OFFSET_PX)
            .coerceIn(0, (height - LABEL_HEIGHT_PX).coerceAtLeast(0))
        return MapStreetLabelUi(
            id = anchor.id,
            text = anchor.text,
            xPx = left.toFloat(),
            yPx = top.toFloat(),
            emphasis = anchor.emphasis,
        )
    }

    private fun estimateScreenLabelBounds(label: MapStreetLabelUi): ScreenLabelBounds {
        val widthPx = label.text.length * LABEL_CHAR_WIDTH_PX + LABEL_PADDING_X_PX * 2
        val heightPx = LABEL_HEIGHT_PX
        val left = label.xPx.roundToInt()
        val top = label.yPx.roundToInt()
        return ScreenLabelBounds(
            left = left,
            top = top,
            right = left + widthPx,
            bottom = top + heightPx,
        )
    }

    private fun extractStreetLabelAnchors(pack: MapPackRuntime?): List<StreetLabelAnchor> {
        val styleJson = pack?.resolvedStyleJson?.takeIf(String::isNotBlank) ?: return emptyList()
        val root = runCatching { JSONObject(styleJson) }.getOrNull() ?: return emptyList()
        val sources = root.optJSONObject("sources") ?: return emptyList()
        val anchors = mutableListOf<StreetLabelAnchor>()
        val sourceNames = sources.keys()
        while (sourceNames.hasNext()) {
            val source = sources.optJSONObject(sourceNames.next()) ?: continue
            if (!source.optString("type").equals("geojson", ignoreCase = true)) continue
            val featureCollection = when (val data = source.opt("data")) {
                is JSONObject -> runCatching { FeatureCollection.fromJson(data.toString()) }.getOrNull()
                is String -> null
                else -> null
            } ?: continue
            featureCollection.features().orEmpty().forEach { feature ->
                buildStreetLabelAnchor(feature)?.let(anchors::add)
            }
        }
        return anchors
            .distinctBy { anchor -> anchor.id }
            .sortedByDescending(StreetLabelAnchor::priority)
            .take(MAX_PROJECTED_STREET_LABELS)
    }

    private fun buildStreetLabelAnchor(feature: Feature): StreetLabelAnchor? {
        val text = feature.getStringProperty("name").orEmpty().trim()
        if (text.isBlank()) return null
        val classification = feature.getStringProperty("class").orEmpty().lowercase()
        val emphasis = when (classification) {
            "highway" -> MapStreetLabelEmphasis.Highway
            "arterial" -> MapStreetLabelEmphasis.Arterial
            "street" -> MapStreetLabelEmphasis.Street
            "poi" -> MapStreetLabelEmphasis.Poi
            else -> return null
        }
        val anchorPoint = representativePoint(feature.geometry()) ?: return null
        return StreetLabelAnchor(
            id = "$classification:$text:${anchorPoint.latitude()}:${anchorPoint.longitude()}",
            text = text,
            latitude = anchorPoint.latitude(),
            longitude = anchorPoint.longitude(),
            emphasis = emphasis,
            minZoom = emphasis.minimumZoom(),
            priority = emphasis.priority(),
        )
    }

    private fun representativePoint(geometry: Geometry?): Point? = when (geometry) {
        is Point -> geometry
        is MultiPoint -> geometry.coordinates().firstOrNull()
        is LineString -> geometry.coordinates().middleCoordinate()
        is MultiLineString -> geometry.coordinates().firstOrNull()?.middleCoordinate()
        is Polygon -> geometry.coordinates().firstOrNull()?.middleCoordinate()
        is MultiPolygon -> geometry.coordinates().firstOrNull()?.firstOrNull()?.middleCoordinate()
        else -> null
    }

    private fun List<Point>.middleCoordinate(): Point? =
        if (isEmpty()) null else get(size / 2)

    private fun MapStreetLabelEmphasis.minimumZoom(): Double = when (this) {
        MapStreetLabelEmphasis.Highway -> 8.8
        MapStreetLabelEmphasis.Arterial -> 9.6
        MapStreetLabelEmphasis.Street -> 10.4
        MapStreetLabelEmphasis.Poi -> 10.0
    }

    private fun MapStreetLabelEmphasis.priority(): Int = when (this) {
        MapStreetLabelEmphasis.Highway -> 4
        MapStreetLabelEmphasis.Arterial -> 3
        MapStreetLabelEmphasis.Street -> 2
        MapStreetLabelEmphasis.Poi -> 1
    }

    private fun GpsTelemetry.toAndroidLocation(): Location? {
        val latitude = latitude ?: return null
        val longitude = longitude ?: return null
        return Location("insight-terra-maplibre").apply {
            this.latitude = latitude
            this.longitude = longitude
            accuracyMeters?.let { accuracy = it }
            speedMetersPerSecond?.let { speed = it }
            bearingDegrees?.let { bearing = it }
            altitudeMeters?.let { altitude = it }
            time = lastFixEpochMillis ?: System.currentTimeMillis()
        }
    }

    private object FileUriAdapter {
        fun toFileUri(path: String): String = java.io.File(path).toURI().toString()
    }

    private data class ViewportPadding(
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int,
    )

    private data class StreetLabelAnchor(
        val id: String,
        val text: String,
        val latitude: Double,
        val longitude: Double,
        val emphasis: MapStreetLabelEmphasis,
        val minZoom: Double,
        val priority: Int,
    )

    private data class ScreenLabelBounds(
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int,
    ) {
        fun overlaps(other: ScreenLabelBounds): Boolean =
            left < other.right && right > other.left && top < other.bottom && bottom > other.top
    }

    private companion object {
        const val TAG = "MapRenderCoordinator"
        const val DEFAULT_OPERATIONAL_ZOOM = 13.5
        const val DEFAULT_BOUNDARY_ZOOM = 5.0
        const val DEFAULT_FALLBACK_LATITUDE = 56.1304
        const val DEFAULT_FALLBACK_LONGITUDE = -106.3468
        const val DEFAULT_FALLBACK_ZOOM = 3.6
        const val MIN_RENDER_ZOOM = 2.0
        const val MAX_RENDER_ZOOM = 18.0
        const val MAX_CAMERA_TILT_DEGREES = 60.0
        const val DEFAULT_STREET_DETAIL_PACK_ID = "default-map-street-detail-toronto"
        const val MIN_STREET_DETAIL_OVERVIEW_ZOOM = 9.0
        const val BUILDING_EXTRUSION_LAYER_ID = "insight-3d-buildings-layer"
        const val WAYPOINT_SOURCE_ID = "insight-waypoint-source"
        const val WAYPOINT_CLUSTER_LAYER_ID = "insight-waypoint-cluster-layer"
        const val MAX_PROJECTED_STREET_LABELS = 14
        const val LABEL_SCREEN_MARGIN_PX = 48f
        const val LABEL_CHAR_WIDTH_PX = 9
        const val LABEL_PADDING_X_PX = 14
        const val LABEL_ANCHOR_OFFSET_X_PX = 12
        const val LABEL_VERTICAL_OFFSET_PX = 18
        const val LABEL_HEIGHT_PX = 32
        const val STYLE_LOAD_TIMEOUT_MILLIS = 15_000L
        val BUILDING_SOURCE_IDS = listOf("composite", "openmaptiles", "tiles", "basemap")
    }
}

private const val MAX_OVERLAY_ANNOTATION_POLYLINES = 12
private const val MAX_OVERLAY_ANNOTATION_POINTS = 240

internal fun shouldAcceptMapCallback(
    continuationActive: Boolean,
    destroyed: Boolean,
    isCurrentMap: Boolean,
): Boolean = continuationActive && !destroyed && isCurrentMap

internal class PendingMapRequest<T> {
    private var pending: CancellableContinuation<T>? = null

    fun begin(continuation: CancellableContinuation<T>) {
        pending?.cancel(CancellationException("A newer map request superseded this request."))
        pending = continuation
    }

    fun current(): CancellableContinuation<T>? = pending

    fun clear(continuation: CancellableContinuation<T>): Boolean {
        if (pending !== continuation) return false
        pending = null
        return true
    }

    fun cancel() {
        pending?.cancel(CancellationException("Map renderer request was cancelled."))
        pending = null
    }
}

private fun overlayAnnotationSignature(
    runtimes: List<MapPackRuntime>,
    overlayFeatures: FeatureCollection?,
): String = buildString {
    append(
        runtimes.joinToString(separator = "|") { runtime ->
            listOf(
                runtime.packId,
                runtime.bounds?.north?.toString().orEmpty(),
                runtime.bounds?.south?.toString().orEmpty(),
                runtime.bounds?.east?.toString().orEmpty(),
                runtime.bounds?.west?.toString().orEmpty(),
                runtime.center?.lat?.toString().orEmpty(),
                runtime.center?.lon?.toString().orEmpty(),
            ).joinToString(":")
        },
    )
    append("#")
    append(overlayFeatures?.features()?.size ?: 0)
}

private fun buildOverlayAnnotationPolylines(
    runtimes: List<MapPackRuntime>,
    overlayFeatures: FeatureCollection?,
): List<List<LatLng>> {
    val featurePolylines = overlayFeatures?.features().orEmpty()
        .flatMap { feature -> overlayAnnotationPolylines(feature.geometry()) }
        .mapNotNull { points ->
            points
                .distinct()
                .take(MAX_OVERLAY_ANNOTATION_POINTS)
                .takeIf { it.size >= 2 }
        }
        .take(MAX_OVERLAY_ANNOTATION_POLYLINES)
    if (featurePolylines.isNotEmpty()) {
        return featurePolylines
    }
    return runtimes.mapNotNull { runtime -> runtime.bounds?.toOverlayBoundaryPolyline() }
}

private fun overlayAnnotationPolylines(geometry: Geometry?): List<List<LatLng>> = when (geometry) {
    is LineString -> listOf(geometry.coordinates().map(Point::toLatLng))
    is MultiLineString -> geometry.lineStrings().map { line -> line.coordinates().map(Point::toLatLng) }
    is Polygon -> listOfNotNull(geometry.coordinates().firstOrNull()?.map(Point::toLatLng))
    is MultiPolygon -> geometry.coordinates().mapNotNull { polygon -> polygon.firstOrNull()?.map(Point::toLatLng) }
    else -> emptyList()
}

private fun resolveOverlayAnnotationAnchor(
    runtimes: List<MapPackRuntime>,
    overlayFeatures: FeatureCollection?,
): LatLng? {
    overlayFeatures?.features().orEmpty().forEach { feature ->
        when (val geometry = feature.geometry()) {
            is Point -> return geometry.toLatLng()
            is MultiPoint -> return geometry.coordinates().firstOrNull()?.toLatLng()
        }
    }
    val prioritizedRuntime = preferredSupportingOverlayPack(runtimes) ?: runtimes.firstOrNull()
    prioritizedRuntime?.center?.let { center ->
        return LatLng(center.lat, center.lon)
    }
    return prioritizedRuntime?.bounds?.let { bounds ->
        LatLng(bounds.centerLatitude(), bounds.centerLongitude())
    }
}

private fun resolveOverlayAnnotationTitle(runtimes: List<MapPackRuntime>): String =
    preferredSupportingOverlayPack(runtimes)?.displayName
        ?: runtimes.firstOrNull()?.displayName
        ?: "Offline overlay"

private fun GeoBounds.toOverlayBoundaryPolyline(): List<LatLng> = listOf(
    LatLng(south, west),
    LatLng(south, east),
    LatLng(north, east),
    LatLng(north, west),
    LatLng(south, west),
)

private fun Point.toLatLng(): LatLng = LatLng(latitude(), longitude())

internal fun preferredSupportingOverlayPack(
    supportingOverlays: List<MapPackRuntime>,
): MapPackRuntime? = supportingOverlays.firstOrNull { runtime ->
    runtime.center != null || runtime.bounds != null
} ?: supportingOverlays.firstOrNull()

internal fun resolveLocationComponentEnabledState(
    hasLocationPermission: Boolean,
    isLocationComponentActivated: Boolean,
): Boolean? = when (resolveLocationComponentAction(hasLocationPermission, isLocationComponentActivated)) {
    LocationComponentAction.Noop -> null
    LocationComponentAction.Disable -> false
    LocationComponentAction.ActivateAndEnable,
    LocationComponentAction.Enable,
    -> true
}

internal enum class LocationComponentAction { Noop, Disable, ActivateAndEnable, Enable }

internal fun resolveLocationComponentAction(
    hasLocationPermission: Boolean,
    isLocationComponentActivated: Boolean,
): LocationComponentAction = when {
    !hasLocationPermission && !isLocationComponentActivated -> LocationComponentAction.Noop
    !hasLocationPermission -> LocationComponentAction.Disable
    !isLocationComponentActivated -> LocationComponentAction.ActivateAndEnable
    else -> LocationComponentAction.Enable
}

internal fun recoverRenderStateAfterSuccessfulIdle(
    current: MapRenderState,
    activePack: MapPackRuntime?,
    styleLoaded: Boolean,
    fallbackWhenNoRenderablePack: MapRenderState?,
): MapRenderState {
    if (current !is MapRenderState.TileSourceFailed) return current
    if (!styleLoaded) return current
    val pack = activePack?.takeIf { runtime -> runtime.isRenderable }
    if (pack != null) {
        return MapRenderState.Ready(pack)
    }
    return fallbackWhenNoRenderablePack ?: current
}

internal fun preferredOverlayFileSourcePath(
    runtimes: List<MapPackRuntime>,
    mergedFeatures: org.maplibre.geojson.FeatureCollection? = mergeOverlayFeatureCollections(
        runtimes.map(MapPackRuntime::overlayFeatures),
    ),
): String? {
    if (mergedFeatures != null) {
        return null
    }
    return runtimes
        .mapNotNull(MapPackRuntime::overlayPath)
        .distinct()
        .singleOrNull()
}
