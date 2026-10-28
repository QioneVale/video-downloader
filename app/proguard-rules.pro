# 本项目默认不开启混淆。若将来开启 minifyEnabled，请保留以下规则：

# Gson 数据模型（反射序列化）
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.videodownloader.app.data.api.model.** { *; }

# Retrofit
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**

# FFmpeg-Kit
-keep class com.arthenica.ffmpegkit.** { *; }

# Media3 / ExoPlayer
-keep class androidx.media3.** { *; }