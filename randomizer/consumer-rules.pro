# 库对外 API，使用方通过这里调用，不能被混淆
-keep class mio.lock.kill.randomizer.Randomizer { public *; }
-keep class mio.lock.kill.randomizer.Randomizer$* { public *; }
-keep class mio.lock.kill.randomizer.PackageNameValidator { public *; }
-keep class mio.lock.kill.randomizer.RandomNames { public *; }
-keep class mio.lock.kill.randomizer.ApkModifier { public *; }
-keep class mio.lock.kill.randomizer.ApkAuthorityResolver { public *; }
-keep class mio.lock.kill.randomizer.ApkSigner2 { public *; }
-keep class mio.lock.kill.randomizer.SignKeys { public *; }
-keep class mio.lock.kill.randomizer.KeystoreGenerator { public *; }

# 数据类字段要按原样保留，方便使用方按名字访问
-keepclassmembers class mio.lock.kill.randomizer.** {
    public <fields>;
    public <methods>;
}

# ARSCLib 解析 APK 时按名字反射
-keep class com.reandroid.** { *; }
-dontwarn com.reandroid.**

# apksig
-keep class com.android.apksig.** { *; }
-dontwarn com.android.apksig.**

# BouncyCastle：JCE provider 由 Security.addProvider 按类名加载
-keep class org.bouncycastle.** { *; }
-dontwarn org.bouncycastle.**

# Kotlin 元数据与协程
-keep class kotlin.Metadata { *; }
-keepclassmembers class kotlin.Metadata { public <methods>; }
-dontwarn kotlinx.coroutines.**

# 保留枚举
-keepclassmembers enum mio.lock.kill.randomizer.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
