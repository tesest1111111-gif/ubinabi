# Add project specific ProGuard rules here.
-keepattributes *Annotation*
-keep class com.gestureapp.** { *; }
-dontwarn android.accessibilityservice.**

# Optimize: remove debug logs from release builds
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
}
