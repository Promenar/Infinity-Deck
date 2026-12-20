# Infinity Voice Android ProGuard / R8 规则
-keepattributes *Annotation*
-keepattributes SourceFile,LineNumberTable

# kotlinx.serialization 生成的序列化器元数据与伴生工厂
-keep class kotlinx.serialization.** { *; }

# 保留栈帧包名与业务异常类名便于诊断
-keeppackagenames com.promenar.infinity,com.promenar.infinity.**
-keepnames class com.promenar.infinity.** extends java.lang.Throwable

# Release 包移除调试日志与裸堆栈打印
-assumenosideeffects class android.util.Log {
    public static int d(java.lang.String, java.lang.String);
    public static int d(java.lang.String, java.lang.String, java.lang.Throwable);
    public static int e(java.lang.String, java.lang.String);
    public static int e(java.lang.String, java.lang.String, java.lang.Throwable);
}
-assumenosideeffects class java.lang.Throwable {
    public void printStackTrace();
    public void printStackTrace(java.io.PrintStream);
    public void printStackTrace(java.io.PrintWriter);
}

# LlamaContext JNI 原生方法符号绑定
-keep,allowshrinking class com.promenar.infinity.data.local.inference.LlamaContext { native <methods>; }
-keep,allowshrinking class com.promenar.infinity.data.local.inference.LlamaContext$Companion { native <methods>; }

# sherpa-onnx JNI 按类名与字段名反射读写离线识别、精修与说话人配置及结果
-keep class com.k2fsa.sherpa.onnx.** { *; }

# 单域局域网同步 Room 数据库及 KSP 生成的构造器/实现类
-keep class com.promenar.infinity.voice.sync.VoiceSyncDatabase* { *; }

# PlatformCapabilitiesRegistry 通过 Class.forName 反射发现的宿主能力提供器
-keep class com.promenar.infinity.platform.HostPlatformCapabilitiesProvider {
    public <init>();
    public com.promenar.infinity.platform.PlatformCapabilities capabilities();
}

# 保留宿主 BuildConfig
-keep class com.promenar.infinity.voice.app.BuildConfig { *; }

# Commons Compress 归档解压的 ZipExtraField 反射无参构造器与可选 Zstd 类抑制
-keepclassmembers,allowobfuscation class org.apache.commons.compress.archivers.zip.** implements org.apache.commons.compress.archivers.zip.ZipExtraField {
    public <init>();
}
-dontwarn com.github.luben.zstd.ZstdInputStream

# pdfbox-android（热词 PDF 提取）与 JmDNS（mDNS 发现）不可达可选绑定单类抑制
-dontwarn com.gemalto.jp2.JP2Decoder
-dontwarn org.slf4j.impl.StaticLoggerBinder
