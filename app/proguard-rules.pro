# Keep router model classes
-keep class com.zterouter.manager.data.model.** { *; }

# Keep OkHttp / Kotlin coroutines warnings quiet if optional deps absent
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
