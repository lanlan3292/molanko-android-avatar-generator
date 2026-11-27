# Keep TextureProcessor
-keep class com.molanko.avatargenerator.processing.** { *; }

# Conscrypt selects platform-specific socket adapters at runtime.
-dontwarn com.android.org.conscrypt.SSLParametersImpl
-dontwarn org.apache.harmony.xnet.provider.jsse.SSLParametersImpl
