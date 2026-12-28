# 阶段 4 不开启混淆；保留 OkHttp 与 org.json 相关名字，避免 release 包出问题。
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class com.datong.huolong.** { *; }