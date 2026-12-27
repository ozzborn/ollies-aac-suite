plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.ozzcorp.aac.kid"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ozzcorp.aac.kid"
        minSdk = 28
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    flavorDimensions += "channel"
    productFlavors {
        create("uat") {
            dimension = "channel"
            applicationIdSuffix = ".uat"
            versionNameSuffix = "-uat"
            buildConfigField("String", "OTA_BASE_URL", "\"http://100.108.74.34:8085/uat/ollies_app_kid/\"")
        }
        create("prod") {
            dimension = "channel"
            buildConfigField("String", "OTA_BASE_URL", "\"http://100.108.74.34:8085/prod/ollies_app_kid/\"")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.play.services.nearby)
    implementation(libs.zxing.core)
    implementation(libs.youtube.player)
}
