package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.AccentPresets
import com.example.data.model.BuiltInWallpaper
import com.example.data.model.BuiltInWallpapers
import com.example.data.model.CustomBgStyle
import com.example.data.model.LibraryDensity
import com.example.data.model.ThemeMode
import com.example.data.model.Track
import com.example.data.model.WallpaperCategory
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.contrastContentColor
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Theme Customizer redesigned to match the reference screenshot:
 * - Soft animated background & accent transitions across all accent swatches
 * - Dark / Light / System mode pill with floating "Follow system settings" tooltip
 * - Category-filtered built-in wallpaper gallery ("All images", "Nature", "Space", "Cars", "Abstract")
 * - Gradient "Custom" photo picker card + 3-column portrait wallpaper grid
 * - Interactive Wallpaper / Spotlight Opacity Editor (0–100% live preview + Save)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeCustomizerScreen(
    themeMode: ThemeMode,
    accentId: String,
    density: LibraryDensity,
    useGridView: Boolean,
    customBgUri: String?,
    customBgOpacity: Float,
    customBgStyle: CustomBgStyle,
    sampleTracks: List<Track>,
    onDismiss: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectAccent: (String) -> Unit,
    onSelectDensity: (LibraryDensity) -> Unit,
    onToggleGridView: (Boolean) -> Unit,
    onSaveBackgroundConfig: (Uri?, String?, Float, CustomBgStyle) -> Unit,
    onClearBackground: () -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current
    val preset = remember(accentId) { AccentPresets.byId(accentId) }
    val systemDark = isSystemInDarkTheme()
    val previewIsDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }

    var selectedCategory by remember { mutableStateOf(WallpaperCategory.ALL) }

    // Editor state when picking a new photo, selecting a built-in wallpaper, or tuning the active background
    var isEditingBg by remember { mutableStateOf(false) }
    var pendingPickedUri by remember { mutableStateOf<Uri?>(null) }
    var pendingBuiltInUri by remember { mutableStateOf<String?>(null) }
    var draftOpacity by remember(customBgOpacity, isEditingBg) { mutableFloatStateOf(customBgOpacity) }
    var draftStyle by remember(customBgStyle, isEditingBg) { mutableStateOf(customBgStyle) }

    BackHandler {
        if (isEditingBg) {
            isEditingBg = false
            pendingPickedUri = null
            pendingBuiltInUri = null
        } else {
            onDismiss()
        }
    }

    val colorAnim = tween<Color>(durationMillis = 420, easing = FastOutSlowInEasing)
    val activeAccent by animateColorAsState(Color(preset.colorHex), colorAnim, label = "tc_accent")
    val onActiveAccent = contrastContentColor(activeAccent)
    val outerBg by animateColorAsState(
        Color(if (previewIsDark) preset.darkBgHex else preset.lightBgHex),
        colorAnim,
        label = "tc_outer_bg"
    )
    val phoneBg by animateColorAsState(
        Color(if (previewIsDark) preset.darkSurfaceHex else preset.lightSurfaceHex),
        colorAnim,
        label = "tc_phone_bg"
    )
    val dockBg by animateColorAsState(
        if (previewIsDark) Color(0xFF0A0B0F) else Color(0xFFFFFFFF),
        colorAnim,
        label = "tc_dock_bg"
    )
    val primaryText by animateColorAsState(
        if (previewIsDark) Color(0xFFF5F5F7) else Color(0xFF14151F),
        colorAnim,
        label = "tc_text"
    )
    val secondaryText by animateColorAsState(
        if (previewIsDark) Color(0xFFA0A4B8) else Color(0xFF5A5D70),
        colorAnim,
        label = "tc_sub"
    )
    val pillBg by animateColorAsState(
        if (previewIsDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f),
        colorAnim,
        label = "tc_pill"
    )

    var showSystemTooltip by remember { mutableStateOf(false) }
    LaunchedEffect(showSystemTooltip) {
        if (showSystemTooltip) {
            delay(2000L)
            showSystemTooltip = false
        }
    }

    val bgPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingPickedUri = uri
            pendingBuiltInUri = null
            draftOpacity = customBgOpacity.coerceIn(0.15f, 1f)
            draftStyle = customBgStyle
            isEditingBg = true
        }
    }

    val activePreviewModel: Any? = pendingPickedUri ?: pendingBuiltInUri ?: customBgUri
    val filteredWallpapers = remember(selectedCategory) {
        BuiltInWallpapers.filter(selectedCategory)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(outerBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        AnimatedContent(
            targetState = isEditingBg && activePreviewModel != null,
            transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
            label = "theme_editor_switch"
        ) { editorMode ->
            if (editorMode && activePreviewModel != null) {
                WallpaperOpacityEditor(
                    imageModel = activePreviewModel,
                    opacity = draftOpacity,
                    style = draftStyle,
                    accent = activeAccent,
                    phoneBg = phoneBg,
                    outerBg = outerBg,
                    dockBg = dockBg,
                    primaryText = primaryText,
                    secondaryText = secondaryText,
                    pillBg = pillBg,
                    isDark = previewIsDark,
                    onOpacityChange = { draftOpacity = it },
                    onStyleChange = { draftStyle = it },
                    onBack = {
                        isEditingBg = false
                        pendingPickedUri = null
                        pendingBuiltInUri = null
                    },
                    onSave = {
                        onSaveBackgroundConfig(
                            pendingPickedUri,
                            pendingBuiltInUri ?: customBgUri,
                            draftOpacity,
                            draftStyle
                        )
                        isEditingBg = false
                        pendingPickedUri = null
                        pendingBuiltInUri = null
                    }
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 28.dp)
                ) {
                    // Top Bar: Back | Theme | Density + List/Grid
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("theme_customizer_back")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = strings.back,
                                tint = primaryText
                            )
                        }
                        Text(
                            text = strings.themeTitle,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = primaryText,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = activeAccent,
                            modifier = Modifier
                                .clickable {
                                    val next = when (density) {
                                        LibraryDensity.SMALL -> LibraryDensity.MEDIUM
                                        LibraryDensity.MEDIUM -> LibraryDensity.BIG
                                        LibraryDensity.BIG -> LibraryDensity.SMALL
                                    }
                                    onSelectDensity(next)
                                }
                                .testTag("theme_density_toggle")
                        ) {
                            Text(
                                text = when (density) {
                                    LibraryDensity.SMALL -> strings.densitySmall
                                    LibraryDensity.MEDIUM -> strings.densityMedium
                                    LibraryDensity.BIG -> strings.densityBig
                                },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = onActiveAccent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(2.dp))
                        IconButton(
                            onClick = { onToggleGridView(false) },
                            modifier = Modifier.testTag("theme_list_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ViewList,
                                contentDescription = "List",
                                tint = if (!useGridView) activeAccent else secondaryText
                            )
                        }
                        IconButton(
                            onClick = { onToggleGridView(true) },
                            modifier = Modifier.testTag("theme_grid_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GridView,
                                contentDescription = "Grid",
                                tint = if (useGridView) activeAccent else secondaryText
                            )
                        }
                    }

                    // Color Section Header
                    Text(
                        text = strings.themeColorLabel,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = primaryText,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 14.dp)
                    )

                    // Circular Color Swatches Grid matching reference screenshot
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        AccentPresets.ALL.forEach { p ->
                            val selected = accentId == p.id
                            val swatchColor = if (p.id == "classic") {
                                if (previewIsDark) Color(0xFF232836) else Color(0xFFF3F4F8)
                            } else {
                                Color(p.colorHex)
                            }
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clickable { onSelectAccent(p.id) }
                                    .testTag("theme_accent_${p.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) primaryText else primaryText.copy(alpha = 0.16f),
                                            shape = CircleShape
                                        )
                                        .padding(if (selected) 3.dp else 0.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                )
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .align(Alignment.BottomEnd)
                                            .clip(CircleShape)
                                            .background(Color.White)
                                            .border(1.dp, Color.Black.copy(alpha = 0.14f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = Color(0xFF14151F),
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Dark / Light / System Segmented Pill
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .clip(RoundedCornerShape(50))
                            .background(pillBg)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            Triple(ThemeMode.DARK, strings.darkMode, Icons.Rounded.DarkMode),
                            Triple(ThemeMode.LIGHT, strings.lightMode, Icons.Rounded.LightMode),
                            Triple(ThemeMode.SYSTEM, strings.systemMode, Icons.Rounded.PhoneAndroid)
                        ).forEach { (mode, label, icon) ->
                            val selected = themeMode == mode
                            val chipBg by animateColorAsState(
                                if (selected) activeAccent else Color.Transparent,
                                tween(260, easing = FastOutSlowInEasing),
                                label = "mode_chip_${mode.code}"
                            )
                            val chipContent by animateColorAsState(
                                if (selected) onActiveAccent else primaryText,
                                tween(260, easing = FastOutSlowInEasing),
                                label = "mode_txt_${mode.code}"
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(50))
                                    .background(chipBg)
                                    .clickable {
                                        onSelectThemeMode(mode)
                                        if (mode == ThemeMode.SYSTEM) showSystemTooltip = true
                                    }
                                    .padding(vertical = 10.dp)
                                    .testTag("theme_mode_${mode.code}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(icon, contentDescription = null, tint = chipContent, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(label, style = MaterialTheme.typography.labelLarge, color = chipContent, maxLines = 1)
                                }
                            }
                        }
                    }

                    // Active Wallpaper Quick Edit & Reset Bar
                    if (!customBgUri.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(pillBg)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(context).data(customBgUri).crossfade(false).build(),
                                contentDescription = strings.customBackground,
                                contentScale = ContentScale.Crop,
                                placeholder = if (isPreview) ColorPainter(phoneBg) else null,
                                error = if (isPreview) ColorPainter(phoneBg) else null,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (customBgStyle == CustomBgStyle.SPOTLIGHT) strings.spotlightLabel else strings.wallpaperLabel,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = primaryText
                                )
                                Text(
                                    text = "${strings.opacityLabel} ${(customBgOpacity * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = secondaryText
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = activeAccent.copy(alpha = 0.18f),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        pendingPickedUri = null
                                        pendingBuiltInUri = null
                                        draftOpacity = customBgOpacity
                                        draftStyle = customBgStyle
                                        isEditingBg = true
                                    }
                                    .testTag("theme_edit_bg")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Edit, contentDescription = strings.opacityLabel, tint = activeAccent, modifier = Modifier.size(19.dp))
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = primaryText.copy(alpha = 0.08f),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onClearBackground)
                                    .testTag("theme_reset_bg")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = strings.resetBackground, tint = primaryText, modifier = Modifier.size(19.dp))
                                }
                            }
                        }
                    }

                    // Category Tab Strip with crisp underline indicator matching screenshot
                    Spacer(modifier = Modifier.height(22.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        BuiltInWallpapers.CATEGORIES.forEach { cat ->
                            val selected = selectedCategory == cat
                            val catLabel = when (cat) {
                                WallpaperCategory.ALL -> strings.wallpapersAll
                                WallpaperCategory.NATURE -> strings.wallpapersNature
                                WallpaperCategory.SPACE -> strings.wallpapersSpace
                                WallpaperCategory.CARS -> strings.wallpapersCars
                                WallpaperCategory.ABSTRACT -> strings.wallpapersAbstract
                            }
                            Column(
                                modifier = Modifier
                                    .clickable { selectedCategory = cat }
                                    .padding(vertical = 4.dp)
                                    .testTag("wallpaper_cat_${cat.code}"),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = catLabel,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) primaryText else secondaryText,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .width(if (selected) 48.dp else 0.dp)
                                        .height(2.5.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(if (selected) primaryText else Color.Transparent)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // 3-Column Portrait Wallpaper Grid matching screenshot (first card = gradient "Custom" picker)
                    val gridEntries = remember(filteredWallpapers, selectedCategory) {
                        buildList<BuiltInWallpaper?> {
                            if (selectedCategory == WallpaperCategory.ALL) add(null) // Custom picker tile first
                            addAll(filteredWallpapers)
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        gridEntries.chunked(3).forEach { rowEntries ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowEntries.forEach { wallpaper ->
                                    if (wallpaper == null) {
                                        // Gradient "Custom" Photo Picker card
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(0.66f)
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(Color(0xFF6B2CF5), Color(0xFFD91E5B))
                                                    )
                                                )
                                                .clickable {
                                                    bgPicker.launch(
                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                    )
                                                }
                                                .testTag("theme_pick_bg"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(46.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.White.copy(alpha = 0.22f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.AddPhotoAlternate,
                                                        contentDescription = strings.customBackground,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(24.dp)
                                                    )
                                                }
                                                Text(
                                                    text = strings.customWallpaperLabel,
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    } else {
                                        val wallUri = remember(wallpaper.resName, context.packageName) {
                                            wallpaper.toUriString(context)
                                        }
                                        val isActive = customBgUri == wallUri
                                        val wallTitle = if (language.code == "bn") wallpaper.titleBn else wallpaper.titleEn
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(0.66f)
                                                .clip(RoundedCornerShape(16.dp))
                                                .border(
                                                    width = if (isActive) 2.5.dp else 0.5.dp,
                                                    color = if (isActive) activeAccent else primaryText.copy(alpha = 0.10f),
                                                    shape = RoundedCornerShape(16.dp)
                                                )
                                                .clickable {
                                                    pendingPickedUri = null
                                                    pendingBuiltInUri = wallUri
                                                    draftOpacity = customBgOpacity.coerceIn(0.20f, 1f)
                                                    draftStyle = customBgStyle
                                                    isEditingBg = true
                                                }
                                                .testTag("theme_wall_${wallpaper.id}")
                                        ) {
                                            AsyncImage(
                                                model = ImageRequest.Builder(context)
                                                    .data(wallUri)
                                                    .crossfade(true)
                                                    .build(),
                                                contentDescription = wallTitle,
                                                contentScale = ContentScale.Crop,
                                                placeholder = if (isPreview) ColorPainter(phoneBg) else null,
                                                error = if (isPreview) ColorPainter(phoneBg) else null,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            if (isActive) {
                                                Box(
                                                    modifier = Modifier
                                                        .padding(8.dp)
                                                        .size(24.dp)
                                                        .align(Alignment.TopEnd)
                                                        .clip(CircleShape)
                                                        .background(activeAccent),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        tint = onActiveAccent,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                repeat(3 - rowEntries.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating "Follow system settings" pill tooltip
        AnimatedVisibility(
            visible = showSystemTooltip && !isEditingBg,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.9f),
            exit = fadeOut(tween(220)) + scaleOut(targetScale = 0.9f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 36.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xFF1B1E28),
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.followSystem, style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun PreviewBackgroundLayer(
    imageModel: Any,
    opacity: Float,
    style: CustomBgStyle
) {
    val context = LocalContext.current
    val alpha = opacity.coerceIn(0f, 1f)
    if (style == CustomBgStyle.SPOTLIGHT) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    this.alpha = alpha
                }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0.0f to Color.Transparent,
                            0.36f to Color.Black.copy(alpha = 0.42f),
                            1.0f to Color.Black
                        ),
                        blendMode = BlendMode.DstIn
                    )
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Black,
                            0.55f to Color.Black.copy(alpha = 0.72f),
                            1.0f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context).data(imageModel).crossfade(false).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    } else {
        AsyncImage(
            model = ImageRequest.Builder(context).data(imageModel).crossfade(false).build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = alpha,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun WallpaperOpacityEditor(
    imageModel: Any,
    opacity: Float,
    style: CustomBgStyle,
    accent: Color,
    phoneBg: Color,
    outerBg: Color,
    dockBg: Color,
    primaryText: Color,
    secondaryText: Color,
    pillBg: Color,
    isDark: Boolean,
    onOpacityChange: (Float) -> Unit,
    onStyleChange: (CustomBgStyle) -> Unit,
    onBack: () -> Unit,
    onSave: () -> Unit
) {
    val strings = LocalAppStrings.current
    val percent = (opacity * 100f).roundToInt().coerceIn(0, 100)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(outerBg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("wallpaper_editor_back")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.back, tint = primaryText)
            }
            Spacer(modifier = Modifier.weight(1f))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(pillBg)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    CustomBgStyle.WALLPAPER to strings.wallpaperLabel,
                    CustomBgStyle.SPOTLIGHT to strings.spotlightLabel
                ).forEach { (option, label) ->
                    val selected = style == option
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (selected) accent else Color.Transparent,
                        modifier = Modifier
                            .clickable { onStyleChange(option) }
                            .testTag("bg_style_${option.code}")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (selected) Color.White else primaryText,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.size(48.dp))
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 36.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = phoneBg,
                border = BorderStroke(1.5.dp, primaryText.copy(alpha = 0.08f)),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(0.49f)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    PreviewBackgroundLayer(
                        imageModel = imageModel,
                        opacity = opacity,
                        style = style
                    )

                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.appName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = primaryText,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = primaryText.copy(alpha = 0.72f), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(Icons.Rounded.Sort, contentDescription = null, tint = primaryText.copy(alpha = 0.72f), modifier = Modifier.size(16.dp))
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (isDark) Color.Black.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.65f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(strings.tabVideos, fontSize = 9.sp, color = secondaryText)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(accent)
                                    .padding(horizontal = 10.dp, vertical = 3.dp)
                            ) {
                                Text(strings.tabSongs, fontSize = 9.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (isDark) Color.Black.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.65f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(strings.tabFolders, fontSize = 9.sp, color = secondaryText)
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            repeat(7) { idx ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(primaryText.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MusicNote,
                                            contentDescription = null,
                                            tint = primaryText.copy(alpha = 0.45f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(if (idx % 2 == 0) 0.78f else 0.58f)
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(primaryText.copy(alpha = 0.16f))
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.42f)
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(primaryText.copy(alpha = 0.10f))
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(accent.copy(alpha = if (isDark) 0.34f else 0.20f))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(primaryText.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = primaryText.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = primaryText, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.Rounded.SkipNext, contentDescription = null, tint = primaryText, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(dockBg)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.opacityLabel,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = primaryText,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accent.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "$percent%",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            Slider(
                value = opacity,
                onValueChange = onOpacityChange,
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = primaryText.copy(alpha = 0.14f)
                ),
                modifier = Modifier.testTag("wallpaper_opacity_slider")
            )

            Button(
                onClick = onSave,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("wallpaper_opacity_save")
            ) {
                Text(
                    text = strings.save,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White
                )
            }
        }
    }
}
