# support-design
-dontwarn android.support.design.**
-keep class android.support.design.** { *; }
-keep interface android.support.design.** { *; }
-keep public class android.support.design.R$* { *; }
-ignorewarnings

# support v4
-keep class android.support.v4.** { *; }
-keep interface android.support.v4.** { *; }


# support-v7-appcompat
-keep public class android.support.v7.widget.** { *; }
-keep public class android.support.v7.internal.widget.** { *; }
-keep public class android.support.v7.internal.view.menu.** { *; }

# Glide
-keep public class * implements com.bumptech.glide.module.GlideModule
-keep public class * extends com.bumptech.glide.module.AppGlideModule
-keep public enum com.bumptech.glide.load.ImageHeaderParser$** {
 **[] $VALUES;
 public *;
}

# OkHttp
-keepattributes Signature
-keepattributes *Annotation*
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }
-dontwarn okhttp3.**
-keep class com.vifarmer.ads.lib.** { *; }
-keep class retrofit2.** { *; }
-keep interface retrofit2.** { *; }
-dontwarn retrofit2.**

-keep class * implements dagger.hilt.EntryPoint


-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

-keep class com.google.gson.** { *; }
-dontwarn com.google.gson.**

# Logging interceptor
-keep class okhttp3.internal.** { *; }
-dontwarn okhttp3.internal.**

# KOTLIN & COROUTINES
-keep class kotlin.** { *; }
-dontwarn kotlin.**

-keep class kotlinx.coroutines.** { *; }
-dontwarn kotlinx.coroutines.**

# Called from native code
-keep class com.google.mediapipe.** { *; }
-keep class com.google.protobuf.** { *; }
-keep class com.google.android.filament.** { *; }

# Read and written as JSON
-keep class com.phamthang.base.data.catalog.CatalogDto { *; }
-keep class com.phamthang.base.data.catalog.EffectDto { *; }
-keep class com.phamthang.base.data.catalog.ConfigDto { *; }
-keep class com.phamthang.base.data.catalog.FileDto { *; }
-keep class com.phamthang.base.data.character.CharacterAnswerDto { *; }
-keep class com.phamthang.base.data.character.LibraryDto { *; }
-keep class com.phamthang.base.data.character.CharacterDto { *; }
-keep class com.phamthang.base.data.character.SetDto { *; }

# MediaPipe logger: it reads the call stack, so R8 must not inline it
-keep class com.google.common.flogger.** { *; }