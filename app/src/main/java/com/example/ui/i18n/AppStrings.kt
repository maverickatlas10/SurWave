package com.example.ui.i18n

import androidx.compose.runtime.Immutable
import com.example.data.model.AppLanguage

@Immutable
interface AppStrings {
    val appName: String
    val greetingMorning: String
    val greetingAfternoon: String
    val greetingEvening: String
    val navHome: String
    val navLibrary: String
    val navSearch: String
    val featuredTitle: String
    val recentlyPlayed: String
    val mostPlayed: String
    val withLyrics: String
    val likedSongs: String
    val quickPicks: String
    val demoStudioBadge: String
    val localAudioBadge: String
    val scanBannerTitle: String
    val scanBannerSubtitle: String
    val scanAction: String
    val dismissAction: String
    val favorites: String
    val equalizer: String
    val sleepTimer: String
    val playlists: String
    val tabVideos: String
    val tabSongs: String
    val tabAlbums: String
    val tabArtists: String
    val tabFolders: String
    val tabPlaylists: String
    val songsCount: (Int) -> String
    val albumsCount: (Int) -> String
    val artistsCount: (Int) -> String
    val videosCount: (Int) -> String
    val playAll: String
    val shuffleAll: String
    val sortTitle: String
    val sortArtist: String
    val sortDuration: String
    val sortRecent: String
    val sortNewest: String
    val sortMostPlayed: String
    val sortAZ: String
    val sortMostCount: String
    val albumsSortTitle: String
    val artistsSortTitle: String
    val newPlaylist: String
    val renamePlaylist: String
    val deletePlaylist: String
    val playlistNameHint: String
    val create: String
    val save: String
    val cancel: String
    val clear: String
    val delete: String
    val addToPlaylist: String
    val removeFromPlaylist: String
    val playNext: String
    val addToQueue: String
    val clearQueueTitle: String
    val clearQueueMessage: String
    val searchHint: String
    val recentSearches: String
    val clearAll: String
    val noResultsTitle: String
    val noResultsSubtitle: String
    val emptyFavoritesTitle: String
    val emptyFavoritesSubtitle: String
    val emptyPlaylistTitle: String
    val emptyPlaylistSubtitle: String
    val emptyLibraryTitle: String
    val emptyLibrarySubtitle: String
    val nowPlaying: String
    val lyricsTab: String
    val queueTab: String
    val upNext: String
    val noLyricsTitle: String
    val noLyricsSubtitle: String
    val importLrc: String
    val editLyrics: String
    val exportLrc: String
    val lyricsSimpleMode: String
    val lyricsSyncedMode: String
    val tapStampHint: String
    val addLine: String
    val abRepeat: String
    val abSetA: String
    val abSetB: String
    val abClear: String
    val lyricsEditorHint: String
    val eqTitle: String
    val eqSubtitle: String
    val bassBoost: String
    val virtualizer: String
    val eqHardwareNote: String
    val timerTitle: String
    val timerSubtitle: String
    val timerOff: String
    val timerEndOfTrack: String
    val timerMinutes: (Int) -> String
    val timerActiveRemaining: (String) -> String
    val timerEndTrackActive: String
    val timerCancel: String
    val timerStart: String
    val settingsTitle: String
    val languageLabel: String
    val themeModeLabel: String
    val themeTitle: String
    val darkMode: String
    val lightMode: String
    val systemMode: String
    val followSystem: String
    val densitySmall: String
    val densityMedium: String
    val densityBig: String
    val customBackground: String
    val resetBackground: String
    val playtimeLabel: String
    val backupRestoreLabel: String
    val backupExport: String
    val backupImport: String
    val backupSuccess: String
    val restoreSuccess: String
    val restoreError: String
    val hiddenFilesLabel: String
    val hiddenFilesCount: (Int) -> String
    val viewHiddenFiles: String
    val hideTrack: String
    val unhideTrack: String
    val unhideAll: String
    val trackHiddenToast: String
    val trackUnhiddenToast: String
    val noHiddenTitle: String
    val noHiddenSubtitle: String
    val playbackSettingsLabel: String
    val hiResOutputLabel: String
    val hiResOutputSubtitle: String
    val musicVisualizerLabel: String
    val notificationSettingsLabel: String
    val notificationSettingsSubtitle: String
    val livePlaybackTitle: String
    val livePlaybackTierAndroid16: String
    val livePlaybackTierOemStandard: String
    val livePlaybackTierStandard: String
    val livePlaybackNotifOn: String
    val livePlaybackNotifOff: String
    val livePlaybackPromotedOn: String
    val livePlaybackPromotedOff: String
    val livePlaybackVivoNote: String
    val livePlaybackOemNote: String
    val livePlaybackGlassStyleNote: String
    val notificationStyleLabel: String
    val notificationStyleLiquidCrystal: String
    val notificationStyleSystemMedia: String
    val notificationStyleHint: String
    val livePlaybackOpenSettings: String
    val aboutLabel: String
    val stopOnCloseLabel: String
    val stopOnCloseSubtitle: String
    val glowIntensityLabel: String
    val glowIntensitySubtitle: String
    val rescanLibrary: String
    val rescanDone: (Int) -> String
    val audioSourceLabel: String
    val localSongsFound: (Int, Int) -> String
    val back: String
    val stop: String
    val addedToPlaylist: (String) -> String
    val addedToQueue: String
    val lyricsSaved: String
    val lrcExported: String
    val setAsRingtone: String
    val ringtoneSetSuccess: String
    val ringtonePermissionHint: String
    val ringtoneError: String
    val editTags: String
    val tagEditorTitle: String
    val editingMultipleSongs: (Int) -> String
    val tagTitleLabel: String
    val tagAlbumLabel: String
    val tagArtistLabel: String
    val tagAlbumArtistLabel: String
    val tagGenreLabel: String
    val filePathLabel: String
    val changeCover: String
    val tagsSaved: String
    val tagBatchNote: String
    val multiSelect: String
    val selectedCount: (Int) -> String
    val selectAll: String
    val deselectAll: String
    val selectInBetween: String
    val invertSelection: String
    val options: String
    val advancedShuffle: String
    val addFavoritesBatch: String
    val removeFavoritesBatch: String
    val share: String
    val landscapeMode: String
    val openVideo: String
    val addVideo: String
    val videosSubtitle: String
    val emptyVideosTitle: String
    val emptyVideosSubtitle: String
    val supportedFormatsNote: String
    val playbackModeOrder: String
    val playbackModeLoopAll: String
    val playbackModeLoopOne: String
    val playbackSpeed: String
    val internalStorage: String
    val lyricsBadge: String
    val welcomeLabel: String
    val listenerName: String
    val historyLabel: String
    val lastAddedLabel: String
    val suggestionsLabel: String
    val newMusicMixLabel: String
    val topArtistsLabel: String
    val topAlbumsLabel: String
    val recentArtistsLabel: String
    val recentAlbumsLabel: String
    val addSongsToPlaylist: String
    val addSongsDone: (Int) -> String
    val smartPlaylistsLabel: String
    val myPlaylistsLabel: String
    val navPlaylists: String
    val customThemeNote: String
    val editNameTitle: String
    val userNameHint: String
    val nameSavedToast: String
    val wallpaperLabel: String
    val spotlightLabel: String
    val opacityLabel: String
    val openNotificationSettings: String
    val changePhotoLabel: String
    val removePhotoLabel: String
    val editTopArtists: String
    val editTopAlbums: String
    val resetAutoOrder: String
    val pinnedCount: (Int) -> String
    val topSectionEditHint: String
    val scanAudioVideoLabel: String
    val scanAudioVideoSubtitle: String
    val importVideosLabel: String
    val scanAudioOnlyLabel: String
    val videosImportedToast: (Int) -> String
    val pullToRefreshHint: String
    val lyricsImportedToast: (Int) -> String
    val lyricsImportError: String
    val seekIntervalLabel: String
    val videoTracksLabel: String
    val audioTrackLabel: String
    val subtitleTrackLabel: String
    val subtitlesOff: String
    val loadSubtitleFile: String
    val subtitleLoadedToast: String
    val subtitleLoadError: String
    val screenLockedLabel: String
    val tapToUnlock: String
    val holdSpeed2x: String
    val aspectFit: String
    val aspectFill: String
    val aspectZoom: String
    val videoSettingsLabel: String
    val brightnessLabel: String
    val volumeLabel: String
    val videoVolumeSystemBlocked: String
    val eqCustom: String
    val eqBassBooster: String
    val eqVocalBooster: String
    val eqTrebleBooster: String
    val scanVideosLabel: String
    val scanVideosSubtitle: String
    val videoScanDone: (Int) -> String
    val noNewVideosFound: String
    val videoFoldersCount: (Int) -> String
    val aspectCrop: String
    val aspectStretch: String
    val aspect16x9: String
    val aspect4x3: String
    val aspectOriginal: String
    val screenScalingLabel: String
    val abRepeatLabel: String
    val abSetPointA: String
    val abSetPointB: String
    val abClearLabel: String
    val floatingWindowLabel: String
    val overlayPermissionTitle: String
    val overlayPermissionMessage: String
    val grantPermissionLabel: String
    val moreOptionsLabel: String
    val videoInfoLabel: String
    val loopVideoLabel: String
    val resetResumeLabel: String
    val resumeResetToast: String
    val previousVideoLabel: String
    val nextVideoLabel: String
    val resolutionLabel: String
    val bitrateLabel: String
    val fileSizeLabel: String
    val formatLabel: String
    val fullscreenLabel: String
    val orientationLabel: String
    val closeLabel: String
    val allowAllVideosTitle: String
    val allowAllVideosSubtitle: String
    val allowAllButtonLabel: String
    val limitedAccessBannerText: String
    val manageAccessLabel: String
    val viewHiddenFilesLabel: String
    val videoNotFoundTitle: String
    val browseVideoFoldersLabel: String
    val pickFolderManuallyLabel: String
    val allVideosChipLabel: String
    val videoFoldersSheetTitle: String
    val deletedToast: String
    val deleteFailedToast: String
    val deleteConfirmTitle: String
    val deleteConfirmMessage: (String) -> String
    val deleteAudioLabel: String
    val trashBinTitle: String
    val trashBinSubtitle: String
    val moveToTrashLabel: String
    val movedToTrashToast: (Int) -> String
    val restoredFromTrashToast: String
    val permanentlyDeletedToast: String
    val restoreLabel: String
    val deletePermanentlyLabel: String
    val emptyTrashLabel: String
    val emptyTrashConfirmTitle: String
    val emptyTrashConfirmMessage: String
    val trashEmptyTitle: String
    val trashEmptySubtitle: String
    val trashDaysLeft: (Int) -> String
    val trashFilterAll: String
    val trashCountLabel: (Int) -> String
    val searchLyricsOnline: String
    val lyricsSearchTitle: String
    val lyricsSearchHint: String
    val lyricsSearchOffline: String
    val lyricsSearchEmpty: String
    val lyricsUseThis: String
    val lyricsResumeSync: String
    val lyricsSyncedBadge: String
    val lyricsPlainBadge: String
    val lyricsAutoPreamp: (String) -> String
    val lyricsSavedOnlineToast: String
    val themeColorLabel: String
    val wallpapersAll: String
    val wallpapersNature: String
    val wallpapersSpace: String
    val wallpapersCars: String
    val wallpapersAbstract: String
    val customWallpaperLabel: String
    val albumPlayAll: String
    val albumShuffle: String
    val albumAddToQueue: String
    val albumOpen: String
    val autoEqLabel: String
    val autoEqSubtitle: String
    val crossfadeLabel: String
    val crossfadeGapless: String
    val crossfadeManualSkipLabel: String
    val crossfadeTriggerNow: String
    val adaptiveBufferLabel: String
    val adaptiveBufferLowLatency: String
    val adaptiveBufferBatterySaver: String
    val lyricsOffsetLabel: String
    val lyricsOffsetResetHint: String
    val sleepFadeNote: String
    val sleepShakeExtendLabel: String
    val sleepShakeExtendSubtitle: String
    val outputChannelSectionTitle: String
    val stereoBalanceLabel: String
    val monoAudioLabel: String
    val monoAudioSubtitle: String
    val skipSilenceLabel: String
    val skipSilenceSubtitle: String
    val loudnessNormLabel: String
    val loudnessNormSubtitle: String
    val bookmarksTitle: String
    val bookmarkAddHint: String
    val bookmarkAddAction: String
    val bookmarkEmptyTitle: String
    val bookmarkEmptySubtitle: String
    val bookmarkLongTrackBadge: String
    val libraryFiltersTitle: String
    val minDurationLabel: String
    val minDurationOff: String
    val excludedFoldersTitle: String
    val excludedFoldersEmpty: String
    val hiddenTracksCountLabel: (Int) -> String
    val rescanNowLabel: String
    val nativePipLabel: String
    val pipNotSupportedMsg: String
    val playAsAudioLabel: String
    val switchedToAudioMsg: String
}

