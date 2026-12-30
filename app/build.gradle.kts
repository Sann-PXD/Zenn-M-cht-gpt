plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val appVersion = providers.gradleProperty("VERSION_NAME").get()
val buildNumber = providers.gradleProperty("versionCode").orNull?.toIntOrNull() ?: 1
val signingKey = System.getenv("ZENN_SIGNING_KEY_FILE")
val signingStorePassword = System.getenv("ZENN_SIGNING_STORE_PASSWORD")
val signingAlias = System.getenv("ZENN_SIGNING_KEY_ALIAS")
val signingKeyPassword = System.getenv("ZENN_SIGNING_KEY_PASSWORD")

android {
    namespace = "com.zenn.managerplus"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.zenn.managerplus"
        minSdk = 24
        targetSdk = 34
        versionCode = buildNumber
        versionName = appVersion
    }

    if (signingKey != null && signingStorePassword != null && signingAlias != null && signingKeyPassword != null) {
        signingConfigs {
            create("stable") {
                storeFile = file(signingKey)
                storePassword = signingStorePassword
                keyAlias = signingAlias
                keyPassword = signingKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (signingKey != null && signingStorePassword != null && signingAlias != null && signingKeyPassword != null) {
                signingConfig = signingConfigs.getByName("stable")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.documentfile:documentfile:1.0.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
