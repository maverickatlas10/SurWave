package com.example

import com.example.data.local.AppPrefsState
import com.example.ui.ViewModeOverrides
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryViewModeTest {

    @Test
    fun defaults_albumsIsGrid_artistsAndSongsAreList() {
        val defaults = AppPrefsState()
        assertFalse("Songs should default to list", defaults.useGridView)
        assertTrue("Albums should default to grid", defaults.albumsUseGridView)
        assertFalse("Artists should default to list", defaults.artistsUseGridView)
    }

    @Test
    fun viewModeOverrides_toggleIndependentlyWithoutAffectingOtherTabs() {
        val base = AppPrefsState(
            useGridView = false,
            albumsUseGridView = true,
            artistsUseGridView = false
        )

        val albumsSwitched = ViewModeOverrides(albumsUseGrid = false).applyTo(base)
        assertFalse(albumsSwitched.albumsUseGridView)
        assertFalse(albumsSwitched.useGridView)
        assertFalse(albumsSwitched.artistsUseGridView)

        val artistsSwitched = ViewModeOverrides(artistsUseGrid = true).applyTo(albumsSwitched)
        assertTrue(artistsSwitched.artistsUseGridView)
        assertFalse(artistsSwitched.albumsUseGridView) // unchanged from albumsSwitched base
        assertFalse(artistsSwitched.useGridView)
    }

    @Test
    fun viewModeOverrides_preventStaleDataStoreEmissionFromSnappingBack() {
        val staleEmission = AppPrefsState(
            useGridView = false,
            albumsUseGridView = false,
            artistsUseGridView = false
        )
        val overrides = ViewModeOverrides(albumsUseGrid = true, artistsUseGrid = true)
        val effective = overrides.applyTo(staleEmission)

        assertTrue("Stale false emission must not snap Albums back", effective.albumsUseGridView)
        assertTrue("Stale false emission must not snap Artists back", effective.artistsUseGridView)
        assertEquals(false, effective.useGridView)
    }
}
