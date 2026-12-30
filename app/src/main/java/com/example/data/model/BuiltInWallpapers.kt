package com.example.data.model

import android.content.Context

enum class WallpaperCategory(val code: String) {
    ALL("all"),
    SPACE("space"),
    NATURE("nature"),
    CARS("cars"),
    ABSTRACT("abstract")
}

data class BuiltInWallpaper(
    val id: String,
    val resName: String,
    val titleEn: String,
    val titleBn: String,
    val category: WallpaperCategory
) {
    fun toUriString(packageName: String): String =
        "android.resource://$packageName/drawable/$resName"

    fun toUriString(context: Context): String =
        toUriString(context.packageName)
}

/**
 * Curated bundled wallpaper collection stored under res/drawable/ so Theme works 100% offline.
 */
object BuiltInWallpapers {
    val ALL: List<BuiltInWallpaper> = listOf(
        BuiltInWallpaper(
            id = "wall_crimson_planet",
            resName = "img_wall_crimson_planet",
            titleEn = "Crimson Planet",
            titleBn = "লাল গ্রহ",
            category = WallpaperCategory.SPACE
        ),
        BuiltInWallpaper(
            id = "wall_neon_car",
            resName = "img_wall_neon_car",
            titleEn = "Neon Drive",
            titleBn = "নিয়ন ড্রাইভ",
            category = WallpaperCategory.CARS
        ),
        BuiltInWallpaper(
            id = "wall_mountain_road",
            resName = "img_wall_mountain_road",
            titleEn = "Alpine Road",
            titleBn = "পাহাড়ি পথ",
            category = WallpaperCategory.NATURE
        ),
        BuiltInWallpaper(
            id = "wall_aurora_nature",
            resName = "img_wall_aurora_nature",
            titleEn = "Aurora Lake",
            titleBn = "অরোরা লেক",
            category = WallpaperCategory.NATURE
        ),
        BuiltInWallpaper(
            id = "wall_abstract_rose",
            resName = "img_wall_abstract_rose",
            titleEn = "Rose Mist",
            titleBn = "রোজ মিস্ট",
            category = WallpaperCategory.ABSTRACT
        ),
        BuiltInWallpaper(
            id = "art_midnight_pulse",
            resName = "img_art_midnight_pulse",
            titleEn = "Midnight Pulse",
            titleBn = "মিডনাইট পালস",
            category = WallpaperCategory.ABSTRACT
        ),
        BuiltInWallpaper(
            id = "art_violet_horizon",
            resName = "img_art_violet_horizon",
            titleEn = "Violet Horizon",
            titleBn = "বেগুনি দিগন্ত",
            category = WallpaperCategory.SPACE
        ),
        BuiltInWallpaper(
            id = "art_monsoon_echo",
            resName = "img_art_monsoon_echo",
            titleEn = "Monsoon Echo",
            titleBn = "বর্ষার প্রতিধ্বনি",
            category = WallpaperCategory.NATURE
        ),
        BuiltInWallpaper(
            id = "art_golden_raga",
            resName = "img_art_golden_raga",
            titleEn = "Golden Raga",
            titleBn = "সোনালি রাগ",
            category = WallpaperCategory.ABSTRACT
        )
    )

    val CATEGORIES: List<WallpaperCategory> = listOf(
        WallpaperCategory.ALL,
        WallpaperCategory.NATURE,
        WallpaperCategory.SPACE,
        WallpaperCategory.CARS,
        WallpaperCategory.ABSTRACT
    )

    fun filter(category: WallpaperCategory): List<BuiltInWallpaper> =
        if (category == WallpaperCategory.ALL) ALL
        else ALL.filter { it.category == category }
}
