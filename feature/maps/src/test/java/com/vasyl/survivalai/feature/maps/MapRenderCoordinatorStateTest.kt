package com.vasyl.survivalai.feature.maps

import com.vasyl.survivalai.core.common.model.MapTileSourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapRenderCoordinatorStateTest {

    @Test
    fun `successful idle recovery clears tile failure when style is loaded and pack is renderable`() {
        val pack = runtimePack(id = "runtime-pack", renderable = true)

        val recovered = recoverRenderStateAfterSuccessfulIdle(
            current = MapRenderState.TileSourceFailed("Sprite atlas unavailable"),
            activePack = pack,
            styleLoaded = true,
            fallbackWhenNoRenderablePack = null,
        )

        assertEquals(MapRenderState.Ready(pack), recovered)
    }

    @Test
    fun `idle recovery keeps tile failure when style is not loaded`() {
        val pack = runtimePack(id = "runtime-pack", renderable = true)
        val state = MapRenderState.TileSourceFailed("Sprite atlas unavailable")

        val recovered = recoverRenderStateAfterSuccessfulIdle(
            current = state,
            activePack = pack,
            styleLoaded = false,
            fallbackWhenNoRenderablePack = null,
        )

        assertTrue(recovered is MapRenderState.TileSourceFailed)
        assertEquals(state, recovered)
    }

    @Test
    fun `idle recovery keeps tile failure when active pack is not renderable`() {
        val state = MapRenderState.TileSourceFailed("Sprite atlas unavailable")

        val recovered = recoverRenderStateAfterSuccessfulIdle(
            current = state,
            activePack = runtimePack(id = "runtime-pack", renderable = false),
            styleLoaded = true,
            fallbackWhenNoRenderablePack = null,
        )

        assertTrue(recovered is MapRenderState.TileSourceFailed)
        assertEquals(state, recovered)
    }

    @Test
    fun `overlay only mode recovers tile failure to no pack state when style is loaded`() {
        val fallback = MapRenderState.NoPack(
            "No offline basemap is active. Supporting overlays are mounted on the tactical grid.",
        )

        val recovered = recoverRenderStateAfterSuccessfulIdle(
            current = MapRenderState.TileSourceFailed("Sprite atlas unavailable"),
            activePack = null,
            styleLoaded = true,
            fallbackWhenNoRenderablePack = fallback,
        )

        assertEquals(fallback, recovered)
    }

    private fun runtimePack(id: String, renderable: Boolean): MapPackRuntime = MapPackRuntime(
        packId = id,
        displayName = id,
        version = "1",
        storagePath = "/tmp/$id",
        stylePath = "/tmp/$id/style.json",
        tileSourceType = MapTileSourceType.STYLE_BUNDLE,
        bounds = null,
        center = null,
        minZoom = null,
        maxZoom = null,
        isInstalled = true,
        isActive = true,
        isRenderable = renderable,
        validationErrors = emptyList(),
    )
}
