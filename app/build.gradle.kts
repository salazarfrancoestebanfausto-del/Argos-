plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "dev.tuyo.argos"
    compileSdk = 34

    defaultConfig {
        applicationId = "dev.tuyo.argos"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "0.3"
    }

    signingConfigs {
        create("rel") {
            storeFile = file("argos.jks")
            storePassword = System.getenv("KS_PASS") ?: "argos123"
            keyAlias = "argos"
            keyPassword = System.getenv("KS_PASS") ?: "argos123"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("rel")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-ktx:1.9.0")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
}
