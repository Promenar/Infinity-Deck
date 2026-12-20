-keep class com.k2fsa.sherpa.onnx.** { *; }
-keepclassmembers,allowobfuscation class org.apache.commons.compress.archivers.zip.** implements org.apache.commons.compress.archivers.zip.ZipExtraField {
    public <init>();
}
-dontwarn com.github.luben.zstd.ZstdInputStream
