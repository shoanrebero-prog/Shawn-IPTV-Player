# LibVLC JNI bindings are called from native code by name.
-keep class org.videolan.libvlc.** { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}
-dontwarn org.videolan.libvlc.**
