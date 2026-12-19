# ===== MobileRVC Release keep rules =====

# ONNX Runtime: JNI bridge and all Java-side API classes are reached reflectively
# from native code, so nothing may be renamed, shrunk or optimized away.
-keep class ai.onnxruntime.** { *; }
-keepclassmembers class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**

# App data models. NOTE: this project stores them in `domain`, not `model`,
# so both packages are kept to match the requirement and the real layout.
-keep class com.yueqianxinxu.mobilervc.model.** { *; }
-keep class com.yueqianxinxu.mobilervc.domain.** { *; }
-keepclassmembers class com.yueqianxinxu.mobilervc.domain.** { *; }

# RvcEngine contract and every engine implementation.
-keep interface com.yueqianxinxu.mobilervc.domain.RvcEngine { *; }
-keep class * implements com.yueqianxinxu.mobilervc.domain.RvcEngine { *; }
-keep class com.yueqianxinxu.mobilervc.engine.** { *; }
-keepclassmembers class com.yueqianxinxu.mobilervc.engine.** { *; }

# Persistence / logging helpers used from ViewModel and SharedPreferences.
-keep class com.yueqianxinxu.mobilervc.data.** { *; }
-keep class com.yueqianxinxu.mobilervc.logging.** { *; }

# Kotlin coroutines: continuation/state-machine classes are referenced by
# generated code and the coroutine dispatcher.
-keep class kotlinx.coroutines.** { *; }
-keep class kotlin.coroutines.** { *; }
-keepclassmembers class kotlinx.coroutines.** { *; }
-dontwarn kotlinx.coroutines.**

# Kotlin metadata is needed for suspend functions and default arguments.
-keep class kotlin.Metadata { *; }
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions, EnclosingMethod

# Enum valueOf()/values() are used by ModelCodec and AppPreferences.
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Compose keeps its own consumer rules; these avoid warnings for the
# reflection-based preview/runtime helpers shipped in debug artifacts only.
-dontwarn androidx.compose.**
-dontwarn dev.chrisbanes.haze.**
-dontwarn coil.**