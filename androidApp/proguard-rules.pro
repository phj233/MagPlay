# 保留 JNI 原生桥接类与序列化模型，防止 R8 混淆导致符号失效
-keep class top.phj233.magplay.engine.NativeRqbit { *; }
-keepattributes *Annotation*, Signature
-keepclassmembers class top.phj233.magplay.model.** { *; }
-keepclassmembers class top.phj233.magplay.engine.** { *; }
