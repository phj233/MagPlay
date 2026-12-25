# 保留 JNI 原生桥接类、TLS 证书校验器与序列化模型，防止 R8 混淆导致反射/符号失效
-keep class top.phj233.magplay.engine.NativeRqbit { *; }
-keep class org.rustls.platformverifier.** { *; }
-keepattributes *Annotation*, Signature
-keepclassmembers class top.phj233.magplay.model.** { *; }
-keepclassmembers class top.phj233.magplay.engine.** { *; }
