plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.deeb.motion"
    compileSdk = 35

    defaultConfig {
        // This ID must never change: Android uses it to recognize in-place updates.
        applicationId = "com.deeb.motion"
        minSdk = 26
        targetSdk = 35
        // CI supplies an increasing run number for each build.
        versionCode = providers.environmentVariable("VERSION_CODE").orNull?.toIntOrNull() ?: 1
        versionName = providers.environmentVariable("VERSION_NAME").orNull ?: "0.1.0"
    }

    signingConfigs {
        create("release") {
            val storePath = providers.environmentVariable("DEEB_UPLOAD_KEYSTORE_PATH").orNull
            val storePass = providers.environmentVariable("DEEB_UPLOAD_STORE_PASSWORD").orNull
            val aliasValue = providers.environmentVariable("DEEB_UPLOAD_KEY_ALIAS").orNull
            val keyPass = providers.environmentVariable("DEEB_UPLOAD_KEY_PASSWORD").orNull
            if (!storePath.isNullOrBlank() && !storePass.isNullOrBlank() &&
                !aliasValue.isNullOrBlank() && !keyPass.isNullOrBlank()
            ) {
                storeFile = file(storePath)
                storePassword = storePass
                keyAlias = aliasValue
                keyPassword = keyPass
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }

    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.getByName("release")
            // Keep release shrinking disabled until release rules are validated.
            isMinifyEnabled = false
        }
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.foundation:foundation")
    implementation("io.coil-kt:coil-compose:2.7.0")
    testImplementation("junit:junit:4.13.2")
}
