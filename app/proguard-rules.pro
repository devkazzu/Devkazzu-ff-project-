# DEVKAZZU GOD PANEL release rules.
# Keep models that are reflected by the framework.
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod, SourceFile, LineNumberTable

# Kotlin metadata for better stack traces.
-dontwarn kotlin.**
-keep class kotlin.Metadata { *; }

# Coroutines are not used, but keep kotlinx harmless.
-dontwarn kotlinx.coroutines.**

# ViewBinding generated classes.
-keep class dev.kazzu.godpanel.databinding.** { *; }

# Overlay service is referenced from the manifest.
-keep public class * extends android.app.Service
