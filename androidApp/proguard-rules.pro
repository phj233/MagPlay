# 保留 JNI 原生桥接类与序列化模型，防止 R8 混淆导致反射/符号失效
-keep class top.phj233.magplay.engine.NativeLibtorrent { *; }
-keepattributes *Annotation*, Signature
-keepclassmembers class top.phj233.magplay.model.** { *; }
-keepclassmembers class top.phj233.magplay.engine.** { *; }
