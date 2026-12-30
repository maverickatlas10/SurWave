package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AppLanguage
import com.example.data.model.ThemeMode
import com.example.ui.i18n.BanglaStrings
import com.example.ui.i18n.EnglishStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.SurWaveTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StartupLaunchRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun appAndRepositoryAndPrefs_initializeCleanly() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<SurWaveApp>()
        val repo = app.repository
        val prefs = repo.preferences.prefsFlow.first()
        assertNotNull(prefs)
        val tracks = repo.allTracks.first()
        assertTrue("Expected zero bundled demo audio tracks", tracks.isEmpty())
        val videos = repo.allVideos.first()
        assertTrue("Expected demo videos", videos.isNotEmpty())
        val favs = repo.favoriteIds.first()
        assertNotNull(favs)
        val hidden = repo.hiddenTrackIds.first()
        assertNotNull(hidden)
        val playlists = repo.playlists.first()
        assertNotNull(playlists)
        val imageLoader = app.newImageLoader()
        assertNotNull(imageLoader)
    }

    @Test
    fun appStrings_initializeBothLanguagesCleanly() {
        val en = stringsFor(AppLanguage.ENGLISH)
        val bn = stringsFor(AppLanguage.BANGLA)
        assertTrue(en === EnglishStrings)
        assertTrue(bn === BanglaStrings)
        assertNotNull(en.appName)
        assertNotNull(bn.appName)
        assertTrue(en.rescanDone(3).contains("3"))
        assertTrue(bn.videoScanDone(2).contains("2"))
    }

    @Test
    fun homeScreen_rendersCleanlyInBothLanguages() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<SurWaveApp>()
        val tracks = app.repository.allTracks.first()
        composeRule.setContent {
            SurWaveTheme(language = AppLanguage.ENGLISH, themeMode = ThemeMode.DARK, accentId = "crimson") {
                HomeScreen(
                    tracks = tracks,
                    recentlyPlayed = emptyList(),
                    mostPlayed = emptyList(),
                    playCountMap = emptyMap(),
                    userName = "",
                    hasAudioPermission = false,
                    permissionBannerDismissed = false,
                    bottomContentPadding = 108.dp,
                    onSaveUserName = {},
                    onPlayTrack = { _, _ -> },
                    onShufflePlay = {},
                    onOpenHistory = {},
                    onOpenLastAdded = {},
                    onOpenMostPlayed = {},
                    onOpenAllArtists = {},
                    onOpenAllAlbums = {},
                    onOpenArtist = {},
                    onOpenAlbum = {},
                    onRequestAudioScan = {},
                    onDismissScanBanner = {}
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun homeScreen_rendersCleanlyInBangla() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<SurWaveApp>()
        val tracks = app.repository.allTracks.first()
        composeRule.setContent {
            SurWaveTheme(language = AppLanguage.BANGLA, themeMode = ThemeMode.LIGHT, accentId = "blue") {
                HomeScreen(
                    tracks = tracks,
                    recentlyPlayed = emptyList(),
                    mostPlayed = emptyList(),
                    playCountMap = emptyMap(),
                    userName = "Test",
                    hasAudioPermission = true,
                    permissionBannerDismissed = true,
                    bottomContentPadding = 108.dp,
                    onSaveUserName = {},
                    onPlayTrack = { _, _ -> },
                    onShufflePlay = {},
                    onOpenHistory = {},
                    onOpenLastAdded = {},
                    onOpenMostPlayed = {},
                    onOpenAllArtists = {},
                    onOpenAllAlbums = {},
                    onOpenArtist = {},
                    onOpenAlbum = {},
                    onRequestAudioScan = {},
                    onDismissScanBanner = {}
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun ambientAuraBackground_handlesZeroSizeWithoutCrash() {
        composeRule.setContent {
            SurWaveTheme(language = AppLanguage.ENGLISH, themeMode = ThemeMode.DARK, accentId = "crimson") {
                Box(modifier = Modifier.size(0.dp)) {
                    com.example.ui.components.AmbientAuraBackground(
                        primaryColor = androidx.compose.ui.graphics.Color.Red,
                        secondaryColor = androidx.compose.ui.graphics.Color.Blue,
                        intensity = 0.65f,
                        modifier = Modifier
                    ) {}
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun service_onCreate_and_destroy_runCleanly() {
        val controller = org.robolectric.Robolectric.buildService(com.example.playback.SurWavePlaybackService::class.java)
        val service = controller.create().get()
        assertNotNull(service)
        controller.destroy()
    }

    @Test
    fun miniPlayerBar_and_ambientAura_renderCleanly() = runBlocking {
        val first = com.example.data.model.Track(
            id = "fixture_track_1",
            title = "Midnight Test",
            artist = "Test Artist",
            album = "Test Album",
            folderName = "Music",
            folderPath = "/music",
            durationMs = 180_000L,
            uri = "file:///music/midnight_test.mp3"
        )
        val tracks = listOf(first)
        val posFlow = kotlinx.coroutines.flow.MutableStateFlow(15_000L)
        composeRule.setContent {
            SurWaveTheme(language = AppLanguage.ENGLISH, themeMode = ThemeMode.DARK, accentId = "crimson") {
                com.example.ui.components.AmbientAuraBackground(
                    primaryColor = androidx.compose.ui.graphics.Color(first.primaryGlowHex),
                    secondaryColor = androidx.compose.ui.graphics.Color(first.secondaryGlowHex),
                    intensity = 0.65f
                ) {
                    com.example.ui.components.MiniPlayerBar(
                        track = first,
                        queue = tracks,
                        isPlaying = false,
                        positionMsFlow = posFlow,
                        durationMs = first.durationMs,
                        onOpenNowPlaying = {},
                        onTogglePlayPause = {},
                        onNext = {},
                        onStopClose = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun crashReporter_readsAndClearsCleanly() {
        val app = ApplicationProvider.getApplicationContext<SurWaveApp>()
        com.example.util.CrashReporter.clearLastCrash(app)
        assertTrue(com.example.util.CrashReporter.readLastCrash(app) == null)
        val file = java.io.File(app.filesDir, "last_crash.txt")
        file.writeText("Sample crash")
        assertTrue(com.example.util.CrashReporter.readLastCrash(app)?.contains("Sample crash") == true)
        com.example.util.CrashReporter.clearLastCrash(app)
        assertTrue(com.example.util.CrashReporter.readLastCrash(app) == null)
    }

    @Test
    fun lrcParser_parsesAllSupportedFormatsCleanly() {
        val lrc = "[offset:+100]\n[00:01.50][00:05.00]<00:01.50>Hello world"
        val lrcLines = com.example.data.util.LrcParser.parse(lrc)
        assertTrue(lrcLines.size == 2)
        assertTrue(lrcLines[0].text == "Hello world")

        val srt = "1\n00:00:02,500 --> 00:00:04,000\n<i>Line</i> {\\an8}one"
        val srtLines = com.example.data.util.LrcParser.parse(srt)
        assertTrue(srtLines.size == 1)
        assertTrue(srtLines[0].text == "Line one")

        val ass = "Dialogue: 0,0:00:03.20,0:00:05.00,Default,,0,0,0,,{\\i1}Ass line{\\i0}"
        val assLines = com.example.data.util.LrcParser.parse(ass)
        assertTrue(assLines.size == 1)
        assertTrue(assLines[0].text == "Ass line")

        val ttml = "<p begin=\"00:00:04.000\">Hello<br/>TTML</p>"
        val ttmlLines = com.example.data.util.LrcParser.parse(ttml)
        assertTrue(ttmlLines.size == 1)
        assertTrue(ttmlLines[0].text == "Hello TTML")
    }

    @Test
    fun userPreferences_bootSnapshot_roundTripsSynchronously() {
        val app = ApplicationProvider.getApplicationContext<SurWaveApp>()
        val prefs = app.repository.preferences
        val sampleEqBands = listOf(400, 300, 100, -100, -200, 0, 200, 400, 600, 800)
        val sample = com.example.data.local.AppPrefsState(
            language = AppLanguage.BANGLA,
            themeMode = ThemeMode.LIGHT,
            accentId = "emerald",
            libraryDensity = com.example.data.model.LibraryDensity.BIG,
            useGridView = true,
            glowIntensity = 0.42f,
            eqEnabled = true,
            eqPresetId = "custom",
            eqBands = sampleEqBands,
            bassBoost = 650,
            virtualizer = 480
        )
        prefs.syncBootSnapshot(sample)
        val loaded = prefs.readBootSnapshot()
        assertTrue(loaded.language == AppLanguage.BANGLA)
        assertTrue(loaded.themeMode == ThemeMode.LIGHT)
        assertTrue(loaded.accentId == "emerald")
        assertTrue(loaded.libraryDensity == com.example.data.model.LibraryDensity.BIG)
        assertTrue(loaded.useGridView)
        assertTrue(kotlin.math.abs(loaded.glowIntensity - 0.42f) < 0.01f)
        assertTrue(loaded.eqEnabled)
        assertTrue(loaded.eqPresetId == "custom")
        assertTrue(loaded.eqBands == sampleEqBands)
        assertTrue(loaded.bassBoost == 650)
        assertTrue(loaded.virtualizer == 480)
    }

    @Test
    fun themeContrast_meetsWcagAcrossAllAccentPresets() {
        val darkGlass = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.06f)
        val lightGlass = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.86f)
        com.example.data.model.AccentPresets.ALL.forEach { preset ->
            val accent = androidx.compose.ui.graphics.Color(preset.colorHex)
            val secondary = androidx.compose.ui.graphics.Color(preset.secondaryHex)
            val onAccent = com.example.ui.theme.contrastContentColor(accent)
            val onSecondary = com.example.ui.theme.contrastContentColor(secondary)
            assertTrue("onAccent contrast low for ${preset.id}", com.example.ui.theme.wcagContrastRatio(onAccent, accent) >= 4.5f)
            assertTrue("onSecondary contrast low for ${preset.id}", com.example.ui.theme.wcagContrastRatio(onSecondary, secondary) >= 4.5f)

            listOf(true, false).forEach { isDark ->
                val bg = androidx.compose.ui.graphics.Color(if (isDark) preset.darkBgHex else preset.lightBgHex)
                val surface = androidx.compose.ui.graphics.Color(if (isDark) preset.darkSurfaceHex else preset.lightSurfaceHex)
                val glass = if (isDark) darkGlass else lightGlass
                val orb = accent.copy(alpha = if (isDark) 0.24f else 0.16f)
                val orbOverBg = androidx.compose.ui.graphics.Color(
                    red = orb.red * orb.alpha + bg.red * (1f - orb.alpha),
                    green = orb.green * orb.alpha + bg.green * (1f - orb.alpha),
                    blue = orb.blue * orb.alpha + bg.blue * (1f - orb.alpha),
                    alpha = 1f
                )
                val glassOverBg = androidx.compose.ui.graphics.Color(
                    red = glass.red * glass.alpha + bg.red * (1f - glass.alpha),
                    green = glass.green * glass.alpha + bg.green * (1f - glass.alpha),
                    blue = glass.blue * glass.alpha + bg.blue * (1f - glass.alpha),
                    alpha = 1f
                )
                val glassOverOrb = androidx.compose.ui.graphics.Color(
                    red = glass.red * glass.alpha + orbOverBg.red * (1f - glass.alpha),
                    green = glass.green * glass.alpha + orbOverBg.green * (1f - glass.alpha),
                    blue = glass.blue * glass.alpha + orbOverBg.blue * (1f - glass.alpha),
                    alpha = 1f
                )
                val surfaces = listOf(bg, surface, orbOverBg, glassOverBg, glassOverOrb)
                val base = if (isDark) com.example.ui.theme.DarkSurWaveColors else com.example.ui.theme.LightSurWaveColors
                val primary = com.example.ui.theme.ensureReadableText(base.textPrimary, surfaces, 7.0f, isDark)
                val secondaryText = com.example.ui.theme.ensureReadableText(base.textSecondary, surfaces, 5.0f, isDark)
                val muted = com.example.ui.theme.ensureReadableText(base.textMuted, surfaces, 4.5f, isDark)
                val accentText = com.example.ui.theme.ensureReadableAccent(accent, surfaces, isDark, 4.6f)

                surfaces.forEachIndexed { idx, s ->
                    val pr = com.example.ui.theme.wcagContrastRatio(primary, s)
                    val sr = com.example.ui.theme.wcagContrastRatio(secondaryText, s)
                    val mr = com.example.ui.theme.wcagContrastRatio(muted, s)
                    val ar = com.example.ui.theme.wcagContrastRatio(accentText, s)
                    assertTrue("primary low ($pr) for ${preset.id} dark=$isDark idx=$idx", pr >= 7.0f)
                    assertTrue("secondary low ($sr) for ${preset.id} dark=$isDark idx=$idx", sr >= 5.0f)
                    assertTrue("muted low ($mr) for ${preset.id} dark=$isDark idx=$idx", mr >= 4.5f)
                    assertTrue("accentText low ($ar) for ${preset.id} dark=$isDark idx=$idx", ar >= 4.6f)
                }
            }
        }
    }

    @Test
    fun eqPresets_allHaveTenBoundedBands() {
        assertTrue(com.example.data.model.EqPresets.ALL.isNotEmpty())
        com.example.data.model.EqPresets.ALL.forEach { preset ->
            assertTrue("Preset ${preset.id} band count=${preset.bandLevelsMb.size}", preset.bandLevelsMb.size == 10)
            preset.bandLevelsMb.forEach { mb ->
                assertTrue("Preset ${preset.id} band out of range: $mb", mb in -1200..1200)
            }
            assertTrue(preset.bassBoost in 0..1000)
            assertTrue(preset.virtualizer in 0..1000)
        }
    }

    @Test
    fun repository_hideAndUnhideVideo_preservesAudioTracks() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<SurWaveApp>()
        val repo = app.repository
        val initialTracks = repo.allTracks.first()
        val initialVideos = repo.allVideos.first()
        assertTrue(initialVideos.isNotEmpty())
        val targetVideo = initialVideos.first()

        repo.hideVideo(targetVideo.id)
        val afterHideVideos = repo.allVideos.first()
        val afterHideHiddenVideos = repo.hiddenVideos.first()
        val afterHideTracks = repo.allTracks.first()
        assertTrue(afterHideVideos.none { it.id == targetVideo.id })
        assertTrue(afterHideHiddenVideos.any { it.id == targetVideo.id })
        assertTrue(afterHideTracks.size == initialTracks.size)

        repo.unhideVideo(targetVideo.id)
        val afterUnhideVideos = repo.allVideos.first()
        assertTrue(afterUnhideVideos.any { it.id == targetVideo.id })
    }
}

