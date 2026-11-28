plugins {
    id("com.android.application")
}

android {
    namespace = "com.akillicihaz.cevirmen"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.akillicihaz.cevirmen"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    // Sabit imza anahtarı: her yeni APK eskisinin üzerine güncelleme olarak kurulabilsin.
    // (Yalnızca kişisel kullanım/yan yükleme için. Play Store'a yüklenecekse yeni anahtar oluşturun.)
    signingConfigs {
        create("sideload") {
            storeFile = file("signing/cevirmen.jks")
            storePassword = "cevirmen2026"
            keyAlias = "cevirmen"
            keyPassword = "cevirmen2026"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("sideload")
        }
        debug {
            signingConfig = signingConfigs.getByName("sideload")
        }
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
