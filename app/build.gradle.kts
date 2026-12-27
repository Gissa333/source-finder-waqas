import java.io.File
import java.util.Base64

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// الأيقونة ملف ثنائي لا يمر عبر موصل GitHub النصي، لذا تُحفظ
// Base64 نصيًا وتُفك هنا وقت تهيئة البناء إلى res/drawable-nodpi.
fun decodeAsset(sourceName: String, targetName: String) {
    val source = File(projectDir, sourceName)
    if (!source.exists()) return
    val target = File(projectDir, "src/main/res/drawable-nodpi/$targetName")
    target.parentFile.mkdirs()
    val cleaned = source.readText().replace(Regex("\\s"), "")
    target.writeBytes(Base64.getDecoder().decode(cleaned))
}
decodeAsset("icon.png.b64", "ic_launcher.png")

android {
    namespace = "com.waqas.sourcefinder"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.waqas.sourcefinder"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
    }
    // مفتاح توقيع ثابت واحد لكل الإصدارات؛ يُمرَّر من بيئة البناء
    // أو أسرار GitHub Actions فقط، ولا يوضع في المستودع العام.
    signingConfigs {
        create("stable") {
            val storePath = System.getenv("RELEASE_STORE_FILE")
            if (!storePath.isNullOrBlank()) {
                storeFile = File(storePath)
                storePassword = System.getenv("RELEASE_STORE_PASSWORD")
                keyAlias = System.getenv("RELEASE_KEY_ALIAS")
                keyPassword = System.getenv("RELEASE_KEY_PASSWORD")
                storeType = "PKCS12"
            }
        }
    }
    buildTypes {
        debug {
            if (!System.getenv("RELEASE_STORE_FILE").isNullOrBlank()) {
                signingConfig = signingConfigs.getByName("stable")
            }
        }
        release {
            if (!System.getenv("RELEASE_STORE_FILE").isNullOrBlank()) {
                signingConfig = signingConfigs.getByName("stable")
            }
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
