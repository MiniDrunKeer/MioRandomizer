<p align="center">
  <img src="icon.png" width="128" alt="MioRandomizer">
</p>

<h1 align="center">MioRandomizer</h1>

<p align="center">
  <b>Android APK 包名随机化库</b><br>
  改包名、改应用名、自动换签名，用于规避按包名进行的定向检测
</p>

<p align="center">
  <img src="https://img.shields.io/badge/version-1.0-2f6feb?style=flat-square" alt="version">
  <img src="https://img.shields.io/badge/license-GPL--2.0-3fb950?style=flat-square" alt="license">
  <img src="https://img.shields.io/badge/minSdk-26-8957e5?style=flat-square" alt="minSdk">
  <img src="https://img.shields.io/badge/language-Kotlin%20%2F%20Java-f0883e?style=flat-square" alt="lang">
</p>

---

> **重要**
> 使用本库前必须修改目标 APK 的 `AndroidManifest.xml`，把所有组件类名写成**完整类名**。
> 详见 [清单文件必须使用完整类名](#清单文件必须使用完整类名)，这一条决定了改包后应用能否正常启动。

## 目录

- [这是什么](#这是什么)
- [功能](#功能)
- [清单文件必须使用完整类名](#清单文件必须使用完整类名)
- [快速开始](#快速开始)
- [API](#api)
- [仓库结构](#仓库结构)
- [编译](#编译)
- [已知限制](#已知限制)
- [许可](#许可)

## 这是什么

改包名本身不难，难的是改完之后应用还能跑。Android 的包名散落在 `AndroidManifest.xml` 的多个位置：组件的类名、`authorities`、自定义权限名等等。只改 `package` 属性的话，应用要么启动崩溃，要么组件失效。

MioRandomizer 做的事：

1. 改掉 APK 清单里的 `package`
2. 修正组件类名引用
3. 重写各类 `authorities` 与自定义权限名，避免与其他应用冲突
4. 重新签名（调试密钥或每次随机生成的新密钥）

最终输出一个可以独立安装的 APK。

## 功能

| 能力 | 说明 |
| :--- | :--- |
| 包名随机化 | 自动生成 `com.xxxxx.yyyyy` 形式，也可指定 |
| 应用名随机化 | 自动生成 4 到 7 个字母的名字，也可指定 |
| 组件类名修正 | 把相对类名展开成完整类名，防止改包后找不到类 |
| authorities 重写 | `fileprovider` / `shizuku` / `connector` / `androidx-startup` 按新包名重写 |
| 自定义权限重写 | `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` 等同步改名 |
| 签名模式 | `DEBUG` 固定调试密钥 / `RANDOM` 每次新密钥 |

包名校验规则：只允许字母、数字和 `.`，至少两级，每段不能为空、不能以数字开头。

## 清单文件必须使用完整类名

这是本库最重要的一条约束。

### 问题出在哪

Android 允许你在清单里写相对类名：

```xml
<activity android:name=".MainActivity" />
```

系统会把它理解成 `<package>.MainActivity`。也就是说，这个类名**隐式依赖清单里的 `package` 属性**。

改包名时如果只替换 `package`，而这个类名在编译后是被 aapt2 展开成完整字符串写进二进制清单的，情况就分两种：

- 如果 APK 里清单已经是展开后的完整类名（`com.a.b.MainActivity`），改包后不会自动跟着变，于是系统去找一个不存在的类，**启动即崩溃**；
- 如果保留的是相对形式，改包后倒是能跟着变，但本库的修改逻辑是按旧包名展开的，同样可能出现不一致。

本库对此的处理是：读取清单时，如果遇到以 `.` 开头的相对类名，或者不带点但首字母大写的裸类名（如 `MainActivity`），按**旧包名**展开成完整类名再写入。这样改动前后指向的始终是同一个真实类。

### 所以你应该怎么做

发布或准备被随机化的 APK，**在源码里就把类名写成完整类名**：

```xml
<!-- 不要这样 -->
<activity android:name=".MainActivity" />

<!-- 要这样 -->
<activity android:name="com.example.myapp.MainActivity" />
```

需要检查的位置，凡是 `android:name` 指向类的地方都要看：

| 标签 | 属性 |
| :--- | :--- |
| `<activity>` | `android:name`、`android:targetActivity` |
| `<service>` | `android:name` |
| `<receiver>` | `android:name` |
| `<provider>` | `android:name` |
| `<application>` | `android:name` |
| `<meta-data>` | 指向类的 `android:name` |
| `<activity-alias>` | `android:name`、`android:targetActivity` |

`<meta-data>` 里有些 `android:name` 是字符串键而不是类名（例如 `android.support.FILE_PROVIDER_PATHS`），这些不用改，本库也不会误改——它只处理以 `.` 开头或以大写字母开头的裸名。

### 为什么不能自动可靠地修

因为清单里 `android:name` 这个属性既用于类名，也用于权限名、action 名、meta-data 键。想自动判断"这个值到底是类还是字符串"，需要加载 DEX 去核对类是否真实存在。本库没有做 DEX 解析，只按命名形态推断，所以：

- 写成完整类名 → 一定能正确保留
- 写成相对类名 → 本库会按旧包名展开，通常没问题，但如果你的类本来就不在新包名基础上，仍可能出错

**结论：清单里全部使用完整类名，是唯一稳妥的做法。**

### 正确示例

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <application
        android:label="MyApp"
        android:icon="@drawable/icon">

        <activity
            android:name="com.example.myapp.MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

        <provider
            android:name="androidx.core.content.FileProvider"
            android:authorities="${applicationId}.files"
            android:exported="false"
            android:grantUriPermissions="true" />

        <service
            android:name="com.example.myapp.SyncService"
            android:exported="false" />
    </application>
</manifest>
```

注意 `android:name="android.permission.XXX"`、`android:name="android.intent.action.MAIN"` 这类本来就不是类名的，保持原样即可。

## 快速开始

引入库模块：

```groovy
// settings.gradle
include ':randomizer'
```

```groovy
// app/build.gradle
dependencies {
    implementation project(':randomizer')
}
```

调用：

```kotlin
val result = Randomizer.process(
    context = context,
    source = File("/sdcard/app-original.apk"),
    signMode = Randomizer.SignMode.DEBUG
) { progress, message ->
    Log.d("Randomizer", "$progress% $message")
}

Log.d("Randomizer", "新包名: ${result.packageName}")
Log.d("Randomizer", "应用名: ${result.appName}")
Log.d("Randomizer", "输出: ${result.apk.absolutePath}")
```

## API

### `Randomizer.process`

```kotlin
fun process(
    context: Context,
    source: File,
    newPackage: String? = null,
    newAppName: String? = null,
    signMode: SignMode = SignMode.DEBUG,
    onProgress: (Int, String) -> Unit = { _, _ -> }
): Result
```

| 参数 | 说明 |
| :--- | :--- |
| `source` | 原始 APK 文件 |
| `newPackage` | 新包名，传 `null` 自动生成 |
| `newAppName` | 新应用名，传 `null` 自动生成 |
| `signMode` | 签名方式 |
| `onProgress` | 进度回调，0 到 100 |

### `Result`

| 字段 | 说明 |
| :--- | :--- |
| `apk` | 输出 APK |
| `packageName` | 最终包名 |
| `appName` | 最终应用名 |
| `signedWithRandomKey` | 是否使用了随机密钥 |

### `SignMode`

| 值 | 行为 |
| :--- | :--- |
| `DEBUG` | 复用固定调试密钥，多次改包可覆盖安装，适合调试 |
| `RANDOM` | 每次重新生成密钥，签名完全独立，适合正式分发 |

### 辅助方法

```kotlin
Randomizer.randomPackage()   // 生成随机包名
Randomizer.randomAppName()   // 生成随机应用名
PackageNameValidator.validate(input)  // 返回 null 表示合法，否则返回错误原因
```

## 仓库结构

| 路径 | 内容 |
| :--- | :--- |
| `randomizer/` | 库本体 |
| `randomizer/src/main/java/mio/lock/kill/randomizer/Randomizer.kt` | 对外入口 |
| `randomizer/src/main/java/mio/lock/kill/randomizer/ApkModifier.java` | 清单修改主流程 |
| `randomizer/src/main/java/mio/lock/kill/randomizer/ApkAuthorityResolver.java` | 类名与 authority 重写 |
| `randomizer/src/main/java/mio/lock/kill/randomizer/ApkSigner2.kt` | 签名 |
| `randomizer/src/main/java/mio/lock/kill/randomizer/PackageNameValidator.kt` | 包名校验 |
| `randomizer-demo/` | 最小验证 Demo |

## 编译

环境：Android SDK 37、JDK 17、Gradle 9.5.1。

调试包：

```sh
./gradlew :randomizer-demo:assembleDebug
```

正式包（R8 代码压缩与资源压缩均已开启）：

```sh
./gradlew :randomizer-demo:assembleRelease
```

产物在 `randomizer-demo/build/outputs/apk/`。release 默认未签名，需自行签名后才能安装。

### R8 与混淆规则

release 启用了 `minifyEnabled true` 与 `shrinkResources true`，产物从约 20MB 降到约 8MB。

本库依赖 ARSCLib、apksig、BouncyCastle，这些都大量使用反射和按类名加载，因此附带了 keep 规则：

- `randomizer/consumer-rules.pro`：库的 keep 规则，通过 `consumerProguardFiles` 传递给集成方
- `randomizer-demo/proguard-rules.pro`：demo 自身使用的完整规则

规则覆盖了对外 API、数据类字段、枚举、ARSCLib、apksig、BouncyCastle 与 Kotlin 元数据。如果你在自己的项目里集成，`consumer-rules.pro` 会自动合并，一般不需要额外配置。

如果你的项目也用了 Compose，且构建环境离线，可能遇到 `compose-group-mapping` 依赖缺失。该任务只生成 Compose 混淆映射，不影响 R8 本身，可按需跳过：

```groovy
tasks.configureEach { t ->
    if (t.name.contains('ComposeMapping')) {
        t.enabled = false
    }
}
```

### 签名

release 包默认未签名。如需可安装的包，可用 Android 官方 testkey 签名：

```sh
$ANDROID_HOME/build-tools/37.0.0/zipalign -f -p 4 \
  randomizer-demo-release-unsigned.apk aligned.apk

$ANDROID_HOME/build-tools/37.0.0/apksigner sign \
  --key testkey.pk8 --cert testkey.x509.pem \
  --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true \
  --out MioRandomizer-demo-release.apk aligned.apk
```

testkey 取自 AOSP `build/make/target/product/security/`，证书主体为 `CN=Android, O=Android`，属于公开通用测试密钥，不是私钥，不要用于需要保密的正式分发。

如果 aapt2 报奇怪的语法错误，指定本机 aapt2：

```sh
./gradlew :randomizer-demo:assembleRelease \
  -Pandroid.aapt2FromMavenOverride=$ANDROID_HOME/build-tools/37.0.0/aapt2
```

## 已知限制

- 只改清单，不改 DEX。如果代码里硬编码了旧的包名或 authority，运行时不会跟着变
- 不做资源级包名替换，`res/` 里的字符串可能仍含旧包名
- 不做 DEX 类存在性校验，所以清单必须写完整类名（见上文）
- 依赖 ARSCLib 解析二进制清单，对深度定制或加固过的 APK 可能失败

## 许可

GPL-2.0，见 [LICENSE](LICENSE)。

---

<p align="center">
  <sub>Mio · v1.0</sub>
</p>
