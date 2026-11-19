# LibVLC JNI bindings and native callbacks
-keep class org.videolan.libvlc.** { *; }
-keep class org.videolan.libvlc.util.** { *; }
-keepclasseswithmembers class * {
    native <methods>;
}

# Preserve Kotlin metadata needed by reflection-based libraries.
-keep class kotlin.Metadata { *; }
