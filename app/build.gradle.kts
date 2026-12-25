plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.oareimbursejava"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.oareimbursejava"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.androidx.core)
    // ComponentActivity + OnBackPressedDispatcher（返回键迁移用）
    implementation("androidx.activity:activity:1.10.1")
    // 发票二维码本地解码（不上传图片，离线可用）
    implementation("com.google.zxing:core:3.5.3")
}
