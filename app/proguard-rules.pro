-keepattributes Signature,InnerClasses,EnclosingMethod
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations

# Retrofit & Moshi
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
-dontwarn javax.annotation.**
-keepclassmembers class * {
    @com.squareup.moshi.Json <fields>;
}

# ExoPlayer 2.18.7
-keep class com.google.android.exoplayer2.** { *; }
-dontwarn com.google.android.exoplayer2.**

# WebView JS Bridge for official YouTube IFrame Player
-keepclassmembers class com.example.player.YouTubeIFrameBridge {
    @android.webkit.JavascriptInterface <methods>;
}