object EnglishStrings : AppStrings {
    override val appName = "SurWave"
    override val greetingMorning = "Good Morning"
    override val greetingAfternoon = "Good Afternoon"
    override val greetingEvening = "Good Evening"
    override val navHome = "Home"
    override val navLibrary = "Library"
    override val navSearch = "Search"
    override val featuredTitle = "Featured Aura"
    override val recentlyPlayed = "Recently played"
    override val mostPlayed = "Most played"
    override val withLyrics = "With Lyrics"
    override val likedSongs = "Liked songs"
    override val quickPicks = "Studio Collection"
    override val demoStudioBadge = "Studio Demo"
    override val localAudioBadge = "Device Audio"
    override val scanBannerTitle = "Bring your local music"
    override val scanBannerSubtitle = "Allow audio access for MP3, FLAC, WAV, MIDI, AC3, AAC, M4A & more."
    override val scanAction = "Scan"
    override val dismissAction = "Later"
    override val favorites = "Favorites"
    override val equalizer = "Equalizer"
    override val sleepTimer = "Sleep timer"
    override val playlists = "Playlists"
    override val tabVideos = "Videos"
    override val tabSongs = "Songs"
    override val tabAlbums = "Albums"
    override val tabArtists = "Artists"
    override val tabFolders = "Folders"
    override val tabPlaylists = "Playlists"
    override val songsCount: (Int) -> String = { if (it == 1) "1 song" else "$it songs" }
    override val albumsCount: (Int) -> String = { if (it == 1) "1 album" else "$it albums" }
    override val artistsCount: (Int) -> String = { if (it == 1) "1 artist" else "$it artists" }
    override val videosCount: (Int) -> String = { if (it == 1) "1 video" else "$it videos" }
    override val playAll = "Play All"
    override val shuffleAll = "Shuffle all"
    override val sortTitle = "Title"
    override val sortArtist = "Artist"
    override val sortDuration = "Duration"
    override val sortRecent = "Recent"
    override val sortNewest = "Newest"
    override val sortMostPlayed = "Most played"
    override val sortAZ = "A to Z"
    override val sortMostCount = "Most count"
    override val albumsSortTitle = "Albums sort"
    override val artistsSortTitle = "Artists sort"
    override val newPlaylist = "New playlist"
    override val renamePlaylist = "Rename playlist"
    override val deletePlaylist = "Delete playlist"
    override val playlistNameHint = "Late Night Vibes..."
    override val create = "Create"
    override val save = "Save"
    override val cancel = "Cancel"
    override val clear = "Clear"
    override val delete = "Delete"
    override val addToPlaylist = "Add to playlist"
    override val removeFromPlaylist = "Remove from playlist"
    override val playNext = "Play next"
    override val addToQueue = "Add to queue"
    override val clearQueueTitle = "Clear play queue"
    override val clearQueueMessage = "Do you want to clear current play queue?"
    override val searchHint = "Search songs, artists, albums, folders..."
    override val recentSearches = "Recent Searches"
    override val clearAll = "Clear"
    override val noResultsTitle = "No matches found"
    override val noResultsSubtitle = "Try a different song title, artist, or folder name."
    override val emptyFavoritesTitle = "No liked songs yet"
    override val emptyFavoritesSubtitle = "Tap the heart icon on any track to keep it here."
    override val emptyPlaylistTitle = "This playlist is empty"
    override val emptyPlaylistSubtitle = "Tap the menu icon on any song to add it here."
    override val emptyLibraryTitle = "Ready for your music"
    override val emptyLibrarySubtitle = "Scan your device folders or enjoy the Studio Demo tracks."
    override val nowPlaying = "Music"
    override val lyricsTab = "Lyrics"
    override val queueTab = "Queue"
    override val upNext = "Up Next"
    override val noLyricsTitle = "No synced lyrics yet"
    override val noLyricsSubtitle = "Import an .lrc file or create synchronized lyrics live."
    override val importLrc = "Import .LRC"
    override val editLyrics = "LRC Studio"
    override val exportLrc = "Export .LRC"
    override val lyricsSimpleMode = "Simple"
    override val lyricsSyncedMode = "Synced"
    override val tapStampHint = "Tap stopwatch while song plays to stamp current time"
    override val addLine = "Add line"
    override val abRepeat = "A-B"
    override val abSetA = "Set A"
    override val abSetB = "Set B"
    override val abClear = "Clear A-B"
    override val lyricsEditorHint = "[00:04.20] Write your lyric line here..."
    override val eqTitle = "Equalizer"
    override val eqSubtitle = "10-band Hi-Res DSP & bass shaping"
    override val bassBoost = "Bass Boost"
    override val virtualizer = "3D Surround"
    override val eqHardwareNote = "Curves map cleanly to your device's DSP engine & stay saved."
    override val timerTitle = "Sleep timer"
    override val timerSubtitle = "Gently fades volume & pauses playback"
    override val timerOff = "Off"
    override val timerEndOfTrack = "End of current track"
    override val timerMinutes: (Int) -> String = { "$it min" }
    override val timerActiveRemaining: (String) -> String = { "Stops in $it" }
    override val timerEndTrackActive = "Stops after this song"
    override val timerCancel = "Turn Off"
    override val timerStart = "Start Timer"
    override val settingsTitle = "Settings"
    override val languageLabel = "Language"
    override val themeModeLabel = "Appearance"
    override val themeTitle = "Theme"
    override val darkMode = "Dark"
    override val lightMode = "Light"
    override val systemMode = "System"
    override val followSystem = "Follow system settings"
    override val densitySmall = "Small"
    override val densityMedium = "Medium"
    override val densityBig = "Big"
    override val customBackground = "Custom background"
    override val resetBackground = "Reset"
    override val playtimeLabel = "Playtime"
    override val backupRestoreLabel = "Backup & restore"
    override val backupExport = "Export backup (.JSON)"
    override val backupImport = "Restore backup"
    override val backupSuccess = "Library backup saved!"
    override val restoreSuccess = "Backup restored successfully!"
    override val restoreError = "Could not restore backup file"
    override val hiddenFilesLabel = "Hidden files"
    override val hiddenFilesCount: (Int) -> String = { if (it == 1) "1 file" else "$it files" }
    override val viewHiddenFiles = "View hidden files"
    override val hideTrack = "Hide"
    override val unhideTrack = "Unhide"
    override val unhideAll = "Unhide all"
    override val trackHiddenToast = "Song hidden from library"
    override val trackUnhiddenToast = "Song restored to library"
    override val noHiddenTitle = "No hidden files"
    override val noHiddenSubtitle = "Hidden songs appear here and can be restored anytime."
    override val playbackSettingsLabel = "Playback settings"
    override val hiResOutputLabel = "High-Resolution Float Audio"
    override val hiResOutputSubtitle = "Uses 32-bit float PCM sink & extension decoders when supported"
    override val musicVisualizerLabel = "Music visualizer"
    override val notificationSettingsLabel = "Notification settings"
    override val notificationSettingsSubtitle = "Lock screen & media controls (Prev, Play, Next, Stop)"
    override val livePlaybackTitle = "Live Playback & Island Status"
    override val livePlaybackTierAndroid16 = "Android 16 Live Updates active"
    override val livePlaybackTierOemStandard = "Standard MediaSession (OEM compatible)"
    override val livePlaybackTierStandard = "Standard Media3 notification"
    override val livePlaybackNotifOn = "Notifications: Allowed"
    override val livePlaybackNotifOff = "Notifications: Disabled"
    override val livePlaybackPromotedOn = "Promoted Live Updates: Allowed"
    override val livePlaybackPromotedOff = "Promoted Live Updates: Off in system settings"
    override val livePlaybackVivoNote = "Vivo OriginOS uses an OS whitelist for rich Origin Island pill animations. SurWave uses public MediaSession & MediaStyle APIs only."
    override val livePlaybackOemNote = "Uses public Android MediaSession & MediaStyle APIs. Rich capsule/pill display depends on your device OS support."
    override val livePlaybackGlassStyleNote = "Notification artwork is published with rounded translucent styling and dynamic album color. Final lock-screen blur/shape is drawn by your phone's SystemUI."
    override val notificationStyleLabel = "Notification Style"
    override val notificationStyleLiquidCrystal = "Liquid Crystal"
    override val notificationStyleSystemMedia = "System Media"
    override val notificationStyleHint = "System Media (default) uses the original native Android player with 5 controls and lock-screen carousel. Switch to Liquid Crystal anytime for the custom glass card."
    override val livePlaybackOpenSettings = "Open notification settings"
    override val aboutLabel = "About"
    override val stopOnCloseLabel = "Stop when app closes"
    override val stopOnCloseSubtitle = "Stops audio immediately when you swipe SurWave away"
    override val glowIntensityLabel = "Album Glow Aura"
    override val glowIntensitySubtitle = "Subtle album-tinted atmosphere behind Now Playing"
    override val rescanLibrary = "Rescan local audio"
    override val rescanDone: (Int) -> String = { "Library refreshed • $it local songs" }
    override val audioSourceLabel = "Library status"
    override val localSongsFound: (Int, Int) -> String = { local, demo -> "$local local songs • $demo studio demo" }
    override val back = "Back"
    override val stop = "Stop"
    override val addedToPlaylist: (String) -> String = { "Added to $it" }
    override val addedToQueue = "Added to queue"
    override val lyricsSaved = "Synced lyrics saved"
    override val lrcExported = ".LRC file exported"
    override val setAsRingtone = "Make as a ringtone"
    override val ringtoneSetSuccess = "Ringtone updated offline!"
    override val ringtonePermissionHint = "Please allow Modify System Settings to set ringtone"
    override val ringtoneError = "Could not set ringtone on this device"
    override val editTags = "Edit tags"
    override val tagEditorTitle = "Edit tags"
    override val editingMultipleSongs: (Int) -> String = { "Editing tags of $it songs" }
    override val tagTitleLabel = "Name"
    override val tagAlbumLabel = "Album"
    override val tagArtistLabel = "Artist"
    override val tagAlbumArtistLabel = "Album Artist"
    override val tagGenreLabel = "Genre"
    override val filePathLabel = "File path"
    override val changeCover = "Change"
    override val tagsSaved = "Changes saved permanently"
    override val tagBatchNote = "Leave fields blank to keep existing values unchanged."
    override val multiSelect = "Multi-Select"
    override val selectedCount: (Int) -> String = { "$it selected" }
    override val selectAll = "Select all"
    override val deselectAll = "Deselect"
    override val selectInBetween = "In-between"
    override val invertSelection = "Invert"
    override val options = "Options"
    override val advancedShuffle = "Advanced shuffle"
    override val addFavoritesBatch = "Add to favorites"
    override val removeFavoritesBatch = "Remove favorites"
    override val share = "Share"
    override val landscapeMode = "Vinyl View"
    override val openVideo = "Open Video"
    override val addVideo = "Add Video"
    override val videosSubtitle = "MP4, 3GP, WEBM, MOV, MKV & more"
    override val emptyVideosTitle = "No videos yet"
    override val emptyVideosSubtitle = "Tap Add Video to play MP4, 3GP, WEBM, MOV or MKV files."
    override val supportedFormatsNote = "Audio: MP3, MIDI, WAV, FLAC, AC3, AAC, M4A, OGG, OPUS"
    override val playbackModeOrder = "Order"
    override val playbackModeLoopAll = "Repeat All"
    override val playbackModeLoopOne = "Repeat One"
    override val playbackSpeed = "Speed"
    override val internalStorage = "Internal storage"
    override val lyricsBadge = "LYRICS"
    override val welcomeLabel = "Welcome,"
    override val listenerName = "Music Lover"
    override val historyLabel = "History"
    override val lastAddedLabel = "Last added"
    override val suggestionsLabel = "Suggestions"
    override val newMusicMixLabel = "New\nMusic\nMix"
    override val topArtistsLabel = "Top artists"
    override val topAlbumsLabel = "Top albums"
    override val recentArtistsLabel = "Recent artists"
    override val recentAlbumsLabel = "Recent albums"
    override val addSongsToPlaylist = "Add songs"
    override val addSongsDone: (Int) -> String = { "Updated • $it songs" }
    override val smartPlaylistsLabel = "Smart collections"
    override val myPlaylistsLabel = "Your playlists"
    override val navPlaylists = "Playlists"
    override val customThemeNote = "Tap a color to tint your entire player"
    override val editNameTitle = "Your Name"
    override val userNameHint = "Enter your name"
    override val nameSavedToast = "Name saved!"
    override val wallpaperLabel = "Wallpaper"
    override val spotlightLabel = "Spotlight"
    override val opacityLabel = "Opacity"
    override val openNotificationSettings = "Open app notifications"
    override val changePhotoLabel = "Change Photo"
    override val removePhotoLabel = "Remove"
    override val editTopArtists = "Edit top artists"
    override val editTopAlbums = "Edit top albums"
    override val resetAutoOrder = "Reset auto"
    override val pinnedCount: (Int) -> String = { if (it == 0) "Automatic order" else "$it pinned" }
    override val topSectionEditHint = "Tap to pin your favorites to the top, or reorder with arrows."
    override val scanAudioVideoLabel = "Scan audio & video"
    override val scanAudioVideoSubtitle = "Refresh local songs or pick videos from your device"
    override val importVideosLabel = "Import videos"
    override val scanAudioOnlyLabel = "Scan audio"
    override val videosImportedToast: (Int) -> String = { if (it == 1) "1 video added" else "$it videos added" }
    override val pullToRefreshHint = "Pull down to refresh library"
    override val lyricsImportedToast: (Int) -> String = { "Lyrics imported • $it lines" }
    override val lyricsImportError = "Could not read lyrics from this file"
    override val seekIntervalLabel = "Double-tap skip"
    override val videoTracksLabel = "Audio & Subtitles"
    override val audioTrackLabel = "Audio track"
    override val subtitleTrackLabel = "Subtitles"
    override val subtitlesOff = "Off"
    override val loadSubtitleFile = "Load subtitle file (.SRT / .VTT / .ASS)"
    override val subtitleLoadedToast = "Subtitle loaded"
    override val subtitleLoadError = "Could not load subtitle file"
    override val screenLockedLabel = "Lock"
    override val tapToUnlock = "Tap to unlock"
    override val holdSpeed2x = "2x Speed"
    override val aspectFit = "Fit"
    override val aspectFill = "Fill"
    override val aspectZoom = "Zoom"
    override val videoSettingsLabel = "Video settings"
    override val brightnessLabel = "Brightness"
    override val volumeLabel = "Volume"
    override val videoVolumeSystemBlocked = "Device policy blocks changing media volume right now"
    override val eqCustom = "Custom"
    override val eqBassBooster = "Bass booster"
    override val eqVocalBooster = "Vocal booster"
    override val eqTrebleBooster = "Treble booster"
    override val scanVideosLabel = "Scan videos"
    override val scanVideosSubtitle = "Select a folder to auto-scan all videos inside"
    override val videoScanDone: (Int) -> String = { if (it == 1) "1 new video found" else "$it new videos found" }
    override val noNewVideosFound = "No new videos found in this folder"
    override val videoFoldersCount: (Int) -> String = { if (it == 1) "1 folder saved" else "$it folders saved" }
    override val aspectCrop = "Crop"
    override val aspectStretch = "Stretch"
    override val aspect16x9 = "16:9"
    override val aspect4x3 = "4:3"
    override val aspectOriginal = "Original"
    override val screenScalingLabel = "Screen Scaling"
    override val abRepeatLabel = "A-B Repeat"
    override val abSetPointA = "Set Point A"
    override val abSetPointB = "Set Point B"
    override val abClearLabel = "Clear A-B"
    override val floatingWindowLabel = "Floating Window"
    override val overlayPermissionTitle = "Floating Window Permission"
    override val overlayPermissionMessage = "Allow \"Display over other apps\" so videos can keep playing in a small floating window while you use other apps."
    override val grantPermissionLabel = "Allow"
    override val moreOptionsLabel = "More Options"
    override val videoInfoLabel = "Video Info"
    override val loopVideoLabel = "Loop Video"
    override val resetResumeLabel = "Restart from Beginning"
    override val resumeResetToast = "Restarted from beginning"
    override val previousVideoLabel = "Previous Video"
    override val nextVideoLabel = "Next Video"
    override val resolutionLabel = "Resolution"
    override val bitrateLabel = "Bitrate"
    override val fileSizeLabel = "File Size"
    override val formatLabel = "Format"
    override val fullscreenLabel = "Fullscreen"
    override val orientationLabel = "Rotate"
    override val closeLabel = "Close"
    override val allowAllVideosTitle = "Allow all videos"
    override val allowAllVideosSubtitle = "For the best experience, please allow all photos and videos access"
    override val allowAllButtonLabel = "Allow all"
    override val limitedAccessBannerText = "Showing selected videos only"
    override val manageAccessLabel = "Manage"
    override val viewHiddenFilesLabel = "View hidden files"
    override val videoNotFoundTitle = "Video not found?"
    override val browseVideoFoldersLabel = "Browse video folders"
    override val pickFolderManuallyLabel = "Pick folder manually"
    override val allVideosChipLabel = "All videos"
    override val videoFoldersSheetTitle = "Video folders"
    override val deletedToast = "Deleted from device"
    override val deleteFailedToast = "Could not delete file"
    override val deleteConfirmTitle = "Delete file?"
    override val deleteConfirmMessage: (String) -> String = { "Permanently delete \"$it\" from your device?" }
    override val deleteAudioLabel = "Move to Trash"
    override val trashBinTitle = "Trash Bin"
    override val trashBinSubtitle = "Items stay here for 30 days before permanent deletion"
    override val moveToTrashLabel = "Move to Trash"
    override val movedToTrashToast: (Int) -> String = {
        if (it <= 1) "Moved to Trash (auto-deletes in 30 days)" else "$it items moved to Trash (30 days)"
    }
    override val restoredFromTrashToast = "Restored from Trash"
    override val permanentlyDeletedToast = "Permanently deleted"
    override val restoreLabel = "Restore"
    override val deletePermanentlyLabel = "Delete permanently"
    override val emptyTrashLabel = "Empty Trash"
    override val emptyTrashConfirmTitle = "Empty Trash Bin?"
    override val emptyTrashConfirmMessage = "All items in Trash Bin will be permanently deleted and cannot be recovered."
    override val trashEmptyTitle = "Trash Bin is empty"
    override val trashEmptySubtitle = "Deleted audio and video stay here for 30 days"
    override val trashDaysLeft: (Int) -> String = { if (it <= 1) "1 day left" else "$it days left" }
    override val trashFilterAll = "All"
    override val trashCountLabel: (Int) -> String = { if (it == 1) "1 item" else "$it items" }
    override val searchLyricsOnline = "Search lyrics online"
    override val lyricsSearchTitle = "Search lyrics"
    override val lyricsSearchHint = "Song title or artist..."
    override val lyricsSearchOffline = "No internet connection. Connect to search LRCLIB online."
    override val lyricsSearchEmpty = "No matching lyrics found. Try editing the title or artist."
    override val lyricsUseThis = "Use"
    override val lyricsResumeSync = "Resume sync"
    override val lyricsSyncedBadge = "Synced"
    override val lyricsPlainBadge = "Plain"
    override val lyricsAutoPreamp: (String) -> String = { "Auto Preamp: $it" }
    override val lyricsSavedOnlineToast = "Lyrics saved for offline use"
    override val themeColorLabel = "Color"
    override val wallpapersAll = "All images"
    override val wallpapersNature = "Nature"
    override val wallpapersSpace = "Space"
    override val wallpapersCars = "Cars"
    override val wallpapersAbstract = "Abstract"
    override val customWallpaperLabel = "Custom"
    override val albumPlayAll = "Play album"
    override val albumShuffle = "Shuffle album"
    override val albumAddToQueue = "Add to queue"
    override val albumOpen = "Open album"
    override val autoEqLabel = "Auto EQ per Device"
    override val autoEqSubtitle = "Auto-saves EQ separately for Speaker, Bluetooth & Wired"
    override val crossfadeLabel = "Crossfade"
    override val crossfadeGapless = "Gapless"
    override val crossfadeManualSkipLabel = "Crossfade on manual skip"
    override val crossfadeTriggerNow = "Crossfade to next"
    override val adaptiveBufferLabel = "Adaptive Battery Buffer"
    override val adaptiveBufferLowLatency = "Low Latency • 35–75 ms"
    override val adaptiveBufferBatterySaver = "Battery Saver • 180–250 ms"
    override val lyricsOffsetLabel = "Sync"
    override val lyricsOffsetResetHint = "Reset sync offset"
    override val sleepFadeNote = "10s smooth fade-out before pausing"
    override val sleepShakeExtendLabel = "Shake to extend (+5 min)"
    override val sleepShakeExtendSubtitle = "Active only while sleep timer is running"
    override val outputChannelSectionTitle = "Output & Channel"
    override val stereoBalanceLabel = "L / R Stereo Balance"
    override val monoAudioLabel = "Mono Audio"
    override val monoAudioSubtitle = "Combine left & right into a single channel"
    override val skipSilenceLabel = "Skip Silence"
    override val skipSilenceSubtitle = "Automatically trim quiet pauses in podcasts"
    override val loudnessNormLabel = "Loudness Normalization"
    override val loudnessNormSubtitle = "Smoothly balance quiet & loud tracks"
    override val bookmarksTitle = "Bookmarks"
    override val bookmarkAddHint = "Optional note (e.g. Chorus, Chapter 2)"
    override val bookmarkAddAction = "Save bookmark"
    override val bookmarkEmptyTitle = "No bookmarks yet"
    override val bookmarkEmptySubtitle = "Save moments to jump back anytime"
    override val bookmarkLongTrackBadge = "Auto-resume enabled (>10 min)"
    override val libraryFiltersTitle = "Library Cleanup"
    override val minDurationLabel = "Minimum Audio Duration"
    override val minDurationOff = "Off"
    override val excludedFoldersTitle = "Excluded Folders"
    override val excludedFoldersEmpty = "No audio folders scanned yet"
    override val hiddenTracksCountLabel: (Int) -> String = { count -> "$count hidden" }
    override val rescanNowLabel = "Rescan"
    override val nativePipLabel = "Picture-in-Picture"
    override val pipNotSupportedMsg = "Picture-in-Picture is not supported on this device"
    override val playAsAudioLabel = "Play as Audio"
    override val switchedToAudioMsg = "Playing in background audio mode"
}

