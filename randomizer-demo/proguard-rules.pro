# FileProvider 由系统按清单类名实例化，内部靠反射解析路径配置，
# 一旦被混淆，parsePathStrategy 返回的映射会错位，取属性时直接 SIGSEGV。
-keep class androidx.core.content.FileProvider { *; }
-keep class androidx.core.content.FileProvider$* { *; }

# 关键：解析 file_paths.xml 时会调用 defineEntityReplacementText()，
# R8 优化后拿到的是 XmlBlock$Parser，它明确不支持这个方法，
# 抛 XmlPullParserException: defineEntityReplacementText() not supported。
# 保住 android.util.Xml 和 org.xmlpull，让解析器走正常路径。
-keep class android.util.Xml { *; }
-keep class org.xmlpull.v1.** { *; }
-dontwarn org.xmlpull.v1.**

# 清单里通过 android:resource 引用的路径配置，静态分析看不到引用，别让资源压缩删掉
-keep class **_FileProvider { *; }
-dontwarn androidx.core.content.FileProvider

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
