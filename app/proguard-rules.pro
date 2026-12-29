# KinoX Release R8 / ProGuard Configuration

# Keep libmpv native JNI bridge & callbacks intact (CRITICAL for release APK playback)
-keep class is.xyz.mpv.** { *; }
-keepclassmembers class is.xyz.mpv.** {
    native <methods>;
    <init>(...);
    public *;
    protected *;
}
-keep class io.github.anilbeesetti.nextlib.mediainfo.** { *; }
-keepclassmembers class io.github.anilbeesetti.nextlib.mediainfo.** {
    native <methods>;
    <init>(...);
}
-keep class com.example.player.KinoXMpvView { *; }
-keepclassmembers class com.example.player.KinoXMpvView {
    public void event*(...);
    protected void initOptions();
    protected void postInitOptions();
    protected void observeProperties();
}
-keep class com.example.player.MpvModelsKt { *; }
-keep class com.example.player.TrackItem { *; }
-keep class com.example.player.MediaStats { *; }
-keep class com.example.player.PlaybackUiState { *; }
-keep class com.example.player.DecoderMode { *; }
-keep class com.example.player.AspectMode { *; }
-keep class com.example.player.LoopMode { *; }
-keep class com.example.player.ResumeMode { *; }
-keep class com.example.player.SortOrder { *; }
-keep class com.example.player.FolderViewSize { *; }
-keep class com.example.player.HomeQuickFilter { *; }
-keep class com.example.player.VideoOrientationMode { *; }
-keep class com.example.player.SubtitleFont { *; }
-keep class com.example.player.SleepTimerAction { *; }
-keep class com.example.data.preferences.PlayerSettings { *; }

# Keep Room database, DAOs, entities & generated implementations
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keepclassmembers class * {
    @androidx.room.* <methods>;
}
-keep class com.example.data.local.** { *; }

# Keep Coil image/video decoder components
-keep class coil.decode.VideoFrameDecoder** { *; }
-keepclassmembers class * implements coil.decode.Decoder$Factory { *; }

# Keep AndroidX Biometric & Vault ContentProvider safe under R8
-keep class androidx.biometric.** { *; }
-keep class com.example.data.vault.VaultContentProvider { *; }
-keep class com.example.data.vault.VaultCtrStreamKt { *; }

# Keep Music PlaybackService, DSP processors, UI, models & enums safe under R8
-keep class com.example.KinoXApp { *; }
-keep class com.example.ui.KinoXViewModel { *; }
-keep class com.example.ui.theme.** { *; }
-keep class com.example.data.preferences.** { *; }
-keep class com.example.utils.VideoThumbCache { *; }
-keep class com.example.utils.VideoThumbnailFetcher** { *; }
-keep class com.example.music.audio.** { *; }
-keep class com.example.music.data.** { *; }
-keep class com.example.music.ui.** { *; }

# Keep AndroidX DataStore Preferences & Lifecycle ViewModels
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    <init>(android.app.Application);
}

# Keep Kotlin Metadata & Coroutines safe under R8
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keep class kotlin.Metadata { *; }

# Strip Android Log.v / Log.d calls in release builds for lean, fast bytecode
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}

# Preserve line numbers safely without leaking source file names
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Ignore benign optional transitive warnings
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.slf4j.**
-dontwarn java.lang.instrument.**
