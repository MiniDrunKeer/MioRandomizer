# Provider 由系统按清单名字实例化，不能被混淆或裁剪
-keep class mio.lock.kill.randomizer.demo.SimpleFileProvider { *; }
-keepclassmembers class mio.lock.kill.randomizer.demo.SimpleFileProvider { *; }

# 库对外 API，使用方通过这里调用，不能被混淆
-keep class mio.lock.kill.randomizer.Randomizer { *; }
-keep class mio.lock.kill.randomizer.Randomizer$* { *; }
-keep class mio.lock.kill.randomizer.PackageNameValidator { *; }
-keep class mio.lock.kill.randomizer.RandomNames { *; }
-keep class mio.lock.kill.randomizer.ApkModifier { *; }
-keep class mio.lock.kill.randomizer.ApkModifier$* { *; }
-keep class mio.lock.kill.randomizer.ApkAuthorityResolver { *; }
-keep class mio.lock.kill.randomizer.ApkSigner2 { *; }
-keep class mio.lock.kill.randomizer.SignKeys { *; }
-keep class mio.lock.kill.randomizer.KeystoreGenerator { *; }

# 数据类字段按原样保留，方便按名字访问
-keepclassmembers class mio.lock.kill.randomizer.** {
    <fields>;
    <methods>;
}

# 保留枚举
-keepclassmembers enum mio.lock.kill.randomizer.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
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

# Kotlin 元数据
-keep class kotlin.Metadata { *; }

-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.slf4j.**
-dontwarn kotlinx.coroutines.**