object BanglaStrings : AppStrings {
    override val appName = "SurWave"
    override val greetingMorning = "সুপ্রভাত"
    override val greetingAfternoon = "শুভ অপরাহ্ণ"
    override val greetingEvening = "শুভ সন্ধ্যা"
    override val navHome = "হোম"
    override val navLibrary = "লাইব্রেরি"
    override val navSearch = "সার্চ"
    override val featuredTitle = "ফিচার্ড অ্যালবাম"
    override val recentlyPlayed = "সম্প্রতি শোনা"
    override val mostPlayed = "বেশি শোনা"
    override val withLyrics = "লিরিক্সসহ গান"
    override val likedSongs = "পছন্দের গান"
    override val quickPicks = "স্টুডিও কালেকশন"
    override val demoStudioBadge = "ডেমো"
    override val localAudioBadge = "ফোনের গান"
    override val scanBannerTitle = "ফোনের সব গান আনুন"
    override val scanBannerSubtitle = "MP3, FLAC, WAV, MIDI, AC3, AAC, M4A সহ সব অডিও খুঁজে পেতে অনুমতি দিন।"
    override val scanAction = "স্ক্যান"
    override val dismissAction = "পরে"
    override val favorites = "পছন্দের তালিকা"
    override val equalizer = "ইকুয়ালাইজার"
    override val sleepTimer = "স্লিপ টাইমার"
    override val playlists = "প্লেলিস্ট"
    override val tabVideos = "ভিডিও"
    override val tabSongs = "গান"
    override val tabAlbums = "অ্যালবাম"
    override val tabArtists = "শিল্পী"
    override val tabFolders = "ফোল্ডার"
    override val tabPlaylists = "প্লেলিস্ট"
    override val songsCount: (Int) -> String = { "$it টি গান" }
    override val albumsCount: (Int) -> String = { "$it টি অ্যালবাম" }
    override val artistsCount: (Int) -> String = { "$it জন শিল্পী" }
    override val videosCount: (Int) -> String = { "$it টি ভিডিও" }
    override val playAll = "সব চালান"
    override val shuffleAll = "শাফল করে চালান"
    override val sortTitle = "নাম"
    override val sortArtist = "শিল্পী"
    override val sortDuration = "সময়"
    override val sortRecent = "সাম্প্রতিক"
    override val sortNewest = "নতুন"
    override val sortMostPlayed = "বেশি শোনা"
    override val sortAZ = "অ থেকে ঔ"
    override val sortMostCount = "বেশি গান"
    override val albumsSortTitle = "অ্যালবাম সাজান"
    override val artistsSortTitle = "শিল্পী সাজান"
    override val newPlaylist = "নতুন প্লেলিস্ট"
    override val renamePlaylist = "নাম বদলান"
    override val deletePlaylist = "প্লেলিস্ট মুছুন"
    override val playlistNameHint = "রাতের পছন্দের গান..."
    override val create = "তৈরি করুন"
    override val save = "সেভ করুন"
    override val cancel = "বাতিল"
    override val clear = "মুছুন"
    override val delete = "ডিলিট"
    override val addToPlaylist = "প্লেলিস্টে যোগ করুন"
    override val removeFromPlaylist = "প্লেলিস্ট থেকে সরান"
    override val playNext = "পরের গান হিসেবে চালান"
    override val addToQueue = "কিউতে যোগ করুন"
    override val clearQueueTitle = "কিউ খালি করুন"
    override val clearQueueMessage = "আপনি কি বর্তমান প্লে কিউ পরিষ্কার করতে চান?"
    override val searchHint = "গান, শিল্পী, অ্যালবাম বা ফোল্ডার খুঁজুন..."
    override val recentSearches = "সাম্প্রতিক সার্চ"
    override val clearAll = "মুছুন"
    override val noResultsTitle = "কিছু খুঁজে পাওয়া যায়নি"
    override val noResultsSubtitle = "অন্য নাম, শিল্পী বা ফোল্ডার লিখে চেষ্টা করুন।"
    override val emptyFavoritesTitle = "কোনো পছন্দের গান নেই"
    override val emptyFavoritesSubtitle = "যেকোনো গানের হার্ট আইকনে ট্যাপ করে এখানে রাখুন।"
    override val emptyPlaylistTitle = "প্লেলিস্টটি খালি"
    override val emptyPlaylistSubtitle = "গানের মেনু আইকনে ট্যাপ করে এখানে যোগ করুন।"
    override val emptyLibraryTitle = "গানের জন্য প্রস্তুত"
    override val emptyLibrarySubtitle = "ফোনের ফোল্ডার স্ক্যান করুন অথবা ডেমো গান শুনুন।"
    override val nowPlaying = "সঙ্গীত"
    override val lyricsTab = "লিরিক্স"
    override val queueTab = "কিউ"
    override val upNext = "পরবর্তী গান"
    override val noLyricsTitle = "কোনো সিঙ্ক লিরিক্স নেই"
    override val noLyricsSubtitle = ".lrc ফাইল ইমপোর্ট করুন অথবা নিজে সিঙ্ক লিরিক্স বানান।"
    override val importLrc = ".LRC আনুন"
    override val editLyrics = "LRC স্টুডিও"
    override val exportLrc = ".LRC সেভ"
    override val lyricsSimpleMode = "সাধারণ"
    override val lyricsSyncedMode = "সিঙ্কড"
    override val tapStampHint = "গান চলাকালীন স্টপওয়াচে চাপ দিলে বর্তমান সময় বসে যাবে"
    override val addLine = "লাইন যোগ"
    override val abRepeat = "A-B"
    override val abSetA = "A সেট"
    override val abSetB = "B সেট"
    override val abClear = "A-B বন্ধ"
    override val lyricsEditorHint = "[00:04.20] আপনার গানের লাইন লিখুন..."
    override val eqTitle = "ইকুয়ালাইজার"
    override val eqSubtitle = "১০-ব্যান্ড হাই-রেজ DSP ও বাস কন্ট্রোল"
    override val bassBoost = "বাস বুস্ট"
    override val virtualizer = "৩ডি সারাউন্ড"
    override val eqHardwareNote = "ডিভাইসের DSP অনুযায়ী নিখুঁতভাবে সমন্বয় ও সংরক্ষিত হবে।"
    override val timerTitle = "স্লিপ টাইমার"
    override val timerSubtitle = "সময় শেষে ভলিউম কমিয়ে গান বন্ধ হবে"
    override val timerOff = "বন্ধ"
    override val timerEndOfTrack = "এই গান শেষে থামবে"
    override val timerMinutes: (Int) -> String = { "$it মিনিট" }
    override val timerActiveRemaining: (String) -> String = { "$it পর থামবে" }
    override val timerEndTrackActive = "এই গান শেষে বন্ধ হবে"
    override val timerCancel = "বন্ধ করুন"
    override val timerStart = "টাইমার চালু করুন"
    override val settingsTitle = "সেটিংস"
    override val languageLabel = "ভাষা"
    override val themeModeLabel = "দেখতে কেমন হবে"
    override val themeTitle = "থিম"
    override val darkMode = "ডার্ক"
    override val lightMode = "লাইট"
    override val systemMode = "সিস্টেম"
    override val followSystem = "ফোনের থিম অনুসরণ করবে"
    override val densitySmall = "ছোট"
    override val densityMedium = "মাঝারি"
    override val densityBig = "বড়"
    override val customBackground = "নিজের ব্যাকগ্রাউন্ড ছবি"
    override val resetBackground = "রিসেট"
    override val playtimeLabel = "শোনার সময়"
    override val backupRestoreLabel = "ব্যাকআপ ও রিস্টোর"
    override val backupExport = "ব্যাকআপ সেভ করুন (.JSON)"
    override val backupImport = "ব্যাকআপ ফিরিয়ে আনুন"
    override val backupSuccess = "ব্যাকআপ ফাইল সেভ হয়েছে!"
    override val restoreSuccess = "ব্যাকআপ সফলভাবে ফিরে এসেছে!"
    override val restoreError = "ব্যাকআপ ফাইল পড়া যায়নি"
    override val hiddenFilesLabel = "লুকানো ফাইল"
    override val hiddenFilesCount: (Int) -> String = { "$it টি ফাইল" }
    override val viewHiddenFiles = "লুকানো গান দেখুন"
    override val hideTrack = "লুকিয়ে রাখুন"
    override val unhideTrack = "ফিরিয়ে আনুন"
    override val unhideAll = "সব ফিরিয়ে আনুন"
    override val trackHiddenToast = "গানটি লাইব্রেরি থেকে লুকানো হয়েছে"
    override val trackUnhiddenToast = "গানটি আবার লাইব্রেরিতে ফিরেছে"
    override val noHiddenTitle = "কোনো লুকানো গান নেই"
    override val noHiddenSubtitle = "লুকিয়ে রাখা গানগুলো এখানে দেখা যাবে ও ফেরত আনা যাবে।"
    override val playbackSettingsLabel = "প্লেব্যাক সেটিংস"
    override val hiResOutputLabel = "হাই-রেজোলিউশন ফ্লোট অডিও"
    override val hiResOutputSubtitle = "সাপোর্ট থাকলে ৩২-বিট ফ্লোট PCM আউটপুট ব্যবহার করবে"
    override val musicVisualizerLabel = "মিউজিক ভিজ্যুয়ালাইজার"
    override val notificationSettingsLabel = "নোটিফিকেশন সেটিংস"
    override val notificationSettingsSubtitle = "লক স্ক্রিন ও নোটিফিকেশন কন্ট্রোল (আগের, প্লে, পরের, বন্ধ)"
    override val livePlaybackTitle = "লাইভ প্লেব্যাক ও আইল্যান্ড স্ট্যাটাস"
    override val livePlaybackTierAndroid16 = "Android 16 Live Updates চালু আছে"
    override val livePlaybackTierOemStandard = "স্ট্যান্ডার্ড MediaSession (OEM সাপোর্টেড)"
    override val livePlaybackTierStandard = "স্ট্যান্ডার্ড Media3 নোটিফিকেশন"
    override val livePlaybackNotifOn = "নোটিফিকেশন: চালু"
    override val livePlaybackNotifOff = "নোটিফিকেশন: বন্ধ"
    override val livePlaybackPromotedOn = "প্রোমোটেড Live Updates: চালু"
    override val livePlaybackPromotedOff = "প্রোমোটেড Live Updates: সিস্টেম সেটিংসে বন্ধ"
    override val livePlaybackVivoNote = "Vivo OriginOS-এর Origin Island পিল অ্যানিমেশন OS হোয়াইটলিস্ট নির্ভর। SurWave কেবল অফিসিয়াল MediaSession ও MediaStyle API ব্যবহার করে।"
    override val livePlaybackOemNote = "অফিসিয়াল Android MediaSession ও MediaStyle API ব্যবহৃত হচ্ছে। আইল্যান্ড/ক্যাপসুল প্রদর্শন আপনার ফোনের OS সাপোর্টের ওপর নির্ভরশীল।"
    override val livePlaybackGlassStyleNote = "নোটিফিকেশনে rounded translucent কভার ও অ্যালবাম আর্ট অনুযায়ী ডাইনামিক কালার পাঠানো হয়। লক স্ক্রিনের চূড়ান্ত ব্লার ও শেপ আপনার ফোনের SystemUI নির্ধারণ করে।"
    override val notificationStyleLabel = "নোটিফিকেশন স্টাইল"
    override val notificationStyleLiquidCrystal = "Liquid Crystal"
    override val notificationStyleSystemMedia = "System Media"
    override val notificationStyleHint = "System Media (ডিফল্ট) মোডে প্রথম ভার্সনের মতো নেটিভ Android প্লেয়ার ও ৫টি বাটন দেখা যাবে। চাইলে যেকোনো সময় Liquid Crystal কাস্টম কার্ডে সুইচ করুন।"
    override val livePlaybackOpenSettings = "নোটিফিকেশন সেটিংস খুলুন"
    override val aboutLabel = "অ্যাপ সম্পর্কে"
    override val stopOnCloseLabel = "অ্যাপ বন্ধ করলে গান থামবে"
    override val stopOnCloseSubtitle = "রিসেন্ট থেকে অ্যাপ সরালে সাথে সাথে গান বন্ধ হবে"
    override val glowIntensityLabel = "অ্যালবাম কালার আভা"
    override val glowIntensitySubtitle = "প্লেয়ারের পেছনে হালকা অ্যালবাম রঙের আভা"
    override val rescanLibrary = "ফোনের গান আবার স্ক্যান করুন"
    override val rescanDone: (Int) -> String = { "আপডেট হয়েছে • $it টি ফোনের গান" }
    override val audioSourceLabel = "লাইব্রেরি তথ্য"
    override val localSongsFound: (Int, Int) -> String = { local, demo -> "$local টি ফোনের গান • $demo টি ডেমো" }
    override val back = "ফিরে যান"
    override val stop = "বন্ধ করুন"
    override val addedToPlaylist: (String) -> String = { "$it-এ যোগ হয়েছে" }
    override val addedToQueue = "কিউতে যোগ হয়েছে"
    override val lyricsSaved = "সিঙ্ক লিরিক্স সেভ হয়েছে"
    override val lrcExported = ".LRC ফাইল সেভ হয়েছে"
    override val setAsRingtone = "রিংটোন হিসেবে সেট করুন"
    override val ringtoneSetSuccess = "অফলাইনে রিংটোন সেট হয়েছে!"
    override val ringtonePermissionHint = "রিংটোন সেট করতে Modify System Settings অনুমতি দিন"
    override val ringtoneError = "এই ফোনে রিংটোন সেট করা যায়নি"
    override val editTags = "ট্যাগ ও কভার এডিট"
    override val tagEditorTitle = "ট্যাগ এডিট"
    override val editingMultipleSongs: (Int) -> String = { "$it টি গানের ট্যাগ এডিট হচ্ছে" }
    override val tagTitleLabel = "নাম"
    override val tagAlbumLabel = "অ্যালবাম"
    override val tagArtistLabel = "শিল্পী"
    override val tagAlbumArtistLabel = "অ্যালবাম শিল্পী"
    override val tagGenreLabel = "ধরন"
    override val filePathLabel = "ফাইলের ঠিকানা"
    override val changeCover = "ছবি বদলান"
    override val tagsSaved = "পরিবর্তনগুলো স্থায়ীভাবে সেভ হয়েছে"
    override val tagBatchNote = "যে ঘর খালি রাখবেন তার আগের তথ্য বদলাবে না।"
    override val multiSelect = "মাল্টি-সিলেক্ট"
    override val selectedCount: (Int) -> String = { "$it টি নির্বাচিত" }
    override val selectAll = "সব নিন"
    override val deselectAll = "বাদ দিন"
    override val selectInBetween = "মাঝের সব"
    override val invertSelection = "উল্টে দিন"
    override val options = "অপশন"
    override val advancedShuffle = "অ্যাডভান্সড শাফল"
    override val addFavoritesBatch = "পছন্দে যোগ"
    override val removeFavoritesBatch = "পছন্দ থেকে বাদ"
    override val share = "শেয়ার"
    override val landscapeMode = "ভিনাইল ভিউ"
    override val openVideo = "ভিডিও খুলুন"
    override val addVideo = "ভিডিও যোগ"
    override val videosSubtitle = "MP4, 3GP, WEBM, MOV, MKV সহ সব ভিডিও"
    override val emptyVideosTitle = "কোনো ভিডিও নেই"
    override val emptyVideosSubtitle = "ভিডিও চালাতে 'ভিডিও যোগ' বাটনে চাপুন।"
    override val supportedFormatsNote = "অডিও: MP3, MIDI, WAV, FLAC, AC3, AAC, M4A, OGG, OPUS"
    override val playbackModeOrder = "ক্রমানুসার"
    override val playbackModeLoopAll = "সব লুপ"
    override val playbackModeLoopOne = "একটি লুপ"
    override val playbackSpeed = "গতি"
    override val internalStorage = "ইন্টারনাল স্টোরেজ"
    override val lyricsBadge = "LYRICS"
    override val welcomeLabel = "স্বাগতম,"
    override val listenerName = "সঙ্গীত প্রেমী"
    override val historyLabel = "সাম্প্রতিক"
    override val lastAddedLabel = "নতুন যোগ"
    override val suggestionsLabel = "সাজেশন"
    override val newMusicMixLabel = "নতুন\nমিউজিক\nমিক্স"
    override val topArtistsLabel = "সেরা শিল্পী"
    override val topAlbumsLabel = "সেরা অ্যালবাম"
    override val recentArtistsLabel = "সাম্প্রতিক শিল্পী"
    override val recentAlbumsLabel = "সাম্প্রতিক অ্যালবাম"
    override val addSongsToPlaylist = "গান যোগ করুন"
    override val addSongsDone: (Int) -> String = { "আপডেট হয়েছে • $it টি গান" }
    override val smartPlaylistsLabel = "স্মার্ট কালেকশন"
    override val myPlaylistsLabel = "আপনার প্লেলিস্ট"
    override val navPlaylists = "প্লেলিস্ট"
    override val customThemeNote = "যেকোনো রঙে ট্যাপ করে পুরো অ্যাপের রঙ বদলান"
    override val editNameTitle = "আপনার নাম"
    override val userNameHint = "আপনার নাম লিখুন"
    override val nameSavedToast = "নাম সেভ হয়েছে!"
    override val wallpaperLabel = "ওয়ালপেপার"
    override val spotlightLabel = "স্পটলাইট"
    override val opacityLabel = "অপাসিটি"
    override val openNotificationSettings = "নোটিফিকেশন সেটিংস খুলুন"
    override val changePhotoLabel = "ছবি পরিবর্তন"
    override val removePhotoLabel = "ছবি সরান"
    override val editTopArtists = "সেরা শিল্পী এডিট"
    override val editTopAlbums = "সেরা অ্যালবাম এডিট"
    override val resetAutoOrder = "অটো রিসেট"
    override val pinnedCount: (Int) -> String = { if (it == 0) "অটো ক্রম চালু আছে" else "$it টি পিন করা" }
    override val topSectionEditHint = "ট্যাপ করে পছন্দেরগুলো উপরে পিন করুন বা তীর দিয়ে ক্রম বদলান।"
    override val scanAudioVideoLabel = "অডিও ও ভিডিও স্ক্যান"
    override val scanAudioVideoSubtitle = "ফোনের সব গান রিফ্রেশ করুন অথবা ভিডিও যোগ করুন"
    override val importVideosLabel = "ভিডিও আনুন"
    override val scanAudioOnlyLabel = "অডিও স্ক্যান"
    override val videosImportedToast: (Int) -> String = { "$it টি ভিডিও যোগ হয়েছে" }
    override val pullToRefreshHint = "রিফ্রেশ করতে নিচে টানুন"
    override val lyricsImportedToast: (Int) -> String = { "লিরিক্স এসেছে • $it লাইন" }
    override val lyricsImportError = "এই ফাইল থেকে লিরিক্স পড়া যায়নি"
    override val seekIntervalLabel = "ডাবল-ট্যাপ স্কিপ"
    override val videoTracksLabel = "অডিও ও সাবটাইটেল"
    override val audioTrackLabel = "অডিও ট্র্যাক"
    override val subtitleTrackLabel = "সাবটাইটেল"
    override val subtitlesOff = "বন্ধ"
    override val loadSubtitleFile = "সাবটাইটেল ফাইল আনুন (.SRT / .VTT / .ASS)"
    override val subtitleLoadedToast = "সাবটাইটেল লোড হয়েছে"
    override val subtitleLoadError = "সাবটাইটেল ফাইল লোড করা যায়নি"
    override val screenLockedLabel = "লক"
    override val tapToUnlock = "আনলক করতে ট্যাপ করুন"
    override val holdSpeed2x = "২x গতি"
    override val aspectFit = "ফিট"
    override val aspectFill = "ফিল"
    override val aspectZoom = "জুম"
    override val videoSettingsLabel = "ভিডিও সেটিংস"
    override val brightnessLabel = "উজ্জ্বলতা"
    override val volumeLabel = "ভলিউম"
    override val videoVolumeSystemBlocked = "ফোনের সিস্টেম/DND সেটিংস এখন সাউন্ড পরিবর্তনে বাধা দিচ্ছে"
    override val eqCustom = "কাস্টম"
    override val eqBassBooster = "বাস বুস্টার"
    override val eqVocalBooster = "ভোকাল বুস্টার"
    override val eqTrebleBooster = "ট্রেবল বুস্টার"
    override val scanVideosLabel = "ভিডিও স্ক্যান"
    override val scanVideosSubtitle = "একটি ফোল্ডার বাছাই করে ভেতরের সব ভিডিও স্ক্যান করুন"
    override val videoScanDone: (Int) -> String = { "$it টি নতুন ভিডিও পাওয়া গেছে" }
    override val noNewVideosFound = "এই ফোল্ডারে নতুন কোনো ভিডিও পাওয়া যায়নি"
    override val videoFoldersCount: (Int) -> String = { "$it টি ফোল্ডার সংরক্ষিত" }
    override val aspectCrop = "ক্রপ"
    override val aspectStretch = "স্ট্রেচ"
    override val aspect16x9 = "16:9"
    override val aspect4x3 = "4:3"
    override val aspectOriginal = "অরিজিনাল"
    override val screenScalingLabel = "স্ক্রিন স্কেলিং"
    override val abRepeatLabel = "A-B রিপিট"
    override val abSetPointA = "পয়েন্ট A সেট করুন"
    override val abSetPointB = "পয়েন্ট B সেট করুন"
    override val abClearLabel = "A-B মুছে ফেলুন"
    override val floatingWindowLabel = "ফ্লোটিং উইন্ডো"
    override val overlayPermissionTitle = "ফ্লোটিং উইন্ডো অনুমতি"
    override val overlayPermissionMessage = "অন্য অ্যাপ ব্যবহার করার সময় ছোট উইন্ডোতে ভিডিও চালাতে \"Display over other apps\" অনুমতি দিন।"
    override val grantPermissionLabel = "অনুমতি দিন"
    override val moreOptionsLabel = "আরো অপশন"
    override val videoInfoLabel = "ভিডিও তথ্য"
    override val loopVideoLabel = "ভিডিও লুপ"
    override val resetResumeLabel = "শুরু থেকে চালান"
    override val resumeResetToast = "শুরু থেকে চালু হয়েছে"
    override val previousVideoLabel = "আগের ভিডিও"
    override val nextVideoLabel = "পরের ভিডিও"
    override val resolutionLabel = "রেজোলিউশন"
    override val bitrateLabel = "বিটরেট"
    override val fileSizeLabel = "ফাইলের আকার"
    override val formatLabel = "ফরম্যাট"
    override val fullscreenLabel = "ফুলস্ক্রিন"
    override val orientationLabel = "রোটেট"
    override val closeLabel = "বন্ধ করুন"
    override val allowAllVideosTitle = "সব ভিডিও দেখার অনুমতি দিন"
    override val allowAllVideosSubtitle = "সবচেয়ে ভালো অভিজ্ঞতার জন্য সব ফটো ও ভিডিও অ্যাক্সেসের অনুমতি দিন"
    override val allowAllButtonLabel = "সব অনুমতি দিন"
    override val limitedAccessBannerText = "শুধু নির্বাচিত ভিডিওগুলো দেখাচ্ছে"
    override val manageAccessLabel = "পরিবর্তন"
    override val viewHiddenFilesLabel = "লুকানো ফাইল দেখুন"
    override val videoNotFoundTitle = "ভিডিও পাওয়া যায়নি?"
    override val browseVideoFoldersLabel = "ভিডিও ফোল্ডার দেখুন"
    override val pickFolderManuallyLabel = "ম্যানুয়ালি ফোল্ডার বাছাই"
    override val allVideosChipLabel = "সব ভিডিও"
    override val videoFoldersSheetTitle = "ভিডিও ফোল্ডারসমূহ"
    override val deletedToast = "ডিভাইস থেকে ডিলিট হয়েছে"
    override val deleteFailedToast = "ফাইলটি ডিলিট করা যায়নি"
    override val deleteConfirmTitle = "ফাইলটি ডিলিট করবেন?"
    override val deleteConfirmMessage: (String) -> String = { "\"$it\" আপনার মোবাইল থেকে স্থায়ীভাবে ডিলিট করতে চান?" }
    override val deleteAudioLabel = "ট্র্যাশ বিনে পাঠান"
    override val trashBinTitle = "ট্র্যাশ বিন"
    override val trashBinSubtitle = "ফাইলগুলো ৩০ দিন পর অটো পারমানেন্টলি ডিলিট হবে"
    override val moveToTrashLabel = "ট্র্যাশ বিনে পাঠান"
    override val movedToTrashToast: (Int) -> String = {
        if (it <= 1) "ট্র্যাশ বিনে পাঠানো হয়েছে (৩০ দিন)" else "$it টি ফাইল ট্র্যাশ বিনে পাঠানো হয়েছে"
    }
    override val restoredFromTrashToast = "ট্র্যাশ বিন থেকে রিস্টোর হয়েছে"
    override val permanentlyDeletedToast = "স্থায়ীভাবে ডিলিট হয়েছে"
    override val restoreLabel = "রিস্টোর"
    override val deletePermanentlyLabel = "পারমানেন্ট ডিলিট"
    override val emptyTrashLabel = "সব খালি করুন"
    override val emptyTrashConfirmTitle = "ট্র্যাশ বিন খালি করবেন?"
    override val emptyTrashConfirmMessage = "ট্র্যাশ বিনে থাকা সব ফাইল স্থায়ীভাবে ডিলিট হয়ে যাবে এবং আর ফেরত পাওয়া যাবে না।"
    override val trashEmptyTitle = "ট্র্যাশ বিন খালি"
    override val trashEmptySubtitle = "ডিলিট করা অডিও ও ভিডিও ৩০ দিন এখানে জমা থাকবে"
    override val trashDaysLeft: (Int) -> String = { "$it দিন বাকি" }
    override val trashFilterAll = "সব"
    override val trashCountLabel: (Int) -> String = { "$it টি আইটেম" }
    override val searchLyricsOnline = "অনলাইনে লিরিক্স খুঁজুন"
    override val lyricsSearchTitle = "লিরিক্স সার্চ"
    override val lyricsSearchHint = "গানের নাম বা শিল্পী..."
    override val lyricsSearchOffline = "ইন্টারনেট সংযোগ নেই। LRCLIB থেকে খুঁজতে নেট চালু করুন।"
    override val lyricsSearchEmpty = "কোনো লিরিক্স পাওয়া যায়নি। নাম বা শিল্পী বদলে চেষ্টা করুন।"
    override val lyricsUseThis = "ব্যবহার করুন"
    override val lyricsResumeSync = "সিঙ্কে ফিরুন"
    override val lyricsSyncedBadge = "সিঙ্কড"
    override val lyricsPlainBadge = "সাধারণ"
    override val lyricsAutoPreamp: (String) -> String = { "অটো প্রি-অ্যাম্প: $it" }
    override val lyricsSavedOnlineToast = "লিরিক্স অফলাইনের জন্য সেভ হয়েছে"
    override val themeColorLabel = "রং"
    override val wallpapersAll = "সব ছবি"
    override val wallpapersNature = "প্রকৃতি"
    override val wallpapersSpace = "মহাকাশ"
    override val wallpapersCars = "গাড়ি"
    override val wallpapersAbstract = "অ্যাবস্ট্রাক্ট"
    override val customWallpaperLabel = "কাস্টম"
    override val albumPlayAll = "অ্যালবাম চালান"
    override val albumShuffle = "শাফল চালান"
    override val albumAddToQueue = "কিউতে যোগ করুন"
    override val albumOpen = "অ্যালবাম খুলুন"
    override val autoEqLabel = "ডিভাইস অনুযায়ী অটো EQ"
    override val autoEqSubtitle = "স্পিকার, ব্লুটুথ ও ওয়্যার্ড হেডফোনের EQ আলাদাভাবে সেভ থাকবে"
    override val crossfadeLabel = "ক্রসফেড"
    override val crossfadeGapless = "গ্যাপলেস"
    override val crossfadeManualSkipLabel = "ম্যানুয়াল স্কিপেও ক্রসফেড"
    override val crossfadeTriggerNow = "ক্রসফেড করে পরের গান"
    override val adaptiveBufferLabel = "অ্যাডাপ্টিভ ব্যাটারি বাফার"
    override val adaptiveBufferLowLatency = "লো ল্যাটেন্সি • 35–75 ms"
    override val adaptiveBufferBatterySaver = "ব্যাটারি সেভার • 180–250 ms"
    override val lyricsOffsetLabel = "সিঙ্ক"
    override val lyricsOffsetResetHint = "সিঙ্ক অফসেট রিসেট"
    override val sleepFadeNote = "বন্ধ হওয়ার আগে ১০ সেকেন্ড ধরে সাউন্ড ধীরে কমবে"
    override val sleepShakeExtendLabel = "ঝাঁকালে +৫ মিনিট বাড়বে"
    override val sleepShakeExtendSubtitle = "শুধুমাত্র স্লিপ টাইমার চালু থাকলে কাজ করবে"
    override val outputChannelSectionTitle = "আউটপুট ও চ্যানেল"
    override val stereoBalanceLabel = "L / R স্টেরিও ব্যালেন্স"
    override val monoAudioLabel = "মনো অডিও"
    override val monoAudioSubtitle = "বাম ও ডান চ্যানেল একসাথে করে শোনান"
    override val skipSilenceLabel = "সাইলেন্স স্কিপ"
    override val skipSilenceSubtitle = "পডকাস্টের নীরব অংশ নিজে থেকেই বাদ দিন"
    override val loudnessNormLabel = "লাউডনেস নর্মালাইজেশন"
    override val loudnessNormSubtitle = "আস্তে ও জোরে গানগুলোর ভলিউম সমান রাখুন"
    override val bookmarksTitle = "বুকমার্কস"
    override val bookmarkAddHint = "নোট লিখুন (ঐচ্ছিক)"
    override val bookmarkAddAction = "বুকমার্ক সেভ করুন"
    override val bookmarkEmptyTitle = "এখনো কোনো বুকমার্ক নেই"
    override val bookmarkEmptySubtitle = "প্রিয় মুহূর্ত সেভ করে রাখুন যাতে পরে সহজেই ফিরতে পারেন"
    override val bookmarkLongTrackBadge = "অটো-রিজিউম চালু (>১০ মিনিট)"
    override val libraryFiltersTitle = "লাইব্রেরি ক্লিনআপ"
    override val minDurationLabel = "সর্বনিম্ন অডিও সময়কাল"
    override val minDurationOff = "বন্ধ"
    override val excludedFoldersTitle = "বাদ দেওয়া ফোল্ডার"
    override val excludedFoldersEmpty = "এখনো কোনো অডিও ফোল্ডার স্ক্যান হয়নি"
    override val hiddenTracksCountLabel: (Int) -> String = { count -> "$count টি লুকানো" }
    override val rescanNowLabel = "রিস্ক্যান"
    override val nativePipLabel = "পিকচার-ইন-পিকচার"
    override val pipNotSupportedMsg = "এই ডিভাইসে Picture-in-Picture সাপোর্ট নেই"
    override val playAsAudioLabel = "অডিও হিসেবে চালান"
    override val switchedToAudioMsg = "ব্যাকগ্রাউন্ড অডিও মোডে চালু হয়েছে"
}

fun stringsFor(language: AppLanguage): AppStrings =
    if (language == AppLanguage.BANGLA) BanglaStrings else EnglishStrings
